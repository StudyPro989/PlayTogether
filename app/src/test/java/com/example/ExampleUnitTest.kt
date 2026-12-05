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
}
