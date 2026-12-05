package com.example.transport.bluetooth

import com.example.data.model.ControllerInputState
import com.example.data.model.StickAxisMath

object HidReportEncoder {
    const val REPORT_ID: Int = 1

    /**
     * Standard USB/Bluetooth HID Gamepad Report Descriptor:
     * - Report ID 1
     * - 4-bit Hat Switch (D-Pad: 1..8, 0 = neutral) + 4-bit constant padding
     * - 16 Buttons (2 bytes: A, B, X, Y, L1, R1, L2, R2, Select, Start, Menu, L3, R3 + 3 spare)
     * - 4 Analog Axes (X, Y, Z, Rz) signed 8-bit (-127..127)
     */
    val GAMEPAD_REPORT_DESCRIPTOR: ByteArray = byteArrayOf(
        0x05, 0x01,        // Usage Page (Generic Desktop Ctrls)
        0x09, 0x05,        // Usage (Game Pad)
        0xA1.toByte(), 0x01, // Collection (Application)
        0x85.toByte(), 0x01, //   Report ID (1)

        // Hat switch (D-pad)
        0x05, 0x01,        //   Usage Page (Generic Desktop Ctrls)
        0x09, 0x39,        //   Usage (Hat switch)
        0x15, 0x01,        //   Logical Minimum (1)
        0x25, 0x08,        //   Logical Maximum (8)
        0x35, 0x00,        //   Physical Minimum (0)
        0x46, 0x3B, 0x01,  //   Physical Maximum (315)
        0x65, 0x14,        //   Unit (System: English Rotation, Degrees)
        0x75, 0x04,        //   Report Size (4)
        0x95.toByte(), 0x01, //   Report Count (1)
        0x81.toByte(), 0x42, //   Input (Data,Var,Abs,Null State)

        // 4-bit padding
        0x75, 0x04,        //   Report Size (4)
        0x95.toByte(), 0x01, //   Report Count (1)
        0x81.toByte(), 0x03, //   Input (Const,Var,Abs)

        // 16 Buttons (2 bytes)
        0x05, 0x09,        //   Usage Page (Button)
        0x19, 0x01,        //   Usage Minimum (Button 1)
        0x29, 0x10,        //   Usage Maximum (Button 16)
        0x15, 0x00,        //   Logical Minimum (0)
        0x25, 0x01,        //   Logical Maximum (1)
        0x75, 0x01,        //   Report Size (1)
        0x95.toByte(), 0x10, //   Report Count (16)
        0x81.toByte(), 0x02, //   Input (Data,Var,Abs)

        // 4 Analog Axes: Left (X, Y) and Right (Z, Rz)
        0x05, 0x01,        //   Usage Page (Generic Desktop Ctrls)
        0x09, 0x30,        //   Usage (X)
        0x09, 0x31,        //   Usage (Y)
        0x09, 0x32,        //   Usage (Z)
        0x09, 0x35,        //   Usage (Rz)
        0x15, 0x81.toByte(), //   Logical Minimum (-127)
        0x25, 0x7F,        //   Logical Maximum (127)
        0x75, 0x08,        //   Report Size (8)
        0x95.toByte(), 0x04, //   Report Count (4)
        0x81.toByte(), 0x02, //   Input (Data,Var,Abs)

        0xC0.toByte()      // End Collection
    )

    fun encodeReport(
        input: ControllerInputState,
        deadZonePercent: Int = 12,
        sensitivity: Float = 1.0f
    ): ByteArray {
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

        val btnLow = (input.buttonMask and 0xFF).toByte()
        val btnHigh = ((input.buttonMask ushr 8) and 0xFF).toByte()

        return byteArrayOf(
            input.dpad.hidValue,
            btnLow,
            btnHigh,
            StickAxisMath.toSignedHidByte(lx),
            StickAxisMath.toSignedHidByte(ly),
            StickAxisMath.toSignedHidByte(rx),
            StickAxisMath.toSignedHidByte(ry)
        )
    }

    fun neutralReport(): ByteArray = byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)

    fun formatHex(bytes: ByteArray): String =
        bytes.joinToString(" ") { b -> "%02X".format(b.toInt() and 0xFF) }
}
