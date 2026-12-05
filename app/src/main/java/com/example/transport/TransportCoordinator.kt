package com.example.transport

import android.content.Context
import com.example.data.model.CompatibilityCheckItem
import com.example.data.model.ConnectionAvailability
import com.example.data.model.ControllerButtonBit
import com.example.data.model.ControllerInputState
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

    private var lastRemoteDpad: DpadDirection = DpadDirection.NEUTRAL
    private var lastRemoteMask: Int = 0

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
        sensitivity: Float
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
            dispatchTvRemoteNavigationEdges(input)
        }
    }

    private fun dispatchTvRemoteNavigationEdges(input: ControllerInputState) {
        if (input.dpad != lastRemoteDpad && input.dpad != DpadDirection.NEUTRAL) {
            val key = when (input.dpad) {
                DpadDirection.NORTH, DpadDirection.NORTH_EAST, DpadDirection.NORTH_WEST -> TvRemoteKey.DPAD_UP
                DpadDirection.SOUTH, DpadDirection.SOUTH_EAST, DpadDirection.SOUTH_WEST -> TvRemoteKey.DPAD_DOWN
                DpadDirection.WEST -> TvRemoteKey.DPAD_LEFT
                DpadDirection.EAST -> TvRemoteKey.DPAD_RIGHT
                DpadDirection.NEUTRAL -> null
            }
            key?.let { tvRemote.sendKey(it) }
        }
        lastRemoteDpad = input.dpad

        val newlyPressed = input.buttonMask and lastRemoteMask.inv()
        if ((newlyPressed and ControllerButtonBit.A) != 0) tvRemote.sendKey(TvRemoteKey.DPAD_CENTER)
        if ((newlyPressed and ControllerButtonBit.B) != 0) tvRemote.sendKey(TvRemoteKey.BACK)
        if ((newlyPressed and ControllerButtonBit.MENU) != 0) tvRemote.sendKey(TvRemoteKey.MENU)
        if ((newlyPressed and ControllerButtonBit.SELECT) != 0) tvRemote.sendKey(TvRemoteKey.HOME)
        lastRemoteMask = input.buttonMask
    }

    fun flushNeutralState(playerSlot: Int) {
        _lastInputState.value = ControllerInputState()
        _lastEncodedHex.value = HidReportEncoder.formatHex(HidReportEncoder.neutralReport())
        lastRemoteDpad = DpadDirection.NEUTRAL
        lastRemoteMask = 0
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
        browserBridge.stopServer()
        tvRemote.release()
        scope.cancel()
    }
}
