package com.example.transport

import android.content.Context
import com.example.data.model.CompatibilityCheckItem
import com.example.data.model.ConnectionAvailability
import com.example.data.model.ControllerButtonBit
import com.example.data.model.ControllerInputState
import com.example.data.model.ControllerMode
import com.example.data.model.DiagnosticLogEntry
import com.example.data.model.DpadDirection
import com.example.data.model.TransportConnectionState
import com.example.data.model.TransportType
import com.example.data.model.WifiCompanionProtocol
import com.example.transport.bluetooth.BluetoothHardwareStatus
import com.example.transport.bluetooth.BluetoothHidControllerEngine
import com.example.transport.bluetooth.BondedBluetoothPeer
import com.example.transport.bluetooth.HidReportEncoder
import com.example.transport.wifi.AndroidTvRemoteClient
import com.example.transport.wifi.BrowserBridgeServer
import com.example.transport.wifi.TvRemoteDirection
import com.example.transport.wifi.TvRemoteKey
import com.example.transport.wifi.WifiCompanionClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TransportCoordinator(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _diagnosticLogs = MutableStateFlow<List<DiagnosticLogEntry>>(emptyList())
    val diagnosticLogs: StateFlow<List<DiagnosticLogEntry>> = _diagnosticLogs.asStateFlow()

    private val _lastEncodedHex = MutableStateFlow("00 00 00 00 00 00 00")
    val lastEncodedHex: StateFlow<String> = _lastEncodedHex.asStateFlow()

    private val _lastInputState = MutableStateFlow(ControllerInputState())
    val lastInputState: StateFlow<ControllerInputState> = _lastInputState.asStateFlow()

    val bluetoothEngine = BluetoothHidControllerEngine(context, scope, ::appendLog)
    val wifiCompanion = WifiCompanionClient(context, scope, ::appendLog)
    val browserBridge = BrowserBridgeServer(context, scope, ::appendLog)
    val tvRemote = AndroidTvRemoteClient(context, scope, ::appendLog)

    val bluetoothHardware: StateFlow<BluetoothHardwareStatus> = bluetoothEngine.hardwareStatus
    val bluetoothState: StateFlow<TransportConnectionState> = bluetoothEngine.connectionState
    val companionState: StateFlow<TransportConnectionState> = wifiCompanion.connectionState
    val bridgeState: StateFlow<TransportConnectionState> = browserBridge.connectionState
    val tvRemoteState: StateFlow<TransportConnectionState> = tvRemote.connectionState

    val activeWifiState: StateFlow<TransportConnectionState> = combine(
        companionState,
        bridgeState,
        tvRemoteState
    ) { comp, bridge, remote ->
        listOf(comp, bridge, remote).firstOrNull { it is TransportConnectionState.Connected }
            ?: listOf(comp, bridge, remote).firstOrNull {
                it is TransportConnectionState.PairingRequired ||
                    it is TransportConnectionState.WaitingForPeer ||
                    it is TransportConnectionState.Checking ||
                    it is TransportConnectionState.Error
            }
            ?: TransportConnectionState.Idle
    }.stateIn(scope, SharingStarted.Eagerly, TransportConnectionState.Idle)

    val activeTransportState: StateFlow<TransportConnectionState> = combine(
        bluetoothState,
        activeWifiState
    ) { bt, wifi ->
        when {
            bt is TransportConnectionState.Connected -> bt
            wifi is TransportConnectionState.Connected -> wifi
            bt is TransportConnectionState.WaitingForPeer -> bt
            wifi is TransportConnectionState.WaitingForPeer -> wifi
            wifi is TransportConnectionState.PairingRequired -> wifi
            else -> TransportConnectionState.Idle
        }
    }.stateIn(scope, SharingStarted.Eagerly, TransportConnectionState.Idle)

    private val heldRemoteKeys = mutableSetOf<TvRemoteKey>()
    private val remoteKeyStateLock = Any()
    private var serviceStarted = false

    init {
        scope.launch {
            combine(
                bluetoothState,
                companionState,
                bridgeState,
                tvRemoteState
            ) { bt, comp, bridge, remote ->
                resolveActiveServiceLabel(bt, comp, bridge, remote)
            }.collect { label ->
                if (label != null) {
                    serviceStarted = true
                    ControllerSessionService.start(context, label)
                } else if (serviceStarted) {
                    val anyChecking = bluetoothState.value is TransportConnectionState.Checking ||
                        companionState.value is TransportConnectionState.Checking ||
                        bridgeState.value is TransportConnectionState.Checking ||
                        tvRemoteState.value is TransportConnectionState.Checking
                    if (!anyChecking) {
                        serviceStarted = false
                        ControllerSessionService.stop(context)
                    }
                }
            }
        }
    }

    private fun resolveActiveServiceLabel(
        bt: TransportConnectionState,
        comp: TransportConnectionState,
        bridge: TransportConnectionState,
        remote: TransportConnectionState
    ): String? {
        return when {
            bt is TransportConnectionState.Connected -> "Gamepad connected to ${bt.peerName}"
            remote is TransportConnectionState.Connected -> "Wi-Fi TV Remote connected to ${remote.peerName}"
            bridge is TransportConnectionState.Connected -> "TV Browser Bridge connected (${bridge.activeClientCount})"
            comp is TransportConnectionState.Connected -> "Wi-Fi Game Companion connected to ${comp.peerName}"
            bt is TransportConnectionState.WaitingForPeer -> "Gamepad HID ready for TV pairing"
            bridge is TransportConnectionState.WaitingForPeer -> "TV Browser Bridge active at ${bridge.endpointInfo}"
            remote is TransportConnectionState.PairingRequired -> "Pairing Wi-Fi TV Remote with ${remote.targetName}"
            else -> null
        }
    }

    fun refreshEnvironment(): List<CompatibilityCheckItem> {
        val btStatus = bluetoothEngine.refreshCapabilities()
        return DeviceCapabilityChecker.buildCompatibilityReport(
            context = context,
            btStatus = btStatus,
            btState = bluetoothState.value,
            wifiState = activeWifiState.value
        )
    }

    fun bluetoothAvailability(): ConnectionAvailability {
        val hw = bluetoothHardware.value
        val state = bluetoothState.value
        return when {
            state is TransportConnectionState.Connected -> ConnectionAvailability.CONNECTED
            state is TransportConnectionState.Checking -> ConnectionAvailability.CHECKING
            state is TransportConnectionState.Unsupported || !hw.isApiSupported || !hw.hasHardware ->
                ConnectionAvailability.UNSUPPORTED
            hw.hidProxyAvailable == false -> ConnectionAvailability.UNSUPPORTED
            hw.isEnabled && hw.hasPermissions && hw.hidProxyAvailable == true ->
                ConnectionAvailability.AVAILABLE
            hw.hasHardware && hw.isApiSupported -> ConnectionAvailability.NOT_CONNECTED
            else -> ConnectionAvailability.UNSUPPORTED
        }
    }

    fun wifiAvailability(): ConnectionAvailability {
        val wifiConnected = DeviceCapabilityChecker.isWifiConnected(context)
        val state = activeWifiState.value
        return when {
            state is TransportConnectionState.Connected -> ConnectionAvailability.CONNECTED
            state is TransportConnectionState.Checking -> ConnectionAvailability.CHECKING
            !wifiConnected -> ConnectionAvailability.NOT_CONNECTED
            else -> ConnectionAvailability.AVAILABLE
        }
    }

    fun connectBondedBluetooth(peer: BondedBluetoothPeer) {
        bluetoothEngine.connectToBondedHost(peer)
    }

    fun connectCompanion(host: String, port: Int, protocol: WifiCompanionProtocol) {
        browserBridge.stopServer()
        tvRemote.disconnect()
        wifiCompanion.connect(host, port, protocol)
    }

    fun startBrowserBridge() {
        wifiCompanion.disconnect()
        tvRemote.disconnect()
        browserBridge.startServer()
    }

    fun connectTvRemote(host: String, name: String) {
        wifiCompanion.disconnect()
        browserBridge.stopServer()
        tvRemote.connectOrPair(host, name)
    }

    fun submitInput(
        input: ControllerInputState,
        playerSlot: Int,
        deadZonePercent: Int,
        sensitivity: Float,
        controllerMode: ControllerMode = ControllerMode.DUAL_STICK
    ) {
        _lastInputState.value = input
        val report = HidReportEncoder.encodeReport(input, deadZonePercent, sensitivity)
        _lastEncodedHex.value = HidReportEncoder.formatHex(report)

        if (bluetoothState.value is TransportConnectionState.Connected) {
            bluetoothEngine.sendInput(input, deadZonePercent, sensitivity)
        }
        if (companionState.value is TransportConnectionState.Connected) {
            wifiCompanion.sendInput(input, playerSlot, deadZonePercent, sensitivity)
        }
        if (bridgeState.value is TransportConnectionState.Connected) {
            browserBridge.sendInput(input, playerSlot, deadZonePercent, sensitivity)
        }
        if (tvRemoteState.value is TransportConnectionState.Connected) {
            dispatchTvRemoteState(input, controllerMode, deadZonePercent)
        }
    }

    private fun dispatchTvRemoteState(
        input: ControllerInputState,
        controllerMode: ControllerMode,
        deadZonePercent: Int
    ) {
        val desired = resolveTvRemoteKeys(input, controllerMode, deadZonePercent)
        val toRelease: List<TvRemoteKey>
        val toPress: List<TvRemoteKey>
        synchronized(remoteKeyStateLock) {
            toRelease = (heldRemoteKeys - desired).toList()
            toPress = (desired - heldRemoteKeys).toList()
            heldRemoteKeys.clear()
            heldRemoteKeys.addAll(desired)
        }
        toRelease.forEach { tvRemote.sendKeyDirection(it, TvRemoteDirection.END_LONG) }
        toPress.forEach { tvRemote.sendKeyDirection(it, TvRemoteDirection.START_LONG) }
    }

    fun flushNeutralState(playerSlot: Int) {
        _lastInputState.value = ControllerInputState()
        _lastEncodedHex.value = HidReportEncoder.formatHex(HidReportEncoder.neutralReport())
        val toRelease: List<TvRemoteKey>
        synchronized(remoteKeyStateLock) {
            toRelease = heldRemoteKeys.toList()
            heldRemoteKeys.clear()
        }
        if (tvRemoteState.value is TransportConnectionState.Connected) {
            toRelease.forEach { tvRemote.sendKeyDirection(it, TvRemoteDirection.END_LONG) }
        }
        bluetoothEngine.sendNeutralZeroReport()
        wifiCompanion.sendNeutralZero(playerSlot)
        browserBridge.sendNeutralZero(playerSlot)
    }

    fun disconnectAll(playerSlot: Int) {
        flushNeutralState(playerSlot)
        bluetoothEngine.disconnect()
        wifiCompanion.disconnect()
        browserBridge.stopServer()
        tvRemote.disconnect()
    }

    private fun appendLog(source: String, message: String, isError: Boolean) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val entry = DiagnosticLogEntry(
            timestamp = ts,
            source = source,
            message = message,
            isError = isError
        )
        _diagnosticLogs.value = (listOf(entry) + _diagnosticLogs.value).take(60)
    }

    fun release() {
        bluetoothEngine.release()
        wifiCompanion.release()
        browserBridge.release()
        tvRemote.release()
        if (serviceStarted) {
            serviceStarted = false
            ControllerSessionService.stop(context)
        }
        scope.cancel()
    }

    companion object {
        internal fun resolveTvRemoteKeys(
            input: ControllerInputState,
            controllerMode: ControllerMode,
            deadZonePercent: Int = 12
        ): Set<TvRemoteKey> = buildSet {
            when (input.dpad) {
                DpadDirection.NORTH -> add(TvRemoteKey.DPAD_UP)
                DpadDirection.SOUTH -> add(TvRemoteKey.DPAD_DOWN)
                DpadDirection.WEST -> add(TvRemoteKey.DPAD_LEFT)
                DpadDirection.EAST -> add(TvRemoteKey.DPAD_RIGHT)
                DpadDirection.NORTH_EAST -> { add(TvRemoteKey.DPAD_UP); add(TvRemoteKey.DPAD_RIGHT) }
                DpadDirection.NORTH_WEST -> { add(TvRemoteKey.DPAD_UP); add(TvRemoteKey.DPAD_LEFT) }
                DpadDirection.SOUTH_EAST -> { add(TvRemoteKey.DPAD_DOWN); add(TvRemoteKey.DPAD_RIGHT) }
                DpadDirection.SOUTH_WEST -> { add(TvRemoteKey.DPAD_DOWN); add(TvRemoteKey.DPAD_LEFT) }
                DpadDirection.NEUTRAL -> Unit
            }

            if (controllerMode != ControllerMode.TV_REMOTE) {
                val threshold = maxOf(0.35f, deadZonePercent.coerceIn(0, 45) / 100f + 0.15f)
                if (input.leftX < -threshold) add(TvRemoteKey.DPAD_LEFT)
                if (input.leftX > threshold) add(TvRemoteKey.DPAD_RIGHT)
                if (input.leftY < -threshold) add(TvRemoteKey.DPAD_UP)
                if (input.leftY > threshold) add(TvRemoteKey.DPAD_DOWN)

                if ((input.buttonMask and ControllerButtonBit.A) != 0) add(TvRemoteKey.BUTTON_A)
                if ((input.buttonMask and ControllerButtonBit.B) != 0) add(TvRemoteKey.BUTTON_B)
                if ((input.buttonMask and ControllerButtonBit.X) != 0) add(TvRemoteKey.BUTTON_X)
                if ((input.buttonMask and ControllerButtonBit.Y) != 0) add(TvRemoteKey.BUTTON_Y)
                if ((input.buttonMask and ControllerButtonBit.L1) != 0) add(TvRemoteKey.BUTTON_L1)
                if ((input.buttonMask and ControllerButtonBit.R1) != 0) add(TvRemoteKey.BUTTON_R1)
                if ((input.buttonMask and ControllerButtonBit.L2) != 0) add(TvRemoteKey.BUTTON_L2)
                if ((input.buttonMask and ControllerButtonBit.R2) != 0) add(TvRemoteKey.BUTTON_R2)
                if ((input.buttonMask and ControllerButtonBit.START) != 0) add(TvRemoteKey.BUTTON_START)
                if ((input.buttonMask and ControllerButtonBit.SELECT) != 0) add(TvRemoteKey.BUTTON_SELECT)
                if ((input.buttonMask and ControllerButtonBit.MENU) != 0) add(TvRemoteKey.MENU)
            } else {
                if ((input.buttonMask and ControllerButtonBit.A) != 0) add(TvRemoteKey.DPAD_CENTER)
                if ((input.buttonMask and ControllerButtonBit.B) != 0) add(TvRemoteKey.BACK)
                if ((input.buttonMask and ControllerButtonBit.SELECT) != 0) add(TvRemoteKey.HOME)
                if ((input.buttonMask and ControllerButtonBit.MENU) != 0) add(TvRemoteKey.MENU)
            }
        }
    }
}
