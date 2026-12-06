package com.example.transport.wifi

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.example.data.model.DiscoveredNetworkEndpoint
import com.example.data.model.TransportConnectionState
import com.example.data.model.TransportType
import com.example.transport.DeviceCapabilityChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.Socket
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Principal
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.KeyManager
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager

enum class TvRemoteDirection(val protoValue: Int) {
    START_LONG(1),
    END_LONG(2),
    SHORT(3)
}

enum class TvRemoteKey(val keyCode: Int, val label: String) {
    DPAD_UP(19, "Up"),
    DPAD_DOWN(20, "Down"),
    DPAD_LEFT(21, "Left"),
    DPAD_RIGHT(22, "Right"),
    DPAD_CENTER(23, "OK"),
    BACK(4, "Back"),
    HOME(3, "Home"),
    MENU(82, "Menu"),
    BUTTON_A(96, "A"),
    BUTTON_B(97, "B"),
    BUTTON_X(99, "X"),
    BUTTON_Y(100, "Y"),
    BUTTON_L1(102, "L1"),
    BUTTON_R1(103, "R1"),
    BUTTON_L2(104, "L2"),
    BUTTON_R2(105, "R2"),
    BUTTON_START(108, "Start"),
    BUTTON_SELECT(109, "Select"),
    BUTTON_MODE(110, "Mode")
}

/**
 * Basic Android TV Network Remote client implementing Android TV Remote Protocol v2:
 * - mDNS discovery via _androidtvremote2._tcp.
 * - Mutual TLS pairing on port 6467 with 6-character PIN displayed on the TV screen
 * - Protobuf-framed key commands on port 6466
 *
 * Strictly exposes navigation keys (D-Pad, OK, Back, Home, Menu) and is NEVER advertised
 * as a full gamepad.
 */
