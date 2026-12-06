package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CompatibilityStatus
import com.example.data.model.TransportConnectionState
import com.example.transport.DeviceCapabilityChecker
import com.example.transport.bluetooth.BluetoothHardwareStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches PlayTogether`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("PlayTogether", appName)
    }

    @Test
    fun `unsupported bluetooth hid hardware reports not supported honestly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val report = DeviceCapabilityChecker.buildCompatibilityReport(
            context = context,
            btStatus = BluetoothHardwareStatus(
                hasHardware = true,
                isEnabled = true,
                isApiSupported = true,
                hasPermissions = true,
                hidProxyAvailable = false
            ),
            btState = TransportConnectionState.Unsupported("Unsupported", "Try Wi-Fi"),
            wifiState = TransportConnectionState.Idle
        )
        val hidItem = report.first { it.id == "phone_hid_profile" }
        assertEquals(CompatibilityStatus.NOT_SUPPORTED, hidItem.status)
        assertTrue(hidItem.summary.contains("does not support Bluetooth HID", ignoreCase = true))
    }

    @Test
    fun `tv remote protobuf parser extracts RemoteSetActive and RemotePingRequest val1`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined)
        val client = com.example.transport.wifi.AndroidTvRemoteClient(context, scope) { _, _, _ -> }

        // RemoteMessage: field 2 (RemoteSetActive { active=622 }), field 8 (RemotePingRequest { val1=42 })
        // field 2 tag = (2<<3)|2 = 0x12, len=3, payload: 0x08 0xEE 0x04 (622 = 0x26E -> varint EE 04)
        // field 8 tag = (8<<3)|2 = 0x42, len=2, payload: 0x08 0x2A (42)
        val frame = byteArrayOf(
            0x12, 0x03, 0x08, 0xEE.toByte(), 0x04,
            0x42, 0x02, 0x08, 0x2A
        )
        val fields = client.parseProtobufFields(frame)
        assertTrue(fields.containsKey(2))
        assertTrue(fields.containsKey(8))
        assertEquals(622, client.parseFirstVarintField(fields[2]!!, 1))
        assertEquals(42, client.parseFirstVarintField(fields[8]!!, 1))
    }

    @Test
    fun `tv remote protobuf parser handles 10-byte negative varints and RemoteError`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined)
        val client = com.example.transport.wifi.AndroidTvRemoteClient(context, scope) { _, _, _ -> }

        // field 8 (RemotePingRequest { val1 = -1 encoded as 10-byte 64-bit varint }), field 3 (RemoteError {})
        val frame = byteArrayOf(
            0x42, 0x0B, 0x08,
            0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
            0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x01,
            0x1A, 0x00
        )
        val fields = client.parseProtobufFields(frame)
        assertTrue(fields.containsKey(8))
        assertTrue(fields.containsKey(3))
        assertEquals(-1, client.parseFirstVarintField(fields[8]!!, 1))
    }

    @Test
    fun `tv remote persists client certificate and completes mTLS secret agreement`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined)
        val clientA = com.example.transport.wifi.AndroidTvRemoteClient(context, scope) { _, _, _ -> }
        val clientB = com.example.transport.wifi.AndroidTvRemoteClient(context, scope) { _, _, _ -> }

        val idA = clientA.getOrCreateClientCertificate()
        val idB = clientB.getOrCreateClientCertificate()
        assertEquals(idA.certificate, idB.certificate)
        assertEquals(idA.privateKey, idB.privateKey)

        // Generate independent self-signed cert via a second temp client dir to simulate the TV server cert
        val tvKpg = java.security.KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val tvKp = tvKpg.generateKeyPair()
        val tvKey = tvKp.public as java.security.interfaces.RSAPublicKey
        val clientKey = idA.certificate.publicKey as java.security.interfaces.RSAPublicKey

        val nonce = byteArrayOf(0x5A)
        val expectedSecret = clientA.computePairingSecret(clientKey, tvKey, byteArrayOf(0x00, 0x00, nonce[0]))
        val displayedPinBytes = byteArrayOf(expectedSecret[0], expectedSecret[1], nonce[0])
        val recomputed = clientB.computePairingSecret(clientKey, tvKey, displayedPinBytes)

        assertTrue(expectedSecret.contentEquals(recomputed))
        assertEquals(displayedPinBytes[0], recomputed[0])
        assertEquals(displayedPinBytes[1], recomputed[1])
    }
}
