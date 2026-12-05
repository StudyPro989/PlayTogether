package com.example.transport.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.model.ControllerInputState
import com.example.data.model.TransportConnectionState
import com.example.data.model.TransportType
import com.example.transport.ControllerSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

data class BluetoothHardwareStatus(
    val hasHardware: Boolean = false,
    val isEnabled: Boolean = false,
    val isApiSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P,
    val hasPermissions: Boolean = false,
    val hidProxyAvailable: Boolean? = null, // null = not yet probed
    val hidRegistered: Boolean = false,
    val adapterName: String = "",
    val bondedDevices: List<BondedBluetoothPeer> = emptyList()
)

data class BondedBluetoothPeer(
    val name: String,
    val address: String,
    val device: BluetoothDevice
)

class BluetoothHidControllerEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onLog: (source: String, message: String, isError: Boolean) -> Unit
) {
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val _hardwareStatus = MutableStateFlow(BluetoothHardwareStatus())
    val hardwareStatus: StateFlow<BluetoothHardwareStatus> = _hardwareStatus.asStateFlow()

    private val _connectionState = MutableStateFlow<TransportConnectionState>(TransportConnectionState.Idle)
    val connectionState: StateFlow<TransportConnectionState> = _connectionState.asStateFlow()

    private var hidDevice: BluetoothHidDevice? = null
    private var connectedHost: BluetoothDevice? = null
    private var probeTimeoutJob: Job? = null
    private var initialReportJob: Job? = null
    private val callbackExecutor = Executors.newSingleThreadExecutor()
    private val reportExecutor = Executors.newSingleThreadExecutor()
    private var receiverRegistered = false
    @Volatile
    private var isProbingOrRegistering = false
    @Volatile
    private var lastPayload: ByteArray = HidReportEncoder.neutralReport()
    @Volatile
    private var connectedAtMs: Long = 0L

    private val bluetoothReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    onLog("BluetoothHID", "Bluetooth adapter state changed: $state", false)
                    val hw = refreshCapabilities()
                    if (state == BluetoothAdapter.STATE_ON && hw.hasPermissions && !hw.hidRegistered) {
                        probeAndEnableHidProfile()
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)
                    val dev = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    if (bondState == BluetoothDevice.BOND_BONDED) {
                        onLog("BluetoothHID", "Paired with ${dev?.name ?: dev?.address ?: "Bluetooth TV"}.", false)
                        refreshCapabilities()
                    } else if (bondState == BluetoothDevice.BOND_NONE) {
                        onLog("BluetoothHID", "Bond removed for ${dev?.name ?: dev?.address ?: "device"}.", false)
                        refreshCapabilities()
                    }
                }
            }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                bluetoothReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN
            )
        }
    }

    fun hasRequiredPermissions(): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshCapabilities(): BluetoothHardwareStatus {
        val adapter = bluetoothAdapter
        val hasHw = context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH) && adapter != null
        val enabled = adapter?.isEnabled == true
        val apiOk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
        val permOk = hasRequiredPermissions()

        val bonded = if (hasHw && enabled && permOk) {
            runCatching {
                adapter?.bondedDevices.orEmpty().map { dev ->
                    BondedBluetoothPeer(
                        name = dev.name ?: "Unknown Bluetooth Device",
                        address = dev.address ?: "",
                        device = dev
                    )
                }.sortedBy { it.name }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val adapterName = if (hasHw && permOk) {
            runCatching { adapter?.name.orEmpty() }.getOrDefault("")
        } else {
            ""
        }

        val updated = _hardwareStatus.value.copy(
            hasHardware = hasHw,
            isEnabled = enabled,
            isApiSupported = apiOk,
            hasPermissions = permOk,
            adapterName = adapterName,
            bondedDevices = bonded
        )
        _hardwareStatus.value = updated

        when {
            !apiOk -> {
                _connectionState.value = TransportConnectionState.Unsupported(
                    reason = "Android 9 (API 28) or newer is required for Bluetooth HID Device mode.",
                    recoveryHint = "Use a compatible Wi-Fi controller integration instead."
                )
            }
            !hasHw -> {
                _connectionState.value = TransportConnectionState.Unsupported(
                    reason = "This device has no Bluetooth adapter.",
                    recoveryHint = "Bluetooth HID mode is unavailable. Try Wi-Fi integrations."
                )
            }
            !permOk -> {
                _connectionState.value = TransportConnectionState.Idle
            }
            !enabled -> {
                connectedHost = null
                _connectionState.value = TransportConnectionState.Error(
                    message = "Bluetooth is turned off.",
                    recoveryHint = "Turn on Bluetooth in Android settings to enable gamepad mode."
                )
            }
            updated.hidProxyAvailable == false -> {
                _connectionState.value = TransportConnectionState.Unsupported(
                    reason = "Your phone does not support Bluetooth HID Device mode.",
                    recoveryHint = "Your TV may support Bluetooth controllers, but this phone firmware disables the HID Device profile. Try Wi-Fi modes."
                )
            }
        }
        return updated
    }

    @SuppressLint("MissingPermission")
    fun probeAndEnableHidProfile() {
        val status = refreshCapabilities()
        if (!status.isApiSupported || !status.hasHardware) return
        if (!status.hasPermissions) {
            _connectionState.value = TransportConnectionState.Error(
                message = "Bluetooth permissions are required to activate HID gamepad mode.",
                recoveryHint = "Grant Bluetooth permissions when prompted."
            )
            return
        }
        if (!status.isEnabled) {
            _connectionState.value = TransportConnectionState.Error(
                message = "Bluetooth is currently disabled.",
                recoveryHint = "Enable Bluetooth first, then try again."
            )
            return
        }

        val existingHid = hidDevice
        if (existingHid != null && _hardwareStatus.value.hidRegistered) {
            isProbingOrRegistering = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val liveConnected = runCatching { existingHid.connectedDevices.firstOrNull() }.getOrNull()
                if (liveConnected != null) {
                    connectedHost = liveConnected
                }
            }
            val host = connectedHost
            if (host != null) {
                val peerName = runCatching { host.name }.getOrNull() ?: "Android TV"
                _connectionState.value = TransportConnectionState.Connected(
                    transport = TransportType.BLUETOOTH_HID,
                    peerName = peerName,
                    detail = "Bluetooth HID Gamepad connected"
                )
                ControllerSessionService.start(context, "Gamepad connected to $peerName")
            } else {
                _connectionState.value = TransportConnectionState.WaitingForPeer(
                    detail = "Gamepad HID profile active. Pair with your phone from your TV's Bluetooth settings.",
                    endpointInfo = status.adapterName.ifBlank { "This Phone" }
                )
                ControllerSessionService.start(context, "Gamepad HID ready for TV pairing")
            }
            return
        }

        if (isProbingOrRegistering) {
            onLog("BluetoothHID", "HID profile probe/registration already in progress.", false)
            return
        }
        isProbingOrRegistering = true

        if (existingHid != null && !_hardwareStatus.value.hidRegistered) {
            _connectionState.value = TransportConnectionState.Checking("Registering Bluetooth HID Gamepad profile...")
            registerHidApp(existingHid)
            return
        }

        _connectionState.value = TransportConnectionState.Checking("Checking Bluetooth HID Device support...")
        onLog("BluetoothHID", "Probing BluetoothProfile.HID_DEVICE proxy...", false)

        val proxyAccepted = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                bluetoothAdapter?.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE) == true
            } else {
                false
            }
        } catch (se: SecurityException) {
            onLog("BluetoothHID", "Permission denied while probing HID proxy: ${se.message}", true)
            false
        } catch (t: Throwable) {
            onLog("BluetoothHID", "Failed to probe HID proxy: ${t.message}", true)
            false
        }

        if (!proxyAccepted) {
            isProbingOrRegistering = false
            markHidUnsupported("Your phone does not support Bluetooth HID Device mode.")
            return
        }

        probeTimeoutJob?.cancel()
        probeTimeoutJob = scope.launch(Dispatchers.Main) {
            delay(3000)
            if (hidDevice == null && _connectionState.value is TransportConnectionState.Checking) {
                isProbingOrRegistering = false
                markHidUnsupported("Bluetooth HID service did not respond on this phone.")
            }
        }
    }

    private fun markHidUnsupported(reason: String) {
        isProbingOrRegistering = false
        _hardwareStatus.value = _hardwareStatus.value.copy(
            hidProxyAvailable = false,
            hidRegistered = false
        )
        _connectionState.value = TransportConnectionState.Unsupported(
            reason = reason,
            recoveryHint = "Your TV may support Bluetooth controllers, but this phone cannot act as one. Check Wi-Fi options."
        )
        onLog("BluetoothHID", reason, true)
    }

    @SuppressLint("MissingPermission")
    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
            probeTimeoutJob?.cancel()
            val hid = proxy as? BluetoothHidDevice
            if (hid == null) {
                markHidUnsupported("HID Device proxy returned null.")
                return
            }
            hidDevice = hid
            _hardwareStatus.value = _hardwareStatus.value.copy(hidProxyAvailable = true)
            onLog("BluetoothHID", "HID Device profile proxy connected. Registering SDP gamepad descriptor...", false)
            registerHidApp(hid)
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                isProbingOrRegistering = false
                hidDevice = null
                connectedHost = null
                _hardwareStatus.value = _hardwareStatus.value.copy(hidRegistered = false)
                _connectionState.value = TransportConnectionState.Idle
                ControllerSessionService.stop(context)
                onLog("BluetoothHID", "Bluetooth HID service disconnected.", true)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerHidApp(hid: BluetoothHidDevice) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "PlayTogether Controller",
            "Virtual Gamepad for Android TV",
            "PlayTogether",
            BluetoothHidDevice.SUBCLASS2_GAMEPAD,
            HidReportEncoder.GAMEPAD_REPORT_DESCRIPTOR
        )
        val registered = try {
            hid.registerApp(sdp, null, null, callbackExecutor, hidCallback)
        } catch (t: Throwable) {
            onLog("BluetoothHID", "registerApp threw exception: ${t.message}", true)
            false
        }
        if (!registered) {
            markHidUnsupported("Phone rejected Bluetooth HID gamepad registration.")
        }
    }

    @SuppressLint("MissingPermission")
    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            isProbingOrRegistering = false
            _hardwareStatus.value = _hardwareStatus.value.copy(hidRegistered = registered)
            if (registered) {
                onLog("BluetoothHID", "Gamepad SDP record registered successfully.", false)
                val activeDevice = pluggedDevice ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching { hidDevice?.connectedDevices?.firstOrNull() }.getOrNull()
                } else null

                val alreadyConnected = activeDevice != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                    runCatching { hidDevice?.getConnectionState(activeDevice) == BluetoothProfile.STATE_CONNECTED }.getOrDefault(false)

                if (alreadyConnected && activeDevice != null) {
                    connectedHost = activeDevice
                    val name = runCatching { activeDevice.name }.getOrNull() ?: "Android TV"
                    _connectionState.value = TransportConnectionState.Connected(
                        transport = TransportType.BLUETOOTH_HID,
                        peerName = name,
                        detail = "Connected as standard Bluetooth Gamepad",
                        activeClientCount = 1,
                        isFullGamepad = true
                    )
                    ControllerSessionService.start(context, "Gamepad connected to $name")
                    onLog("BluetoothHID", "Detected active HID connection to $name.", false)
                } else {
                    _connectionState.value = TransportConnectionState.WaitingForPeer(
                        detail = "Gamepad HID ready. Make phone discoverable and pair from TV Bluetooth settings.",
                        endpointInfo = _hardwareStatus.value.adapterName.ifBlank { "This Phone" }
                    )
                    ControllerSessionService.start(context, "Gamepad HID ready for TV pairing")
                }
            } else {
                connectedHost = null
                _connectionState.value = TransportConnectionState.Error(
                    message = "Bluetooth HID gamepad profile unregistered.",
                    recoveryHint = "Tap Enable Gamepad Mode to re-register."
                )
                ControllerSessionService.stop(context)
                onLog("BluetoothHID", "HID app unregistered.", true)
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            val deviceName = runCatching { device?.name }.getOrNull() ?: device?.address ?: "Android TV"
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedHost = device
                    connectedAtMs = System.currentTimeMillis()
                    lastPayload = HidReportEncoder.neutralReport()
                    _connectionState.value = TransportConnectionState.Connected(
                        transport = TransportType.BLUETOOTH_HID,
                        peerName = deviceName,
                        detail = "Connected as standard Bluetooth Gamepad",
                        activeClientCount = 1,
                        isFullGamepad = true
                    )
                    ControllerSessionService.start(context, "Gamepad connected to $deviceName")
                    onLog("BluetoothHID", "Connected to TV host: $deviceName", false)

                    // Send one neutral report shortly after L2CAP finishes settling so TV InputManager registers all axes
                    initialReportJob?.cancel()
                    initialReportJob = scope.launch {
                        delay(250)
                        if (connectedHost?.address == device?.address) {
                            sendNeutralZeroReport()
                        }
                    }
                }
                BluetoothProfile.STATE_CONNECTING -> {
                    _connectionState.value = TransportConnectionState.Checking("Connecting to $deviceName...")
                    onLog("BluetoothHID", "Connecting to $deviceName...", false)
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    initialReportJob?.cancel()
                    val wasShortDrop = connectedAtMs > 0L && (System.currentTimeMillis() - connectedAtMs) < 3500L
                    connectedAtMs = 0L
                    if (connectedHost == null || connectedHost?.address == device?.address) {
                        connectedHost = null
                        val detailMsg = if (wasShortDrop) {
                            "Disconnected by $deviceName shortly after connecting. On your TV, forget/unpair this phone in Bluetooth settings, then pair again while PlayTogether stays open."
                        } else {
                            "Disconnected from $deviceName. Reconnect from TV Bluetooth menu or tap a paired TV below."
                        }
                        _connectionState.value = TransportConnectionState.WaitingForPeer(
                            detail = detailMsg,
                            endpointInfo = _hardwareStatus.value.adapterName.ifBlank { "This Phone" }
                        )
                        if (_hardwareStatus.value.hidRegistered) {
                            ControllerSessionService.start(context, "Gamepad HID ready for TV pairing")
                        }
                    }
                    onLog(
                        "BluetoothHID",
                        if (wasShortDrop) "TV $deviceName disconnected immediately after handshake (likely stale TV Bluetooth cache or unsupported HID host)." else "Disconnected from $deviceName.",
                        wasShortDrop
                    )
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice?, type: Byte, id: Byte, bufferSize: Int) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || device == null) return
            val hid = hidDevice ?: return
            onLog("BluetoothHID", "Host requested GET_REPORT (type=$type, id=$id, buf=$bufferSize)", false)
            runCatching {
                if (type == BluetoothHidDevice.REPORT_TYPE_INPUT &&
                    (id.toInt() == 0 || id.toInt() == HidReportEncoder.REPORT_ID)
                ) {
                    hid.replyReport(
                        device,
                        BluetoothHidDevice.REPORT_TYPE_INPUT,
                        HidReportEncoder.REPORT_ID.toByte(),
                        lastPayload
                    )
                } else {
                    hid.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
                }
            }
        }

        override fun onSetReport(device: BluetoothDevice?, type: Byte, id: Byte, data: ByteArray?) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || device == null) return
            onLog("BluetoothHID", "Host sent SET_REPORT (type=$type, id=$id, len=${data?.size ?: 0})", false)
            runCatching {
                hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ)
            }
        }

        override fun onSetProtocol(device: BluetoothDevice?, protocol: Byte) {
            val modeName = if (protocol == BluetoothHidDevice.PROTOCOL_BOOT_MODE) "BOOT" else "REPORT"
            onLog("BluetoothHID", "Host set HID protocol mode: $modeName ($protocol)", false)
        }

        override fun onVirtualCableUnplug(device: BluetoothDevice?) {
            val name = runCatching { device?.name }.getOrNull() ?: "Android TV"
            onLog("BluetoothHID", "Received Virtual Cable Unplug from $name.", true)
            initialReportJob?.cancel()
            connectedHost = null
            connectedAtMs = 0L
            if (_hardwareStatus.value.hidRegistered) {
                _connectionState.value = TransportConnectionState.WaitingForPeer(
                    detail = "$name unplugged the virtual HID cable. Reconnect or re-pair from TV settings.",
                    endpointInfo = _hardwareStatus.value.adapterName.ifBlank { "This Phone" }
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToBondedHost(peer: BondedBluetoothPeer) {
        val hid = hidDevice
        if (hid == null || !_hardwareStatus.value.hidRegistered) {
            _connectionState.value = TransportConnectionState.Error(
                message = "HID gamepad profile is not registered yet.",
                recoveryHint = "Enable Gamepad Mode first before connecting to a paired TV."
            )
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val currentState = runCatching { hid.getConnectionState(peer.device) }.getOrDefault(BluetoothProfile.STATE_DISCONNECTED)
            if (currentState == BluetoothProfile.STATE_CONNECTED) {
                connectedHost = peer.device
                _connectionState.value = TransportConnectionState.Connected(
                    transport = TransportType.BLUETOOTH_HID,
                    peerName = peer.name,
                    detail = "Connected as standard Bluetooth Gamepad",
                    activeClientCount = 1,
                    isFullGamepad = true
                )
                return
            }
            if (currentState == BluetoothProfile.STATE_CONNECTING) {
                onLog("BluetoothHID", "Already connecting to ${peer.name}...", false)
                return
            }
            connectedHost?.let { existing ->
                if (existing.address != peer.address) {
                    runCatching { hid.disconnect(existing) }
                    connectedHost = null
                }
            }
            _connectionState.value = TransportConnectionState.Checking("Connecting to ${peer.name}...")
            val initiated = runCatching { hid.connect(peer.device) }.getOrDefault(false)
            if (!initiated) {
                _connectionState.value = TransportConnectionState.Error(
                    message = "Could not initiate HID connection to ${peer.name}.",
                    recoveryHint = "Ensure ${peer.name} is powered on, within range, and accepts Bluetooth gamepads, or initiate pairing from the TV."
                )
                onLog("BluetoothHID", "hid.connect(${peer.name}) returned false.", true)
            } else {
                onLog("BluetoothHID", "Requested HID connection to ${peer.name}...", false)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun sendInput(input: ControllerInputState, deadZonePercent: Int, sensitivity: Float): Boolean {
        val host = connectedHost ?: return false
        val hid = hidDevice ?: return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val payload = HidReportEncoder.encodeReport(input, deadZonePercent, sensitivity)
        lastPayload = payload
        reportExecutor.execute {
            val ok = runCatching {
                hid.sendReport(host, HidReportEncoder.REPORT_ID, payload)
            }.getOrDefault(false)
            if (!ok) {
                onLog("BluetoothHID", "sendReport returned false for host ${host.address}", true)
            }
        }
        return true
    }

    @SuppressLint("MissingPermission")
    fun sendNeutralZeroReport() {
        val host = connectedHost ?: return
        val hid = hidDevice ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val neutral = HidReportEncoder.neutralReport()
        lastPayload = neutral
        reportExecutor.execute {
            runCatching {
                hid.sendReport(host, HidReportEncoder.REPORT_ID, neutral)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        initialReportJob?.cancel()
        sendNeutralZeroReport()
        val host = connectedHost
        val hid = hidDevice
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && host != null && hid != null) {
            runCatching { hid.disconnect(host) }
        }
        connectedHost = null
        connectedAtMs = 0L
        if (_hardwareStatus.value.hidRegistered) {
            _connectionState.value = TransportConnectionState.WaitingForPeer(
                detail = "Disconnected. Pair or select a TV when ready.",
                endpointInfo = _hardwareStatus.value.adapterName.ifBlank { "This Phone" }
            )
        } else {
            _connectionState.value = TransportConnectionState.Idle
        }
    }

    @SuppressLint("MissingPermission")
    fun release() {
        isProbingOrRegistering = false
        probeTimeoutJob?.cancel()
        initialReportJob?.cancel()
        sendNeutralZeroReport()
        ControllerSessionService.stop(context)
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(bluetoothReceiver) }
            receiverRegistered = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { hidDevice?.unregisterApp() }
            runCatching {
                hidDevice?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, it) }
            }
        }
        hidDevice = null
        connectedHost = null
        callbackExecutor.shutdownNow()
        reportExecutor.shutdownNow()
    }
}
