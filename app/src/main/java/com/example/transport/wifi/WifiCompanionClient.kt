package com.example.transport.wifi

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.example.data.model.ControllerButtonBit
import com.example.data.model.ControllerInputState
import com.example.data.model.DiscoveredNetworkEndpoint
import com.example.data.model.StickAxisMath
import com.example.data.model.TransportConnectionState
import com.example.data.model.TransportType
import com.example.data.model.WifiCompanionProtocol
import com.example.transport.DeviceCapabilityChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

class WifiCompanionClient(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onLog: (source: String, message: String, isError: Boolean) -> Unit
) {
    private val _connectionState = MutableStateFlow<TransportConnectionState>(TransportConnectionState.Idle)
    val connectionState: StateFlow<TransportConnectionState> = _connectionState.asStateFlow()

    private val _discoveredEndpoints = MutableStateFlow<List<DiscoveredNetworkEndpoint>>(emptyList())
    val discoveredEndpoints: StateFlow<List<DiscoveredNetworkEndpoint>> = _discoveredEndpoints.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var udpSocket: DatagramSocket? = null
    private var udpTargetAddress: InetAddress? = null
    private var udpTargetPort: Int = 0
    private var activeProtocol: WifiCompanionProtocol = WifiCompanionProtocol.WEBSOCKET_JSON

    private val nsdManager: NsdManager? = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val discoveryListeners = mutableListOf<NsdManager.DiscoveryListener>()
    private var scanJob: Job? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    fun startDiscovery() {
        if (!DeviceCapabilityChecker.isWifiConnected(context)) {
            _connectionState.value = TransportConnectionState.Error(
                message = "Wi-Fi is disconnected.",
                recoveryHint = "Connect your phone and TV to the same local Wi-Fi network first."
            )
            onLog("WiFiCompanion", "Cannot scan: Wi-Fi is not connected.", true)
            return
        }
        stopDiscovery()
        _discoveredEndpoints.value = emptyList()
        _isScanning.value = true
        onLog("WiFiCompanion", "Scanning LAN via NSD for compatible game endpoints...", false)

        runCatching {
            val wifiMgr = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifiMgr?.createMulticastLock("playtogether_companion_nsd")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }

        val serviceTypes = listOf("_gamepad._tcp.", "_ws._tcp.", "_http._tcp.")
        serviceTypes.forEach { type ->
            val listener = createDiscoveryListener(type)
            val started = runCatching {
                nsdManager?.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
                true
            }.getOrDefault(false)
            if (started) {
                discoveryListeners.add(listener)
            }
        }

        scanJob = scope.launch {
            delay(10_000)
            stopDiscovery()
        }
    }

    fun stopDiscovery() {
        scanJob?.cancel()
        scanJob = null
        discoveryListeners.forEach { listener ->
            runCatching { nsdManager?.stopServiceDiscovery(listener) }
        }
        discoveryListeners.clear()
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
        multicastLock = null
        _isScanning.value = false
    }

    private fun createDiscoveryListener(serviceType: String): NsdManager.DiscoveryListener {
        return object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                runCatching { nsdManager?.stopServiceDiscovery(this) }
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                _discoveredEndpoints.value = _discoveredEndpoints.value.filterNot {
                    it.serviceName == serviceInfo.serviceName && it.serviceType == serviceType
                }
            }
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                resolveService(serviceInfo, serviceType)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveService(serviceInfo: NsdServiceInfo, serviceType: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                nsdManager?.registerServiceInfoCallback(
                    serviceInfo,
                    { it.run() },
                    object : NsdManager.ServiceInfoCallback {
                        override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {}
                        override fun onServiceUpdated(info: NsdServiceInfo) {
                            val addrs = info.hostAddresses.filter { !it.isLoopbackAddress }
                            val host = (addrs.firstOrNull { it is Inet4Address } ?: addrs.firstOrNull())?.hostAddress ?: return
                            addDiscoveredEndpoint(info.serviceName, serviceType, host, info.port)
                            runCatching { nsdManager?.unregisterServiceInfoCallback(this) }
                        }
                        override fun onServiceLost() {}
                        override fun onServiceInfoCallbackUnregistered() {}
                    }
                )
            }
        } else {
            runCatching {
                nsdManager?.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(si: NsdServiceInfo, errorCode: Int) {}
                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                        val host = resolved.host?.hostAddress ?: return
                        addDiscoveredEndpoint(resolved.serviceName, serviceType, host, resolved.port)
                    }
                })
            }
        }
    }

    private fun addDiscoveredEndpoint(name: String, type: String, host: String, port: Int) {
        if (port <= 0) return
        val endpoint = DiscoveredNetworkEndpoint(name, type, host, port)
        val current = _discoveredEndpoints.value
        if (current.none { it.host == host && it.port == port }) {
            _discoveredEndpoints.value = current + endpoint
            onLog("WiFiCompanion", "Discovered LAN service: $name ($host:$port)", false)
        }
    }

    fun connect(host: String, port: Int, protocol: WifiCompanionProtocol) {
        val trimmedHost = host.trim()
        if (trimmedHost.isBlank() || port !in 1..65535) {
            _connectionState.value = TransportConnectionState.Error(
                message = "Enter a valid local IP address and port (1-65535).",
                recoveryHint = "Check the companion port shown inside your compatible TV game."
            )
            return
        }
        if (!DeviceCapabilityChecker.isWifiConnected(context)) {
            _connectionState.value = TransportConnectionState.Error(
                message = "Wi-Fi is disconnected.",
                recoveryHint = "Connect your phone to the same Wi-Fi network as the TV."
            )
            return
        }

        disconnect()
        activeProtocol = protocol
        _connectionState.value = TransportConnectionState.Checking("Connecting to $trimmedHost:$port via ${protocol.label}...")
        onLog("WiFiCompanion", "Connecting to $trimmedHost:$port (${protocol.label})...", false)

        when (protocol) {
            WifiCompanionProtocol.WEBSOCKET_JSON -> connectWebSocket(trimmedHost, port)
            WifiCompanionProtocol.UDP_JSON -> connectUdp(trimmedHost, port)
        }
    }

    private fun connectWebSocket(host: String, port: Int) {
        val url = "ws://$host:$port"
        val request = Request.Builder().url(url).build()
        webSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                acquireWifiLock()
                _connectionState.value = TransportConnectionState.Connected(
                    transport = TransportType.WIFI_GAME_COMPANION,
                    peerName = "$host:$port",
                    detail = "WebSocket companion handshake verified",
                    activeClientCount = 1,
                    isFullGamepad = true
                )
                onLog("WiFiCompanion", "WebSocket connected to $url", false)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                this@WifiCompanionClient.webSocket = null
                releaseWifiLock()
                _connectionState.value = TransportConnectionState.Idle
                onLog("WiFiCompanion", "WebSocket closed ($code): $reason", false)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                this@WifiCompanionClient.webSocket = null
                releaseWifiLock()
                _connectionState.value = TransportConnectionState.Error(
                    message = "No compatible companion endpoint responded at $host:$port.",
                    recoveryHint = "Verify the game supports network controller input and is listening on $host:$port."
                )
                onLog("WiFiCompanion", "WebSocket failed ($url): ${t.message}", true)
            }
        })
    }

    private fun connectUdp(host: String, port: Int) {
        scope.launch(Dispatchers.IO) {
            try {
                val addr = InetAddress.getByName(host)
                val sock = DatagramSocket()
                sock.soTimeout = 1000
                udpTargetAddress = addr
                udpTargetPort = port
                udpSocket = sock
                acquireWifiLock()
                _connectionState.value = TransportConnectionState.Connected(
                    transport = TransportType.WIFI_GAME_COMPANION,
                    peerName = "$host:$port (UDP)",
                    detail = "UDP socket bound for documented game endpoint (UDP is connectionless)",
                    activeClientCount = 1,
                    isFullGamepad = true
                )
                onLog("WiFiCompanion", "UDP target prepared for $host:$port", false)
            } catch (t: Throwable) {
                _connectionState.value = TransportConnectionState.Error(
                    message = "Unable to resolve or open UDP target $host:$port.",
                    recoveryHint = "Check the IP address and ensure your phone is on the same Wi-Fi LAN."
                )
                onLog("WiFiCompanion", "UDP setup error: ${t.message}", true)
            }
        }
    }

    fun sendInput(
        input: ControllerInputState,
        playerSlot: Int,
        deadZonePercent: Int,
        sensitivity: Float
    ): Boolean {
        if (_connectionState.value !is TransportConnectionState.Connected) return false
        val json = buildInputJson(input, playerSlot, deadZonePercent, sensitivity)
        return when (activeProtocol) {
            WifiCompanionProtocol.WEBSOCKET_JSON -> webSocket?.send(json) == true
            WifiCompanionProtocol.UDP_JSON -> {
                val sock = udpSocket ?: return false
                val addr = udpTargetAddress ?: return false
                val bytes = json.toByteArray(Charsets.UTF_8)
                scope.launch(Dispatchers.IO) {
                    runCatching {
                        sock.send(DatagramPacket(bytes, bytes.size, addr, udpTargetPort))
                    }
                }
                true
            }
        }
    }

    fun sendNeutralZero(playerSlot: Int) {
        sendInput(ControllerInputState(), playerSlot, 0, 1.0f)
    }

    fun disconnect() {
        webSocket?.close(1000, "User disconnected")
        webSocket = null
        runCatching { udpSocket?.close() }
        udpSocket = null
        udpTargetAddress = null
        releaseWifiLock()
        _connectionState.value = TransportConnectionState.Idle
    }

    fun release() {
        stopDiscovery()
        disconnect()
    }

    @Suppress("DEPRECATION")
    private fun acquireWifiLock() {
        if (wifiLock?.isHeld == true) return
        runCatching {
            val wifiMgr = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wifiMgr?.createWifiLock(mode, "playtogether_companion_lock")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseWifiLock() {
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        }
        wifiLock = null
    }

    private fun buildInputJson(
        input: ControllerInputState,
        playerSlot: Int,
        deadZonePercent: Int,
        sensitivity: Float
    ): String {
        val (lx, ly) = StickAxisMath.applyDeadZoneAndSensitivity(
            input.leftX,
            input.leftY,
            deadZonePercent,
            sensitivity
        )
        val (rx, ry) = StickAxisMath.applyDeadZoneAndSensitivity(
            input.rightX,
            input.rightY,
            deadZonePercent,
            sensitivity
        )
        return JSONObject().apply {
            put("type", "controller_input")
            put("playerSlot", playerSlot)
            put("dpad", input.dpad.hidValue.toInt())
            put("buttonsMask", input.buttonMask)
            put("a", input.isButtonPressed(ControllerButtonBit.A))
            put("b", input.isButtonPressed(ControllerButtonBit.B))
            put("x", input.isButtonPressed(ControllerButtonBit.X))
            put("y", input.isButtonPressed(ControllerButtonBit.Y))
            put("l1", input.isButtonPressed(ControllerButtonBit.L1))
            put("r1", input.isButtonPressed(ControllerButtonBit.R1))
            put("l2", input.isButtonPressed(ControllerButtonBit.L2))
            put("r2", input.isButtonPressed(ControllerButtonBit.R2))
            put("select", input.isButtonPressed(ControllerButtonBit.SELECT))
            put("start", input.isButtonPressed(ControllerButtonBit.START))
            put("menu", input.isButtonPressed(ControllerButtonBit.MENU))
            put("lx", lx.toDouble())
            put("ly", ly.toDouble())
            put("rx", rx.toDouble())
            put("ry", ry.toDouble())
            put("ts", input.timestampMs)
        }.toString()
    }
}