class AndroidTvRemoteClient(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onLog: (source: String, message: String, isError: Boolean) -> Unit
) {
    private val _connectionState = MutableStateFlow<TransportConnectionState>(TransportConnectionState.Idle)
    val connectionState: StateFlow<TransportConnectionState> = _connectionState.asStateFlow()

    private val _discoveredTvs = MutableStateFlow<List<DiscoveredNetworkEndpoint>>(emptyList())
    val discoveredTvs: StateFlow<List<DiscoveredNetworkEndpoint>> = _discoveredTvs.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val nsdManager: NsdManager? = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var scanJob: Job? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    private var connectJob: Job? = null
    private var pairingJob: Job? = null
    private var pairingSocket: SSLSocket? = null
    private var pairingServerCert: X509Certificate? = null
    private var pendingHost: String = ""
    private var pendingName: String = ""

    private var remoteSocket: SSLSocket? = null
    private var remoteOut: OutputStream? = null
    private var remoteReadJob: Job? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private val sessionGeneration = AtomicInteger(0)
    private val remoteWriteLock = Any()
    private val remoteWriteExecutor = Executors.newSingleThreadExecutor()
    private val certLock = Any()
    @Volatile
    private var cachedIdentity: ClientIdentity? = null

    fun startDiscovery() {
        if (!DeviceCapabilityChecker.isWifiConnected(context)) {
            _connectionState.value = TransportConnectionState.Error(
                message = "Wi-Fi is disconnected.",
                recoveryHint = "Connect your phone and TV to the same Wi-Fi network."
            )
            return
        }
        stopDiscovery()
        _discoveredTvs.value = emptyList()
        _isScanning.value = true
        onLog("TvRemoteV2", "Discovering _androidtvremote2._tcp. services on LAN...", false)

        runCatching {
            val wifiMgr = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifiMgr?.createMulticastLock("playtogether_tv_remote_nsd")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isScanning.value = false
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                _discoveredTvs.value = _discoveredTvs.value.filterNot { it.serviceName == serviceInfo.serviceName }
            }
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                resolveTvService(serviceInfo)
            }
        }
        discoveryListener = listener
        runCatching {
            nsdManager?.discoverServices("_androidtvremote2._tcp.", NsdManager.PROTOCOL_DNS_SD, listener)
        }

        scanJob = scope.launch {
            delay(10_000)
            stopDiscovery()
        }
    }

    fun stopDiscovery() {
        scanJob?.cancel()
        scanJob = null
        discoveryListener?.let { runCatching { nsdManager?.stopServiceDiscovery(it) } }
        discoveryListener = null
        runCatching { if (multicastLock?.isHeld == true) multicastLock?.release() }
        multicastLock = null
        _isScanning.value = false
    }

    @Suppress("DEPRECATION")
    private fun resolveTvService(info: NsdServiceInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                nsdManager?.registerServiceInfoCallback(
                    info,
                    { it.run() },
                    object : NsdManager.ServiceInfoCallback {
                        override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {}
                        override fun onServiceUpdated(resolved: NsdServiceInfo) {
                            val addrs = resolved.hostAddresses.filter { !it.isLoopbackAddress }
                            val host = (addrs.firstOrNull { it is Inet4Address } ?: addrs.firstOrNull())?.hostAddress ?: return
                            addTv(resolved.serviceName, host, resolved.port)
                            runCatching { nsdManager?.unregisterServiceInfoCallback(this) }
                        }
                        override fun onServiceLost() {}
                        override fun onServiceInfoCallbackUnregistered() {}
                    }
                )
            }
        } else {
            runCatching {
                nsdManager?.resolveService(info, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(si: NsdServiceInfo, errorCode: Int) {}
                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                        val host = resolved.host?.takeUnless { it.isLoopbackAddress }?.hostAddress ?: return
                        addTv(resolved.serviceName, host, resolved.port)
                    }
                })
            }
        }
    }

    private fun addTv(name: String, host: String, port: Int) {
        val endpoint = DiscoveredNetworkEndpoint(name, "_androidtvremote2._tcp.", host, port)
        val current = _discoveredTvs.value
        if (current.none { it.host == host }) {
            _discoveredTvs.value = current + endpoint
            onLog("TvRemoteV2", "Found Android TV: $name ($host)", false)
        }
    }

    fun connectOrPair(host: String, tvName: String = host) {
        val cleanHost = host.trim()
        if (cleanHost.isBlank()) {
            _connectionState.value = TransportConnectionState.Error(
                message = "Enter a valid TV IP address.",
                recoveryHint = "Discover your TV or check the IP address in TV Network Settings."
            )
            return
        }
        val myGeneration = disconnectInternal(resetStateToIdle = false)
        pendingHost = cleanHost
        pendingName = tvName.ifBlank { cleanHost }
        _connectionState.value = TransportConnectionState.Checking("Connecting to $pendingName ($cleanHost)...")

        connectJob = scope.launch(Dispatchers.IO) {
            // Try direct remote session on port 6466 first if already trusted
            if (tryOpenRemoteSession(cleanHost, pendingName, myGeneration)) {
                return@launch
            }
            if (sessionGeneration.get() != myGeneration) return@launch
            // Otherwise initiate pairing handshake on port 6467
            startPairingSession(cleanHost, pendingName, myGeneration)
        }
    }

    private fun startPairingSession(host: String, tvName: String, myGeneration: Int) {
        try {
            val ssl = createSslContext()
            val socket = ssl.socketFactory.createSocket() as SSLSocket
            socket.tcpNoDelay = true
            socket.keepAlive = true
            socket.connect(InetSocketAddress(host, 6467), 5000)
            socket.startHandshake()
            socket.soTimeout = 10_000
            val peerCert = socket.session.peerCertificates.firstOrNull() as? X509Certificate
                ?: throw IllegalStateException("TV did not provide TLS certificate")
            if (sessionGeneration.get() != myGeneration) {
                runCatching { socket.close() }
                return
            }
            pairingSocket = socket
            pairingServerCert = peerCert

            val out = socket.outputStream
            val input = socket.inputStream

            // PairingRequest (protocolVersion=2, status=200, pairingRequest={serviceName, clientName})
            val pairingReq = buildPairingMessage(
                fieldTag = 10, // pairingRequest
                inner = encodeStringField(1, "playtogether") + encodeStringField(2, "PlayTogether Phone")
            )
            writeVarintFrame(out, pairingReq)
            val reqAck = readVarintFrame(input)
                ?: throw IllegalStateException("TV closed pairing channel after PairingRequest")
            val reqStatus = parseFirstVarintField(reqAck, 2)
            if (reqStatus != null && reqStatus != 200) {
                throw IllegalStateException("TV rejected PairingRequest (status=$reqStatus)")
            }

            // PairingOption (inputEncodings=[{type=3(HEX), symbolLength=6}], preferredRole=1)
            val encoding = encodeVarintField(1, 3) + encodeVarintField(2, 6)
            val pairingOpt = buildPairingMessage(
                fieldTag = 20, // pairingOption
                inner = encodeBytesField(1, encoding) + encodeVarintField(3, 1)
            )
            writeVarintFrame(out, pairingOpt)
            val optAck = readVarintFrame(input)
                ?: throw IllegalStateException("TV closed pairing channel after PairingOption")
            val optStatus = parseFirstVarintField(optAck, 2)
            if (optStatus != null && optStatus != 200) {
                throw IllegalStateException("TV rejected PairingOption (status=$optStatus)")
            }

            // PairingConfiguration (encoding={type=3, symbolLength=6}, clientRole=1)
            val pairingCfg = buildPairingMessage(
                fieldTag = 30, // pairingConfiguration
                inner = encodeBytesField(1, encoding) + encodeVarintField(2, 1)
            )
            writeVarintFrame(out, pairingCfg)
            val cfgAck = readVarintFrame(input)
                ?: throw IllegalStateException("TV closed pairing channel after PairingConfiguration")
            val cfgStatus = parseFirstVarintField(cfgAck, 2)
            if (cfgStatus != null && cfgStatus != 200) {
                throw IllegalStateException("TV rejected PairingConfiguration (status=$cfgStatus)")
            }

            // Allow idle wait while the user reads the 6-character code on the TV screen
            socket.soTimeout = 0
            acquireWifiLock()

            if (sessionGeneration.get() != myGeneration) {
                closePairingSocket()
                return
            }

            _connectionState.value = TransportConnectionState.PairingRequired(
                targetName = tvName,
                targetHost = host,
                prompt = "Enter the 6-character code displayed on your TV screen."
            )
            onLog("TvRemoteV2", "PIN prompt active on $tvName ($host:6467)", false)
        } catch (t: Throwable) {
            if (sessionGeneration.get() != myGeneration) return
            closePairingSocket()
            releaseWifiLock()
            _connectionState.value = TransportConnectionState.Error(
                message = "Could not connect to Android TV Remote service at $host (${t.message ?: t.javaClass.simpleName}).",
                recoveryHint = "Ensure Android TV / Google TV is awake on the same Wi-Fi network and supports Google TV Remote v2."
            )
            onLog("TvRemoteV2", "Pairing handshake error: ${t.message}", true)
        }
    }

    fun submitPairingPin(pinHex: String) {
        val cleanPin = pinHex.trim().uppercase()
        if (cleanPin.length < 4) {
            _connectionState.value = TransportConnectionState.Error(
                message = "Enter the full code shown on your TV.",
                recoveryHint = "Check your TV screen for the 6-character hex code."
            )
            return
        }

        val myGeneration = sessionGeneration.get()
        pairingJob?.cancel()
        pairingJob = scope.launch(Dispatchers.IO) {
            try {
                val sock = pairingSocket ?: throw IllegalStateException("Pairing socket closed before verification")
                if (sock.isClosed) throw IllegalStateException("TV closed pairing connection while waiting for code")
                val serverCert = pairingServerCert ?: throw IllegalStateException("Missing TV certificate")
                val localCert = sock.session.localCertificates?.firstOrNull() as? X509Certificate
                if (localCert == null) {
                    throw IllegalStateException("Phone TLS client certificate was not sent during pairing handshake")
                }

                val clientKey = localCert.publicKey as? RSAPublicKey
                    ?: throw IllegalStateException("Unsupported client key type: ${localCert.publicKey.algorithm}")
                val serverKey = serverCert.publicKey as? RSAPublicKey
                    ?: throw IllegalStateException("Unsupported TV key type: ${serverCert.publicKey.algorithm}")
                val pinBytes = hexToBytes(cleanPin)
                if (pinBytes.size < 3) throw IllegalArgumentException("PIN must be 6 hex characters")

                val resolution = resolvePairingSecret(clientKey, serverKey, pinBytes)
                val secret = resolution.secret
                val checksumMatch = resolution.checksumMatch
                onLog(
                    "TvRemoteV2",
                    "Computed pairing secret (variant=${resolution.variant}, checksumMatch=$checksumMatch, pinPrefix=${cleanPin.take(4)})",
                    !checksumMatch
                )

                sock.soTimeout = 10_000
                val pairingSecretMsg = buildPairingMessage(
                    fieldTag = 40, // pairingSecret
                    inner = encodeBytesField(1, secret)
                )
                writeVarintFrame(sock.outputStream, pairingSecretMsg)
                val secretAck = readVarintFrame(sock.inputStream)
                    ?: throw IllegalStateException(
                        if (!checksumMatch) {
                            "Pairing code mismatch — check the 6-character code on your TV and try again"
                        } else {
                            "TV closed pairing channel without PairingSecretAck"
                        }
                    )
                val ackStatus = parseFirstVarintField(secretAck, 2)
                if (ackStatus != null && ackStatus != 200) {
                    throw IllegalStateException("TV rejected pairing code (status=$ackStatus, checksumMatch=$checksumMatch, variant=${resolution.variant})")
                }
                closePairingSocket()
                if (sessionGeneration.get() != myGeneration) return@launch

                onLog("TvRemoteV2", "Pairing secret accepted. Opening remote control session...", false)
                delay(350)
                if (sessionGeneration.get() != myGeneration) return@launch
                var opened = tryOpenRemoteSession(pendingHost, pendingName, myGeneration)
                if (!opened && sessionGeneration.get() == myGeneration) {
                    delay(500)
                    opened = tryOpenRemoteSession(pendingHost, pendingName, myGeneration)
                }
                if (!opened && sessionGeneration.get() == myGeneration) {
                    releaseWifiLock()
                    _connectionState.value = TransportConnectionState.Error(
                        message = "Pairing succeeded, but remote session port 6466 did not open.",
                        recoveryHint = "Try tapping the TV again to connect."
                    )
                }
            } catch (t: Throwable) {
                if (sessionGeneration.get() != myGeneration) return@launch
                closePairingSocket()
                releaseWifiLock()
                val detail = t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
                _connectionState.value = TransportConnectionState.Error(
                    message = "Pairing failed: $detail",
                    recoveryHint = "Tap Connect / Pair Remote again and enter the new 6-character code from your TV."
                )
                onLog("TvRemoteV2", "PIN verification failed: $detail", true)
            }
        }
    }

    internal fun computePairingSecret(
        clientKey: RSAPublicKey,
        serverKey: RSAPublicKey,
        pinBytes: ByteArray
    ): ByteArray = Companion.computePairingSecret(clientKey, serverKey, pinBytes)

    private fun tryOpenRemoteSession(host: String, tvName: String, myGeneration: Int): Boolean {
        return try {
            val ssl = createSslContext()
            val socket = ssl.socketFactory.createSocket() as SSLSocket
            socket.tcpNoDelay = true
            socket.keepAlive = true
            socket.connect(InetSocketAddress(host, 6466), 3500)
            socket.startHandshake()

            // Wait briefly for TV's RemoteConfigure / RemoteSetActive BEFORE marking Connected.
            // Over TLS 1.3, unpaired TVs finish startHandshake() and immediately close port 6466
            // at the application layer; waiting for the first frame prevents "Connected" from blinking
            // and allows falling through to startPairingSession() (port 6467 PIN code).
            socket.soTimeout = 3000

            val sdkRelease = Build.VERSION.RELEASE.orEmpty().ifBlank { "14" }
            val deviceInfo = encodeStringField(1, Build.MODEL) +
                encodeStringField(2, Build.MANUFACTURER) +
                encodeVarintField(3, 1) +
                encodeStringField(4, sdkRelease) +
                encodeStringField(5, "com.aistudio.playtogether") +
                encodeStringField(6, "1.0")
            val configure = encodeVarintField(1, 622) + encodeBytesField(2, deviceInfo)
            val configureMsg = encodeBytesField(1, configure)
            val outStream = socket.outputStream
            synchronized(remoteWriteLock) {
                writeVarintFrame(outStream, configureMsg)
            }

            val input = socket.inputStream
            val firstFrame = readVarintFrame(input)
                ?: throw IllegalStateException("TV closed port 6466 before RemoteConfigure handshake (pairing needed)")
            socket.soTimeout = 0

            val firstFields = parseProtobufFields(firstFrame)
            if (firstFields.containsKey(3)) {
                throw IllegalStateException("TV returned RemoteError during handshake (re-pairing needed)")
            }

            // Only reply with RemoteSetActive when the TV explicitly sends RemoteSetActive (field 2),
            // never prematurely on RemoteConfigure (field 1).
            if (firstFields.containsKey(2)) {
                val rawActive = firstFields[2]?.let { parseFirstVarintField(it, 1) } ?: 622
                val activeFeatures = if (rawActive == 0) 622 else rawActive
                val setActiveMsg = encodeBytesField(2, encodeVarintField(1, activeFeatures))
                synchronized(remoteWriteLock) {
                    writeVarintFrame(outStream, setActiveMsg)
                }
                onLog("TvRemoteV2", "Replied to RemoteSetActive (features=$activeFeatures).", false)
            }

            if (sessionGeneration.get() != myGeneration) {
                runCatching { socket.close() }
                return false
            }

            remoteSocket = socket
            remoteOut = outStream
            acquireWifiLock()

            _connectionState.value = TransportConnectionState.Connected(
                transport = TransportType.WIFI_TV_REMOTE,
                peerName = tvName,
                detail = "Basic TV Remote Navigation only (D-Pad, OK, Back, Home, Menu) — not a full gamepad",
                activeClientCount = 1,
                isFullGamepad = false
            )
            onLog("TvRemoteV2", "Remote TLS session verified on $tvName ($host:6466)", false)

            remoteReadJob?.cancel()
            remoteReadJob = scope.launch(Dispatchers.IO) {
                var unexpectedDisconnectReason: String? = null
                try {
                    while (isActive && !socket.isClosed && sessionGeneration.get() == myGeneration) {
                        val frame = readVarintFrame(input)
                        if (frame == null) {
                            unexpectedDisconnectReason = "TV closed the Wi-Fi Remote session."
                            break
                        }
                        val fields = parseProtobufFields(frame)

                        if (fields.containsKey(2)) {
                            val rawActive = fields[2]?.let { parseFirstVarintField(it, 1) } ?: 622
                            val activeFeatures = if (rawActive == 0) 622 else rawActive
                            val setActiveMsg = encodeBytesField(2, encodeVarintField(1, activeFeatures))
                            synchronized(remoteWriteLock) {
                                writeVarintFrame(outStream, setActiveMsg)
                            }
                            onLog("TvRemoteV2", "Completed RemoteSetActive handshake (features=$activeFeatures).", false)
                        }

                        if (fields.containsKey(40)) {
                            onLog("TvRemoteV2", "TV confirmed RemoteStart — session active.", false)
                        }

                        if (fields.containsKey(3)) {
                            unexpectedDisconnectReason = "TV rejected or ended the remote control session."
                            onLog("TvRemoteV2", "TV reported RemoteError on remote channel.", true)
                            break
                        }

                        // Reply to RemotePingRequest (field 8) with RemotePingResponse (field 9, val1)
                        val pingBytes = fields[8]
                        if (pingBytes != null) {
                            val val1 = parseFirstVarintField(pingBytes, 1) ?: 0
                            val pingResponse = encodeBytesField(9, encodeVarintField(1, val1))
                            synchronized(remoteWriteLock) {
                                writeVarintFrame(outStream, pingResponse)
                            }
                        }
                    }
                    if (sessionGeneration.get() == myGeneration) {
                        onLog("TvRemoteV2", unexpectedDisconnectReason ?: "Remote session closed by TV ($tvName).", true)
                    }
                } catch (t: Throwable) {
                    if (!socket.isClosed && sessionGeneration.get() == myGeneration) {
                        unexpectedDisconnectReason = t.message ?: "Connection lost"
                        onLog("TvRemoteV2", "Remote session disconnected: ${t.message}", true)
                    }
                } finally {
                    runCatching { socket.close() }
                    if (sessionGeneration.get() == myGeneration) {
                        releaseWifiLock()
                        if (remoteSocket === socket) {
                            remoteSocket = null
                            remoteOut = null
                        }
                        val currentState = _connectionState.value
                        if (currentState is TransportConnectionState.Connected &&
                            currentState.transport == TransportType.WIFI_TV_REMOTE
                        ) {
                            _connectionState.value = if (unexpectedDisconnectReason != null) {
                                TransportConnectionState.Error(
                                    message = "Disconnected from $tvName ($host).",
                                    recoveryHint = "Keep your TV awake on the same Wi-Fi network, then tap Connect / Pair Remote to reconnect."
                                )
                            } else {
                                TransportConnectionState.Idle
                            }
                        }
                    }
                }
            }
            true
        } catch (t: Throwable) {
            onLog("TvRemoteV2", "Port 6466 not ready on $host (${t.message}); starting PIN pairing...", false)
            if (sessionGeneration.get() == myGeneration) {
                runCatching { remoteSocket?.close() }
                remoteSocket = null
                remoteOut = null
            }
            false
        }
    }

    fun sendKey(key: TvRemoteKey): Boolean = sendKeyDirection(key, TvRemoteDirection.SHORT)

    fun sendKeyDirection(key: TvRemoteKey, direction: TvRemoteDirection): Boolean {
        val out = remoteOut ?: return false
        val myGeneration = sessionGeneration.get()
        runCatching {
            remoteWriteExecutor.execute {
                if (sessionGeneration.get() != myGeneration) return@execute
                runCatching {
                    val frame = encodeRemoteKeyInjectFrame(key.keyCode, direction.protoValue)
                    synchronized(remoteWriteLock) {
                        writeVarintFrame(out, frame)
                    }
                }.onFailure {
                    onLog("TvRemoteV2", "Failed to send ${key.label} (${direction.name}): ${it.message}", true)
                    if (sessionGeneration.get() == myGeneration) {
                        disconnectInternal(resetStateToIdle = false)
                        _connectionState.value = TransportConnectionState.Error(
                            message = "Lost connection to $pendingName while sending ${key.label}.",
                            recoveryHint = "Ensure your TV is awake on the same Wi-Fi network and reconnect."
                        )
                    }
                }
            }
        }.onFailure { return false }
        return true
    }

    fun disconnect() {
        disconnectInternal(resetStateToIdle = true)
    }

    private fun disconnectInternal(resetStateToIdle: Boolean): Int {
        val newGen = sessionGeneration.incrementAndGet()
        connectJob?.cancel()
        connectJob = null
        pairingJob?.cancel()
        pairingJob = null
        remoteReadJob?.cancel()
        remoteReadJob = null
        closePairingSocket()
        runCatching { remoteSocket?.close() }
        remoteSocket = null
        remoteOut = null
        releaseWifiLock()
        if (resetStateToIdle) {
            _connectionState.value = TransportConnectionState.Idle
        }
        return newGen
    }

    fun release() {
        stopDiscovery()
        disconnect()
        remoteWriteExecutor.shutdownNow()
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
            wifiLock = wifiMgr?.createWifiLock(mode, "playtogether_tv_remote_lock")?.apply {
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

    private fun closePairingSocket() {
        runCatching { pairingSocket?.close() }
        pairingSocket = null
        pairingServerCert = null
    }

    // ---- Protobuf & Varint framing helpers ----
    private fun writeVarintFrame(out: OutputStream, payload: ByteArray) {
        val buf = ByteArrayOutputStream()
        writeVarint(buf, payload.size)
        buf.write(payload)
        out.write(buf.toByteArray())
        out.flush()
    }

    private fun readVarintFrame(input: InputStream): ByteArray? {
        val len = readVarint(input) ?: return null
        if (len <= 0 || len > 1_048_576) return null
        val data = ByteArray(len)
        DataInputStream(input).readFully(data)
        return data
    }

    private fun writeVarint(out: ByteArrayOutputStream, value: Int) {
        var v = value
        while ((v and 0x7F.inv()) != 0) {
            out.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        out.write(v and 0x7F)
    }

    private fun readVarint(input: InputStream): Int? {
        var result = 0L
        var shift = 0
        while (shift < 64) {
            val b = input.read()
            if (b == -1) return null
            result = result or ((b.toLong() and 0x7FL) shl shift)
            if ((b and 0x80) == 0) return result.toInt()
            shift += 7
        }
        return null
    }

    private fun buildPairingMessage(fieldTag: Int, inner: ByteArray): ByteArray {
        return encodeVarintField(1, 2) + encodeVarintField(2, 200) + encodeBytesField(fieldTag, inner)
    }

    private fun encodeVarintField(fieldNumber: Int, value: Int): ByteArray {
        val out = ByteArrayOutputStream()
        writeVarint(out, (fieldNumber shl 3) or 0)
        writeVarint(out, value)
        return out.toByteArray()
    }

    private fun encodeStringField(fieldNumber: Int, value: String): ByteArray =
        encodeBytesField(fieldNumber, value.toByteArray(Charsets.UTF_8))

    private fun encodeBytesField(fieldNumber: Int, bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        writeVarint(out, (fieldNumber shl 3) or 2)
        writeVarint(out, bytes.size)
        out.write(bytes)
        return out.toByteArray()
    }

    internal fun encodeRemoteKeyInjectFrame(keyCode: Int, directionValue: Int): ByteArray {
        val keyInject = encodeVarintField(1, keyCode) + encodeVarintField(2, directionValue)
        return encodeBytesField(10, keyInject)
    }

    internal fun parseProtobufFields(bytes: ByteArray): Map<Int, ByteArray> {
        val result = mutableMapOf<Int, ByteArray>()
        var idx = 0
        while (idx < bytes.size) {
            val (tagLong, nextIdx) = readVarintFromBytes(bytes, idx) ?: break
            val tag = tagLong.toInt()
            idx = nextIdx
            val fieldNum = tag ushr 3
            val wireType = tag and 0x07
            when (wireType) {
                0 -> {
                    val (_, afterVal) = readVarintFromBytes(bytes, idx) ?: break
                    result[fieldNum] = bytes.copyOfRange(idx, afterVal)
                    idx = afterVal
                }
                1 -> {
                    if (idx + 8 > bytes.size) break
                    result[fieldNum] = bytes.copyOfRange(idx, idx + 8)
                    idx += 8
                }
                2 -> {
                    val (lenLong, afterLen) = readVarintFromBytes(bytes, idx) ?: break
                    val len = lenLong.toInt()
                    if (len < 0 || afterLen + len > bytes.size) break
                    result[fieldNum] = bytes.copyOfRange(afterLen, afterLen + len)
                    idx = afterLen + len
                }
                5 -> {
                    if (idx + 4 > bytes.size) break
                    result[fieldNum] = bytes.copyOfRange(idx, idx + 4)
                    idx += 4
                }
                else -> break
            }
        }
        return result
    }

    internal fun parseFirstVarintField(bytes: ByteArray, targetField: Int): Int? {
        var idx = 0
        while (idx < bytes.size) {
            val (tagLong, nextIdx) = readVarintFromBytes(bytes, idx) ?: break
            val tag = tagLong.toInt()
            idx = nextIdx
            val fieldNum = tag ushr 3
            val wireType = tag and 0x07
            when (wireType) {
                0 -> {
                    val (v, afterVal) = readVarintFromBytes(bytes, idx) ?: break
                    if (fieldNum == targetField) return v.toInt()
                    idx = afterVal
                }
                1 -> idx += 8
                2 -> {
                    val (lenLong, afterLen) = readVarintFromBytes(bytes, idx) ?: break
                    val len = lenLong.toInt()
                    if (len < 0 || afterLen + len > bytes.size) break
                    idx = afterLen + len
                }
                5 -> idx += 4
                else -> break
            }
        }
        return null
    }

    private fun readVarintFromBytes(bytes: ByteArray, startIdx: Int): Pair<Long, Int>? {
        var idx = startIdx
        var result = 0L
        var shift = 0
        while (idx < bytes.size && shift < 64) {
            val b = bytes[idx++].toInt() and 0xFF
            result = result or ((b.toLong() and 0x7FL) shl shift)
            if ((b and 0x80) == 0) return result to idx
            shift += 7
        }
        return null
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = if (hex.length % 2 == 0) hex else "0$hex"
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    internal fun createSslContext(): SSLContext = createSslContextForIdentity(getOrCreateClientCertificate())

    internal fun getOrCreateClientCertificate(): ClientIdentity {
        cachedIdentity?.let { return it }
        synchronized(certLock) {
            cachedIdentity?.let { return it }
            val keyFile = File(context.filesDir, "playtogether_tv_key.pk8")
            val certFile = File(context.filesDir, "playtogether_tv_cert.der")
            if (keyFile.exists() && certFile.exists()) {
                val loaded = runCatching {
                    val keyBytes = keyFile.readBytes()
                    val certBytes = certFile.readBytes()
                    val privateKey = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(keyBytes))
                    val cert = CertificateFactory.getInstance("X.509")
                        .generateCertificate(ByteArrayInputStream(certBytes)) as X509Certificate
                    ClientIdentity(privateKey, cert)
                }.getOrNull()
                if (loaded != null) {
                    cachedIdentity = loaded
                    return loaded
                }
            }

            val identity = generateClientIdentity()
            runCatching {
                keyFile.writeBytes(identity.privateKey.encoded)
                certFile.writeBytes(identity.certificate.encoded)
            }.onFailure {
                onLog("TvRemoteV2", "Warning: could not persist client cert to disk: ${it.message}", true)
            }
            cachedIdentity = identity
            return identity
        }
    }

    internal data class ClientIdentity(val privateKey: PrivateKey, val certificate: X509Certificate)

    internal data class PairingSecretResolution(
        val secret: ByteArray,
        val checksumMatch: Boolean,
        val variant: String
    )

    companion object {
        internal fun resolvePairingSecret(
            clientKey: RSAPublicKey,
            serverKey: RSAPublicKey,
            pinBytes: ByteArray
        ): PairingSecretResolution {
            require(pinBytes.size >= 3) { "PIN must be at least 3 bytes (6 hex characters)" }

            // 1. Standard client-first with 2-byte checksum prefix + 1-byte nonce (pinBytes[2])
            val c2sNonce1 = computePairingSecret(clientKey, serverKey, pinBytes, nonceOffset = 2)
            if (c2sNonce1.size >= 2 && c2sNonce1[0] == pinBytes[0] && c2sNonce1[1] == pinBytes[1]) {
                return PairingSecretResolution(c2sNonce1, true, "c2s_nonce1")
            }

            // 2. Android TV Remote v2 / androidtvremote2 format: 1-byte checksum (code[:2]) + 2-byte nonce (code[2:])
            val c2sNonce2 = computePairingSecret(clientKey, serverKey, pinBytes, nonceOffset = 1)
            if (c2sNonce2.isNotEmpty() && c2sNonce2[0] == pinBytes[0]) {
                return PairingSecretResolution(c2sNonce2, true, "c2s_nonce2")
            }

            // 3. Reversed key order fallbacks in case peer treats output/input certificate ordering inversely
            val s2cNonce1 = computePairingSecret(serverKey, clientKey, pinBytes, nonceOffset = 2)
            if (s2cNonce1.size >= 2 && s2cNonce1[0] == pinBytes[0] && s2cNonce1[1] == pinBytes[1]) {
                return PairingSecretResolution(s2cNonce1, true, "s2c_nonce1")
            }

            val s2cNonce2 = computePairingSecret(serverKey, clientKey, pinBytes, nonceOffset = 1)
            if (s2cNonce2.isNotEmpty() && s2cNonce2[0] == pinBytes[0]) {
                return PairingSecretResolution(s2cNonce2, true, "s2c_nonce2")
            }

            return PairingSecretResolution(c2sNonce1, false, "none")
        }

        internal fun computePairingSecret(
            clientKey: RSAPublicKey,
            serverKey: RSAPublicKey,
            pinBytes: ByteArray,
            nonceOffset: Int = 2
        ): ByteArray {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(unsignedModulus(clientKey))
            digest.update(unsignedBytes(clientKey.publicExponent))
            digest.update(unsignedModulus(serverKey))
            digest.update(unsignedBytes(serverKey.publicExponent))
            digest.update(pinBytes, nonceOffset, pinBytes.size - nonceOffset)
            return digest.digest()
        }

        internal fun generateClientIdentity(): ClientIdentity {
            val kpg = KeyPairGenerator.getInstance("RSA")
            kpg.initialize(2048)
            val kp = kpg.generateKeyPair()
            val cert = buildSelfSignedX509(kp)
            return ClientIdentity(kp.private, cert)
        }

        internal fun createSslContextForIdentity(identity: ClientIdentity): SSLContext {
            val keyManager = object : X509ExtendedKeyManager() {
                private val alias = "playtogether"

                override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? =
                    if (keyType == null || keyType.startsWith("RSA", ignoreCase = true)) arrayOf(alias) else null

                override fun chooseClientAlias(
                    keyTypes: Array<out String>?,
                    issuers: Array<out Principal>?,
                    socket: Socket?
                ): String? {
                    val supportsRsa = keyTypes == null || keyTypes.any { it.startsWith("RSA", ignoreCase = true) }
                    return if (supportsRsa) alias else null
                }

                override fun chooseEngineClientAlias(
                    keyTypes: Array<out String>?,
                    issuers: Array<out Principal>?,
                    engine: SSLEngine?
                ): String? {
                    val supportsRsa = keyTypes == null || keyTypes.any { it.startsWith("RSA", ignoreCase = true) }
                    return if (supportsRsa) alias else null
                }

                override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? = null
                override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?): String? = null
                override fun getCertificateChain(alias: String?): Array<X509Certificate>? =
                    if (alias == this.alias) arrayOf(identity.certificate) else null
                override fun getPrivateKey(alias: String?): PrivateKey? =
                    if (alias == this.alias) identity.privateKey else null
            }

            val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            })

            return SSLContext.getInstance("TLS").apply {
                init(arrayOf<KeyManager>(keyManager), trustAll, SecureRandom())
            }
        }

        private fun unsignedModulus(key: RSAPublicKey): ByteArray = unsignedBytes(key.modulus)

        private fun unsignedBytes(bi: BigInteger): ByteArray {
            val raw = bi.toByteArray()
            var start = 0
            while (start < raw.size - 1 && raw[start] == 0.toByte()) {
                start++
            }
            return if (start == 0) raw else raw.copyOfRange(start, raw.size)
        }

        internal fun buildSelfSignedX509(kp: KeyPair): X509Certificate {
            val serial = BigInteger(64, SecureRandom()).abs().let { if (it == BigInteger.ZERO) BigInteger.ONE else it }
            val cnBytes = "PlayTogether".toByteArray(Charsets.UTF_8)
            val rdn = derSeq(derSet(derSeq(derOid(byteArrayOf(0x55, 0x04, 0x03)) + derTag(0x0C, cnBytes))))
            val now = Date(System.currentTimeMillis() - 86_400_000L)
            val expiry = Date(System.currentTimeMillis() + 315_360_000_000L) // ~10 years
            val validity = derSeq(derUtcTime(now) + derUtcTime(expiry))
            val sha256WithRsaAlg = derSeq(
                derOid(byteArrayOf(0x2A, 0x86.toByte(), 0x48, 0x86.toByte(), 0xF7.toByte(), 0x0D, 0x01, 0x01, 0x0B)) +
                    byteArrayOf(0x05, 0x00)
            )
            val tbsCert = derSeq(
                derTag(0xA0, derInteger(BigInteger.valueOf(2))) +
                    derInteger(serial) +
                    sha256WithRsaAlg +
                    rdn +
                    validity +
                    rdn +
                    kp.public.encoded
            )
            val sig = Signature.getInstance("SHA256withRSA").apply {
                initSign(kp.private)
                update(tbsCert)
            }.sign()
            val fullCertDer = derSeq(tbsCert + sha256WithRsaAlg + derBitString(sig))
            val cf = CertificateFactory.getInstance("X.509")
            return cf.generateCertificate(ByteArrayInputStream(fullCertDer)) as X509Certificate
        }

        private fun derTag(tag: Int, content: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            out.write(tag)
            val len = content.size
            when {
                len < 128 -> out.write(len)
                len <= 0xFF -> { out.write(0x81); out.write(len) }
                else -> { out.write(0x82); out.write(len ushr 8); out.write(len and 0xFF) }
            }
            out.write(content)
            return out.toByteArray()
        }

        private fun derSeq(content: ByteArray) = derTag(0x30, content)
        private fun derSet(content: ByteArray) = derTag(0x31, content)
        private fun derOid(bytes: ByteArray) = derTag(0x06, bytes)
        private fun derInteger(value: BigInteger) = derTag(0x02, value.toByteArray())
        private fun derBitString(bytes: ByteArray) = derTag(0x03, byteArrayOf(0x00) + bytes)
        private fun derUtcTime(date: Date): ByteArray {
            val fmt = java.text.SimpleDateFormat("yyMMddHHmmss'Z'", java.util.Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("UTC")
            }
            return derTag(0x17, fmt.format(date).toByteArray(Charsets.US_ASCII))
        }
    }
}
