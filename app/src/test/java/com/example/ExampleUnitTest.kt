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
}
