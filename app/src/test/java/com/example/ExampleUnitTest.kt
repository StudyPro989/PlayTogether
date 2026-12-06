package com.example

import com.example.data.model.ControllerButtonBit
import com.example.data.model.ControllerInputState
import com.example.data.model.DpadDirection
import com.example.data.model.StickAxisMath
import com.example.transport.bluetooth.HidReportEncoder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `neutral input produces zeroed 7-byte HID report`() {
        val report = HidReportEncoder.encodeReport(ControllerInputState())
        assertArrayEquals(byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00), report)
    }

    @Test
    fun `simultaneous buttons and dpad encode accurately`() {
        val state = ControllerInputState(
            dpad = DpadDirection.NORTH_EAST,
            buttonMask = ControllerButtonBit.A or ControllerButtonBit.R1 or ControllerButtonBit.START,
            leftX = 1.0f,
            leftY = -1.0f,
            rightX = 0.0f,
            rightY = 0.0f
        )
        val report = HidReportEncoder.encodeReport(state, deadZonePercent = 10, sensitivity = 1.0f)
        assertEquals(0x02.toByte(), report[0])
        assertEquals((ControllerButtonBit.A or ControllerButtonBit.R1).toByte(), report[1])
        assertEquals(((ControllerButtonBit.START ushr 8) and 0xFF).toByte(), report[2])
        assertTrue(report[3] > 80)
        assertTrue(report[4] < -80)
    }

    @Test
    fun `dead zone suppresses small stick drift`() {
        val (x, y) = StickAxisMath.applyDeadZoneAndSensitivity(
            rawX = 0.08f,
            rawY = -0.06f,
            deadZonePercent = 15,
            sensitivity = 1.0f
        )
        assertEquals(0f, x, 0.0001f)
        assertEquals(0f, y, 0.0001f)
    }

    @Test
    fun `hid gamepad descriptor ends with EndCollection and avoids leaked Unit or Physical tags`() {
        val desc = HidReportEncoder.GAMEPAD_REPORT_DESCRIPTOR
        assertTrue(desc.isNotEmpty())
        assertEquals(0x05.toByte(), desc[0])
        assertEquals(0x01.toByte(), desc[1])
        assertEquals(0xC0.toByte(), desc.last())

        // Walk short HID items (tag+size) so operand bytes like Usage(Rz)=0x35 aren't misread as tags
        var idx = 0
        var openCollections = 0
        while (idx < desc.size) {
            val prefix = desc[idx].toInt() and 0xFF
            val sizeCode = prefix and 0x03
            val dataLen = if (sizeCode == 3) 4 else sizeCode
            val tagWithoutSize = prefix and 0xFC
            if (tagWithoutSize == 0xA0) openCollections++
            if (tagWithoutSize == 0xC0) openCollections--
            // Global tags: Physical Min (0x34), Physical Max (0x44), Unit (0x64)
            assertTrue("Unexpected Physical/Unit global tag 0x%02X at $idx".format(prefix),
                tagWithoutSize != 0x34 && tagWithoutSize != 0x44 && tagWithoutSize != 0x64
            )
            idx += 1 + dataLen
        }
        assertEquals(desc.size, idx)
        assertEquals(0, openCollections)
    }

    @Test
    fun `tv remote loopback mTLS delivers client cert and matches pairing secret`() {
        val clientIdentity = com.example.transport.wifi.AndroidTvRemoteClient.generateClientIdentity()
        val tvIdentity = com.example.transport.wifi.AndroidTvRemoteClient.generateClientIdentity()

        val clientCtx = com.example.transport.wifi.AndroidTvRemoteClient.createSslContextForIdentity(clientIdentity)

        // Build standard PKCS12 server SSLContext representing Android TV port 6467
        val serverKs = java.security.KeyStore.getInstance("PKCS12").apply {
            load(null, null)
            setKeyEntry("tv", tvIdentity.privateKey, CharArray(0), arrayOf(tvIdentity.certificate))
        }
        val serverKmf = javax.net.ssl.KeyManagerFactory.getInstance(javax.net.ssl.KeyManagerFactory.getDefaultAlgorithm()).apply {
            init(serverKs, CharArray(0))
        }
        val trustAll = arrayOf<javax.net.ssl.TrustManager>(object : javax.net.ssl.X509TrustManager {
            override fun checkClientTrusted(chain: Array<out java.security.cert.X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out java.security.cert.X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
        })
        val serverCtx = (java.security.Security.getProvider("SunJSSE")
            ?.let { javax.net.ssl.SSLContext.getInstance("TLS", it) }
            ?: javax.net.ssl.SSLContext.getInstance("TLS")).apply {
            init(serverKmf.keyManagers, trustAll, java.security.SecureRandom())
        }

        val serverSocket = (serverCtx.serverSocketFactory.createServerSocket(0) as javax.net.ssl.SSLServerSocket).apply {
            needClientAuth = true
        }
        val serverSeenClientCert = java.util.concurrent.atomic.AtomicReference<java.security.cert.X509Certificate?>()
        val serverError = java.util.concurrent.atomic.AtomicReference<Throwable?>()
        val serverThread = Thread {
            try {
                val accepted = serverSocket.accept() as javax.net.ssl.SSLSocket
                accepted.use { s ->
                    s.soTimeout = 5000
                    s.startHandshake()
                    val b = s.inputStream.read()
                    assertEquals(0x42, b)
                    serverSeenClientCert.set(s.session.peerCertificates?.firstOrNull() as? java.security.cert.X509Certificate)
                    s.outputStream.write(0x43)
                    s.outputStream.flush()
                }
            } catch (t: Throwable) {
                serverError.set(t)
            }
        }
        serverThread.start()

        val clientSock = (clientCtx.socketFactory.createSocket() as javax.net.ssl.SSLSocket).apply {
            connect(java.net.InetSocketAddress("127.0.0.1", serverSocket.localPort), 3000)
        }
        clientSock.use { s ->
            s.soTimeout = 5000
            s.startHandshake()
            s.outputStream.write(0x42)
            s.outputStream.flush()
            try {
                assertEquals(0x43, s.inputStream.read())
            } catch (t: Throwable) {
                serverThread.join(2000)
                throw AssertionError("Client read failed: ${t.message}; serverError=${serverError.get()}", t)
            }

            val localCert = s.session.localCertificates?.firstOrNull() as? java.security.cert.X509Certificate
            val remoteCert = s.session.peerCertificates?.firstOrNull() as? java.security.cert.X509Certificate
            assertEquals(clientIdentity.certificate, localCert)
            assertEquals(tvIdentity.certificate, remoteCert)

            val nonce = byteArrayOf(0x7E)
            val tvExpected = com.example.transport.wifi.AndroidTvRemoteClient.computePairingSecret(
                clientKey = localCert!!.publicKey as java.security.interfaces.RSAPublicKey,
                serverKey = remoteCert!!.publicKey as java.security.interfaces.RSAPublicKey,
                pinBytes = byteArrayOf(0x00, 0x00, nonce[0])
            )
            val displayedPin = byteArrayOf(tvExpected[0], tvExpected[1], nonce[0])
            val clientComputed = com.example.transport.wifi.AndroidTvRemoteClient.computePairingSecret(
                clientKey = localCert.publicKey as java.security.interfaces.RSAPublicKey,
                serverKey = remoteCert.publicKey as java.security.interfaces.RSAPublicKey,
                pinBytes = displayedPin
            )
            assertArrayEquals(tvExpected, clientComputed)
            assertEquals(displayedPin[0], clientComputed[0])
            assertEquals(displayedPin[1], clientComputed[1])
        }
        serverThread.join(5000)
        serverSocket.close()
        serverError.get()?.let { throw AssertionError("Server mTLS handshake failed", it) }
        assertEquals(clientIdentity.certificate, serverSeenClientCert.get())
    }

    @Test
    fun `tv remote loopback mTLS with conscrypt provider`() {
        val conscryptProvider = Class.forName("org.conscrypt.OpenSSLProvider")
            .getDeclaredConstructor()
            .newInstance() as java.security.Provider
        val pos = java.security.Security.insertProviderAt(conscryptProvider, 1)
        try {
            `tv remote loopback mTLS delivers client cert and matches pairing secret`()
        } finally {
            if (pos != -1) {
                java.security.Security.removeProvider(conscryptProvider.name)
            }
        }
    }

    @Test
    fun `tv remote resolvePairingSecret matches 1-byte and 2-byte nonce variants`() {
        val clientId = com.example.transport.wifi.AndroidTvRemoteClient.generateClientIdentity()
        val serverId = com.example.transport.wifi.AndroidTvRemoteClient.generateClientIdentity()
        val clientKey = clientId.certificate.publicKey as java.security.interfaces.RSAPublicKey
        val serverKey = serverId.certificate.publicKey as java.security.interfaces.RSAPublicKey

        // Variant 1: 2-byte checksum + 1-byte nonce
        val expectedNonce1 = com.example.transport.wifi.AndroidTvRemoteClient.computePairingSecret(
            clientKey, serverKey, byteArrayOf(0x00, 0x00, 0x3A), nonceOffset = 2
        )
        val pinNonce1 = byteArrayOf(expectedNonce1[0], expectedNonce1[1], 0x3A)
        val res1 = com.example.transport.wifi.AndroidTvRemoteClient.resolvePairingSecret(clientKey, serverKey, pinNonce1)
        assertTrue(res1.checksumMatch)
        assertArrayEquals(expectedNonce1, res1.secret)

        // Variant 2: 1-byte checksum + 2-byte nonce (code[:2] + code[2:])
        val expectedNonce2 = com.example.transport.wifi.AndroidTvRemoteClient.computePairingSecret(
            clientKey, serverKey, byteArrayOf(0x00, 0x4F, 0x91.toByte()), nonceOffset = 1
        )
        val pinNonce2 = byteArrayOf(expectedNonce2[0], 0x4F, 0x91.toByte())
        val res2 = com.example.transport.wifi.AndroidTvRemoteClient.resolvePairingSecret(clientKey, serverKey, pinNonce2)
        assertTrue(res2.checksumMatch)
        assertArrayEquals(expectedNonce2, res2.secret)
    }

    @Test
    fun `controller modes expose distinct labels and TV remote inputs encode cleanly`() {
        val modes = com.example.data.model.ControllerMode.entries
        assertEquals(3, modes.size)
        assertEquals(
            setOf("Dual-Stick", "Arcade D-Pad", "TV Remote"),
            modes.map { it.shortLabel }.toSet()
        )
        assertTrue(modes.all { it.displayName.isNotBlank() && it.subtitle.isNotBlank() })

        // Verify TV Remote layout inputs (D-Pad + OK(A), Back(B), Home(SELECT), Menu(MENU))
        // produce accurate HID report bytes with zeroed analog sticks.
        val tvNavMask = ControllerButtonBit.A or ControllerButtonBit.B or
            ControllerButtonBit.SELECT or ControllerButtonBit.MENU
        val tvNavState = ControllerInputState(
            dpad = DpadDirection.WEST,
            buttonMask = tvNavMask
        )
        val report = HidReportEncoder.encodeReport(tvNavState)
        assertEquals(DpadDirection.WEST.hidValue, report[0])
        assertEquals((tvNavMask and 0xFF).toByte(), report[1])
        assertEquals(((tvNavMask ushr 8) and 0xFF).toByte(), report[2])
        assertEquals(0.toByte(), report[3])
        assertEquals(0.toByte(), report[4])
        assertEquals(0.toByte(), report[5])
        assertEquals(0.toByte(), report[6])
    }

    @Test
    fun `controller models include PS5 DualSense and produce distinct ergonomic layouts`() {
        val models = com.example.data.model.ControllerModel.entries
        assertTrue(models.contains(com.example.data.model.ControllerModel.PS5_DUALSENSE))
        assertTrue(models.contains(com.example.data.model.ControllerModel.PS4_DUALSHOCK))
        assertTrue(models.contains(com.example.data.model.ControllerModel.XBOX_SERIES))
        assertTrue(models.contains(com.example.data.model.ControllerModel.SWITCH_PRO))
        assertTrue(models.contains(com.example.data.model.ControllerModel.RETRO_SNES))

        // PS5 DualSense: Symmetrical lower sticks, D-Pad positioned higher on the left than Left Stick
        val ps5Elements = com.example.data.local.DefaultProfilePresets.elementsForModel(
            com.example.data.model.ControllerModel.PS5_DUALSENSE
        ).associateBy { it.controlType }
        val ps5LeftStick = ps5Elements.getValue(com.example.data.model.ControlType.LEFT_STICK.name)
        val ps5RightStick = ps5Elements.getValue(com.example.data.model.ControlType.RIGHT_STICK.name)
        val ps5Dpad = ps5Elements.getValue(com.example.data.model.ControlType.DPAD.name)
        assertEquals(ps5LeftStick.offsetYFraction, ps5RightStick.offsetYFraction, 0.001f)
        assertTrue(ps5Dpad.offsetYFraction < ps5LeftStick.offsetYFraction)
        assertEquals("Create", com.example.data.model.ControllerModel.PS5_DUALSENSE.selectLabel)
        assertEquals("Options", com.example.data.model.ControllerModel.PS5_DUALSENSE.startLabel)

        // Xbox Series: Asymmetrical offset sticks (Left Stick higher than D-Pad and Right Stick)
        val xboxElements = com.example.data.local.DefaultProfilePresets.elementsForModel(
            com.example.data.model.ControllerModel.XBOX_SERIES
        ).associateBy { it.controlType }
        val xboxLeftStick = xboxElements.getValue(com.example.data.model.ControlType.LEFT_STICK.name)
        val xboxRightStick = xboxElements.getValue(com.example.data.model.ControlType.RIGHT_STICK.name)
        val xboxDpad = xboxElements.getValue(com.example.data.model.ControlType.DPAD.name)
        assertTrue(xboxLeftStick.offsetYFraction < xboxDpad.offsetYFraction)
        assertTrue(xboxLeftStick.offsetYFraction < xboxRightStick.offsetYFraction)
        assertEquals("LB", com.example.data.model.ControllerModel.XBOX_SERIES.l1Label)
        assertEquals("RT", com.example.data.model.ControllerModel.XBOX_SERIES.r2Label)
    }

    @Test
    fun `tv remote resolves full game keys and analog stick directions in gamepad modes`() {
        val gameInput = ControllerInputState(
            leftX = 0.85f,
            leftY = -0.80f,
            buttonMask = ControllerButtonBit.A or ControllerButtonBit.X or ControllerButtonBit.L1 or ControllerButtonBit.START
        )
        val gameKeys = com.example.transport.TransportCoordinator.resolveTvRemoteKeys(
            input = gameInput,
            controllerMode = com.example.data.model.ControllerMode.DUAL_STICK
        )
        assertTrue(gameKeys.contains(com.example.transport.wifi.TvRemoteKey.DPAD_RIGHT))
        assertTrue(gameKeys.contains(com.example.transport.wifi.TvRemoteKey.DPAD_UP))
        assertTrue(gameKeys.contains(com.example.transport.wifi.TvRemoteKey.BUTTON_A))
        assertTrue(gameKeys.contains(com.example.transport.wifi.TvRemoteKey.BUTTON_X))
        assertTrue(gameKeys.contains(com.example.transport.wifi.TvRemoteKey.BUTTON_L1))
        assertTrue(gameKeys.contains(com.example.transport.wifi.TvRemoteKey.BUTTON_START))

        val navInput = ControllerInputState(
            dpad = DpadDirection.SOUTH_EAST,
            buttonMask = ControllerButtonBit.A or ControllerButtonBit.B
        )
        val navKeys = com.example.transport.TransportCoordinator.resolveTvRemoteKeys(
            input = navInput,
            controllerMode = com.example.data.model.ControllerMode.TV_REMOTE
        )
        assertTrue(navKeys.contains(com.example.transport.wifi.TvRemoteKey.DPAD_DOWN))
        assertTrue(navKeys.contains(com.example.transport.wifi.TvRemoteKey.DPAD_RIGHT))
        assertTrue(navKeys.contains(com.example.transport.wifi.TvRemoteKey.DPAD_CENTER))
        assertTrue(navKeys.contains(com.example.transport.wifi.TvRemoteKey.BACK))
    }
}
