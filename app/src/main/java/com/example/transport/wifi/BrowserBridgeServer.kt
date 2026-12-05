package com.example.transport.wifi

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Base64
import com.example.data.model.ControllerButtonBit
import com.example.data.model.ControllerInputState
import com.example.data.model.StickAxisMath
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
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Local phone-hosted HTTP + RFC 6455 WebSocket server for TV Browser-Based Controller Bridge.
 * The TV's existing web browser opens the hosted URL and acts as the receiver for browser-based
 * games or web experiences—no PlayTogether TV app is installed or required.
 */
class BrowserBridgeServer(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onLog: (source: String, message: String, isError: Boolean) -> Unit
) {
    private val _connectionState = MutableStateFlow<TransportConnectionState>(TransportConnectionState.Idle)
    val connectionState: StateFlow<TransportConnectionState> = _connectionState.asStateFlow()

    private val _hostedUrl = MutableStateFlow<String?>(null)
    val hostedUrl: StateFlow<String?> = _hostedUrl.asStateFlow()

    private val _connectedClients = MutableStateFlow(0)
    val connectedClients: StateFlow<Int> = _connectedClients.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var keepAliveJob: Job? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private val wsClients = ConcurrentHashMap<String, OutputStream>()
    private val writeExecutor = Executors.newSingleThreadExecutor()

    fun startServer(preferredPort: Int = 8765) {
        if (!DeviceCapabilityChecker.isWifiConnected(context)) {
            _connectionState.value = TransportConnectionState.Error(
                message = "Wi-Fi is disconnected.",
                recoveryHint = "Connect your phone and TV to the same Wi-Fi network to host the browser bridge."
            )
            onLog("BrowserBridge", "Cannot start bridge: Wi-Fi disconnected.", true)
            return
        }
        val localIp = DeviceCapabilityChecker.getLocalWifiIpv4Address()
        if (localIp == null) {
            _connectionState.value = TransportConnectionState.Error(
                message = "Could not determine phone LAN IP address.",
                recoveryHint = "Check your Wi-Fi connection and retry."
            )
            return
        }

        stopServer()
        _connectionState.value = TransportConnectionState.Checking("Starting local HTTP/WebSocket bridge...")

        acceptJob = scope.launch(Dispatchers.IO) {
            try {
                val socket = runCatching {
                    ServerSocket().apply {
                        reuseAddress = true
                        bind(InetSocketAddress(preferredPort))
                    }
                }.getOrElse { ServerSocket(0) }
                serverSocket = socket
                val port = socket.localPort
                val url = "http://$localIp:$port"
                _hostedUrl.value = url
                _connectedClients.value = 0
                acquireWifiLock()
                _connectionState.value = TransportConnectionState.WaitingForPeer(
                    detail = "Browser Bridge active. Open this URL in your TV's web browser (browser acts as receiver for web games only).",
                    endpointInfo = url
                )
                onLog("BrowserBridge", "Hosting controller bridge at $url", false)

                keepAliveJob?.cancel()
                keepAliveJob = scope.launch(Dispatchers.IO) {
                    while (isActive && !socket.isClosed) {
                        delay(15_000)
                        if (wsClients.isNotEmpty()) {
                            writeExecutor.execute {
                                val deadClients = mutableListOf<String>()
                                wsClients.forEach { (id, out) ->
                                    try {
                                        synchronized(out) {
                                            out.write(byteArrayOf(0x89.toByte(), 0x00)) // RFC 6455 Ping
                                            out.flush()
                                        }
                                    } catch (_: Throwable) {
                                        deadClients.add(id)
                                    }
                                }
                                if (deadClients.isNotEmpty()) {
                                    deadClients.forEach { wsClients.remove(it) }
                                    updateClientState()
                                }
                            }
                        }
                    }
                }

                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch(Dispatchers.IO) {
                        handleClientSocket(client)
                    }
                }
            } catch (t: Throwable) {
                if (serverSocket?.isClosed != true) {
                    _connectionState.value = TransportConnectionState.Error(
                        message = "Browser Bridge failed to start: ${t.message}",
                        recoveryHint = "Ensure Wi-Fi is active and no firewall blocks local ports."
                    )
                    onLog("BrowserBridge", "Server error: ${t.message}", true)
                }
            }
        }
    }

    private fun handleClientSocket(socket: Socket) {
        val clientId = "${socket.inetAddress?.hostAddress}:${socket.port}"
        var wasWebSocket = false
        try {
            socket.tcpNoDelay = true
            socket.keepAlive = true
            val input = BufferedInputStream(socket.getInputStream())
            val output = socket.getOutputStream()
            val headerBytes = readHttpHeader(input) ?: run {
                socket.close()
                return
            }
            val headerText = headerBytes.toString(Charsets.UTF_8)
            val lines = headerText.split("\r\n")
            val requestLine = lines.firstOrNull().orEmpty()
            val headers = mutableMapOf<String, String>()
            lines.drop(1).forEach { line ->
                val idx = line.indexOf(':')
                if (idx > 0) {
                    headers[line.substring(0, idx).trim().lowercase()] =
                        line.substring(idx + 1).trim()
                }
            }

            val isWebSocket = headers["upgrade"]?.equals("websocket", ignoreCase = true) == true
            val wsKey = headers["sec-websocket-key"]

            if (isWebSocket && !wsKey.isNullOrBlank()) {
                val acceptKey = computeWebSocketAccept(wsKey)
                val handshakeResponse = buildString {
                    append("HTTP/1.1 101 Switching Protocols\r\n")
                    append("Upgrade: websocket\r\n")
                    append("Connection: Upgrade\r\n")
                    append("Sec-WebSocket-Accept: $acceptKey\r\n\r\n")
                }
                output.write(handshakeResponse.toByteArray(Charsets.UTF_8))
                output.flush()

                wsClients[clientId] = output
                wasWebSocket = true
                updateClientState()
                onLog("BrowserBridge", "TV browser WebSocket connected: $clientId", false)

                // Immediately push an initial neutral frame so the TV webpage shows Player status right away
                val initialFrame = encodeTextFrame(buildInputJson(ControllerInputState(), 1, 0, 1.0f))
                synchronized(output) {
                    output.write(initialFrame)
                    output.flush()
                }

                // Read frames until client disconnects (RFC 6455 close/ping handling)
                while (!socket.isClosed) {
                    val b1 = input.read()
                    if (b1 == -1) break
                    val b2 = input.read()
                    if (b2 == -1) break
                    val opcode = b1 and 0x0F
                    val masked = (b2 and 0x80) != 0
                    var payloadLen = (b2 and 0x7F).toLong()
                    if (payloadLen == 126L) {
                        val hi = input.read()
                        val lo = input.read()
                        if (hi == -1 || lo == -1) break
                        payloadLen = ((hi shl 8) or lo).toLong()
                    } else if (payloadLen == 127L) {
                        var len = 0L
                        var eof = false
                        for (i in 0 until 8) {
                            val b = input.read()
                            if (b == -1) {
                                eof = true
                                break
                            }
                            len = (len shl 8) or (b.toLong() and 0xFF)
                        }
                        if (eof) break
                        payloadLen = len
                    }
                    if (masked && !discardBytes(input, 4L)) break
                    if (!discardBytes(input, payloadLen)) break

                    if (opcode == 0x8) break // Close frame
                    if (opcode == 0x9) { // Ping -> Pong
                        synchronized(output) {
                            output.write(byteArrayOf(0x8A.toByte(), 0x00))
                            output.flush()
                        }
                    }
                }
            } else if (requestLine.startsWith("GET /favicon.ico")) {
                output.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
                output.flush()
                socket.close()
            } else if (requestLine.startsWith("GET")) {
                val html = buildReceiverHtml().toByteArray(Charsets.UTF_8)
                val response = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Type: text/html; charset=utf-8\r\n")
                    append("Content-Length: ${html.size}\r\n")
                    append("Cache-Control: no-store\r\n")
                    append("Connection: close\r\n\r\n")
                }
                output.write(response.toByteArray(Charsets.UTF_8))
                output.write(html)
                output.flush()
                socket.close()
            } else {
                socket.close()
            }
        } catch (t: Throwable) {
            if (wasWebSocket && serverSocket?.isClosed != true) {
                onLog("BrowserBridge", "TV browser socket dropped ($clientId): ${t.message}", true)
            }
        } finally {
            wsClients.remove(clientId)
            if (wasWebSocket && serverSocket?.isClosed != true) {
                onLog("BrowserBridge", "TV browser WebSocket disconnected: $clientId", false)
            }
            runCatching { socket.close() }
            updateClientState()
        }
    }

    private fun discardBytes(input: BufferedInputStream, count: Long): Boolean {
        var remaining = count
        while (remaining > 0) {
            val b = input.read()
            if (b == -1) return false
            remaining--
        }
        return true
    }

    private fun updateClientState() {
        val count = wsClients.size
        _connectedClients.value = count
        val url = _hostedUrl.value.orEmpty()
        if (serverSocket?.isClosed == false) {
            if (count > 0) {
                _connectionState.value = TransportConnectionState.Connected(
                    transport = TransportType.WIFI_BROWSER_BRIDGE,
                    peerName = "TV Browser ($count connected)",
                    detail = "Browser Bridge receiver active for compatible web games",
                    activeClientCount = count,
                    isFullGamepad = false
                )
            } else {
                _connectionState.value = TransportConnectionState.WaitingForPeer(
                    detail = "Waiting for TV browser to open the hosted receiver page.",
                    endpointInfo = url
                )
            }
        }
    }

    fun sendInput(
        input: ControllerInputState,
        playerSlot: Int,
        deadZonePercent: Int,
        sensitivity: Float
    ): Boolean {
        if (wsClients.isEmpty()) return false
        val json = buildInputJson(input, playerSlot, deadZonePercent, sensitivity)
        val frame = encodeTextFrame(json)

        // Write strictly off the main UI thread to avoid NetworkOnMainThreadException
        writeExecutor.execute {
            val deadClients = mutableListOf<String>()
            wsClients.forEach { (id, out) ->
                try {
                    synchronized(out) {
                        out.write(frame)
                        out.flush()
                    }
                } catch (_: Throwable) {
                    deadClients.add(id)
                }
            }
            if (deadClients.isNotEmpty()) {
                deadClients.forEach { wsClients.remove(it) }
                updateClientState()
            }
        }
        return true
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
            put("playerSlot", playerSlot)
            put("dpad", input.dpad.label)
            put("dpadCode", input.dpad.hidValue.toInt())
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

    fun sendNeutralZero(playerSlot: Int) {
        sendInput(ControllerInputState(), playerSlot, 0, 1.0f)
    }

    fun stopServer() {
        keepAliveJob?.cancel()
        keepAliveJob = null
        acceptJob?.cancel()
        acceptJob = null
        wsClients.values.forEach { runCatching { it.close() } }
        wsClients.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
        releaseWifiLock()
        _hostedUrl.value = null
        _connectedClients.value = 0
        _connectionState.value = TransportConnectionState.Idle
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
            wifiLock = wifiMgr?.createWifiLock(mode, "playtogether_browser_bridge_lock")?.apply {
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

    fun release() {
        stopServer()
        writeExecutor.shutdownNow()
    }

    private fun readHttpHeader(input: BufferedInputStream): ByteArray? {
        val baos = ByteArrayOutputStream()
        var prev3 = 0
        var prev2 = 0
        var prev1 = 0
        while (baos.size() < 16384) {
            val b = input.read()
            if (b == -1) return null
            baos.write(b)
            if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
                return baos.toByteArray()
            }
            prev3 = prev2
            prev2 = prev1
            prev1 = b
        }
        return null
    }

    private fun computeWebSocketAccept(key: String): String {
        val magic = key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        val hash = MessageDigest.getInstance("SHA-1").digest(magic.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    private fun encodeTextFrame(text: String): ByteArray {
        val payload = text.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        out.write(0x81) // FIN + text frame
        when {
            payload.size <= 125 -> out.write(payload.size)
            payload.size <= 65535 -> {
                out.write(126)
                out.write((payload.size ushr 8) and 0xFF)
                out.write(payload.size and 0xFF)
            }
            else -> {
                out.write(127)
                val len = payload.size.toLong()
                for (shift in 56 downTo 0 step 8) {
                    out.write(((len ushr shift) and 0xFF).toInt())
                }
            }
        }
        out.write(payload)
        return out.toByteArray()
    }

    private fun buildReceiverHtml(): String = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>PlayTogether — TV Browser Bridge</title>
          <style>
            body { margin:0; font-family: system-ui, -apple-system, sans-serif; background:#06080F; color:#F3F6FF; padding:24px; }
            .card { max-width:960px; margin:0 auto; background:#0D1221; border:1px solid #283454; border-radius:20px; padding:24px; }
            .top { display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px; }
            .badge { display:inline-block; padding:6px 14px; border-radius:999px; font-size:14px; font-weight:600; background:#151C2E; color:#00E5FF; border:1px solid #00E5FF44; }
            .badge.ok { color:#00E676; border-color:#00E67666; }
            .warn { margin-top:16px; padding:12px 16px; border-radius:12px; background:#1D2740; border-left:4px solid #FFB300; color:#FFE082; font-size:14px; }
            .grid { display:grid; grid-template-columns: repeat(auto-fit, minmax(260px, 1fr)); gap:16px; margin-top:20px; }
            .panel { background:#151C2E; border:1px solid #283454; border-radius:14px; padding:16px; }
            .mono { font-family: ui-monospace, monospace; color:#00E5FF; font-size:14px; line-height:1.6; }
            .btns { display:flex; flex-wrap:wrap; gap:8px; margin-top:10px; }
            .btn { padding:6px 11px; border-radius:8px; background:#0D1221; border:1px solid #283454; color:#6C7A9C; font-weight:700; font-size:13px; }
            .btn.on { background:#00E67633; border-color:#00E676; color:#00E676; }
            .sticks { display:flex; gap:16px; margin-top:12px; }
            .stick { width:84px; height:84px; border-radius:50%; background:#0D1221; border:1px solid #283454; position:relative; }
            .puck { width:24px; height:24px; border-radius:50%; background:#00E5FF; position:absolute; top:30px; left:30px; transition: transform 40ms linear; }
          </style>
        </head>
        <body>
          <div class="card">
            <div class="top">
              <div>
                <h1 style="margin:0;">PlayTogether — TV Browser Receiver</h1>
                <p style="margin:4px 0 0; color:#A3B1D1;">One TV. Multiple Controllers. More Fun.</p>
              </div>
              <span id="status" class="badge">Connecting WebSocket...</span>
            </div>
            <div class="warn">
              <strong>Browser Receiver Notice:</strong> This TV web browser tab is acting as the controller receiver.
              Live outputs below work inside compatible browser-based games/pages and cannot control native Android TV apps.
            </div>
            <div class="grid" id="players">
              <div class="panel"><h3>Connecting...</h3><p class="mono">Listening for controller packets from your phone.</p></div>
            </div>
          </div>
          <script>
            const statusEl = document.getElementById('status');
            const playersEl = document.getElementById('players');
            const slots = {};
            let packetCount = 0;
            function connectWs() {
              const wsProto = location.protocol === 'https:' ? 'wss:' : 'ws:';
              const ws = new WebSocket(wsProto + '//' + location.host + '/ws');
              ws.onopen = () => {
                statusEl.textContent = 'Receiver Connected (0 packets)';
                statusEl.classList.add('ok');
              };
              ws.onclose = () => {
                statusEl.textContent = 'Disconnected — Reconnecting...';
                statusEl.classList.remove('ok');
                setTimeout(connectWs, 1500);
              };
              ws.onmessage = (evt) => {
                try {
                  const s = JSON.parse(evt.data);
                  packetCount++;
                  statusEl.textContent = 'Receiver Connected (' + packetCount + ' packets)';
                  slots[s.playerSlot || 1] = s;
                  window.dispatchEvent(new CustomEvent('playtogether-input', { detail: s }));
                  renderPlayers();
                } catch (e) {}
              };
            }
            const allButtons = ['a','b','x','y','l1','r1','l2','r2','select','start','menu'];
            const renderedKey = { value: '' };
            function ensurePlayerCards(keys) {
              const keyStr = keys.join(',');
              if (renderedKey.value === keyStr) return;
              renderedKey.value = keyStr;
              playersEl.innerHTML = keys.map(k => {
                const btnHtml = allButtons.map(b =>
                  '<span id="p' + k + '-b-' + b + '" class="btn">' + b.toUpperCase() + '</span>'
                ).join('');
                return '<div class="panel" id="panel-' + k + '">' +
                  '<h3 style="margin:0 0 6px;">Player ' + k + '</h3>' +
                  '<div class="mono" id="p' + k + '-dpad">D-Pad: Center</div>' +
                  '<div class="btns">' + btnHtml + '</div>' +
                  '<div class="sticks">' +
                    '<div><div class="stick"><div id="p' + k + '-lpuck" class="puck"></div></div><div id="p' + k + '-ltxt" class="mono" style="text-align:center;">L (0.00, 0.00)</div></div>' +
                    '<div><div class="stick"><div id="p' + k + '-rpuck" class="puck" style="background:#9D4EDD;"></div></div><div id="p' + k + '-rtxt" class="mono" style="text-align:center;">R (0.00, 0.00)</div></div>' +
                  '</div></div>';
              }).join('');
            }
            function renderPlayers() {
              const keys = Object.keys(slots).sort();
              ensurePlayerCards(keys);
              keys.forEach(k => {
                const p = slots[k];
                const dpadEl = document.getElementById('p' + k + '-dpad');
                if (dpadEl) dpadEl.textContent = 'D-Pad: ' + (p.dpad || 'Center');
                allButtons.forEach(b => {
                  const btnEl = document.getElementById('p' + k + '-b-' + b);
                  if (btnEl) btnEl.className = p[b] ? 'btn on' : 'btn';
                });
                const lx = p.lx || 0, ly = p.ly || 0, rx = p.rx || 0, ry = p.ry || 0;
                const lp = document.getElementById('p' + k + '-lpuck');
                if (lp) lp.style.transform = 'translate(' + (lx * 26) + 'px,' + (ly * 26) + 'px)';
                const rp = document.getElementById('p' + k + '-rpuck');
                if (rp) rp.style.transform = 'translate(' + (rx * 26) + 'px,' + (ry * 26) + 'px)';
                const lt = document.getElementById('p' + k + '-ltxt');
                if (lt) lt.textContent = 'L (' + lx.toFixed(2) + ', ' + ly.toFixed(2) + ')';
                const rt = document.getElementById('p' + k + '-rtxt');
                if (rt) rt.textContent = 'R (' + rx.toFixed(2) + ', ' + ry.toFixed(2) + ')';
              });
            }
            connectWs();
          </script>
        </body>
        </html>
    """.trimIndent()
}
