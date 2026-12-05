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
}
