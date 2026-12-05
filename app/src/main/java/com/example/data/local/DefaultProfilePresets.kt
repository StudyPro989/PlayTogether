package com.example.data.local

import com.example.data.model.ControlType
import com.example.data.model.ProfileLayoutType

object DefaultProfilePresets {

    fun dualStickConsoleElements(profileId: Long = 0L): List<ControlElementEntity> = listOf(
        // Shoulder triggers (top edges)
        ControlElementEntity(profileId = profileId, controlType = ControlType.L2.name, offsetXFraction = 0.08f, offsetYFraction = 0.12f, scale = 0.95f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.L1.name, offsetXFraction = 0.19f, offsetYFraction = 0.12f, scale = 0.95f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.R1.name, offsetXFraction = 0.81f, offsetYFraction = 0.12f, scale = 0.95f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.R2.name, offsetXFraction = 0.92f, offsetYFraction = 0.12f, scale = 0.95f),

        // Center system pills
        ControlElementEntity(profileId = profileId, controlType = ControlType.SELECT.name, offsetXFraction = 0.40f, offsetYFraction = 0.24f, scale = 0.9f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.MENU.name, offsetXFraction = 0.50f, offsetYFraction = 0.24f, scale = 0.9f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.START.name, offsetXFraction = 0.60f, offsetYFraction = 0.24f, scale = 0.9f),

        // Left side: Primary analog stick + D-Pad below/inward
        ControlElementEntity(profileId = profileId, controlType = ControlType.LEFT_STICK.name, offsetXFraction = 0.16f, offsetYFraction = 0.46f, scale = 1.0f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.DPAD.name, offsetXFraction = 0.30f, offsetYFraction = 0.74f, scale = 1.0f),

        // Right side: ABXY diamond + Right analog stick inward
        ControlElementEntity(profileId = profileId, controlType = ControlType.BTN_Y.name, offsetXFraction = 0.84f, offsetYFraction = 0.36f, scale = 1.0f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.BTN_X.name, offsetXFraction = 0.76f, offsetYFraction = 0.50f, scale = 1.0f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.BTN_B.name, offsetXFraction = 0.92f, offsetYFraction = 0.50f, scale = 1.0f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.BTN_A.name, offsetXFraction = 0.84f, offsetYFraction = 0.64f, scale = 1.0f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.RIGHT_STICK.name, offsetXFraction = 0.66f, offsetYFraction = 0.74f, scale = 0.95f)
    )

    fun compactDpadElements(profileId: Long = 0L): List<ControlElementEntity> = listOf(
        ControlElementEntity(profileId = profileId, controlType = ControlType.L1.name, offsetXFraction = 0.12f, offsetYFraction = 0.14f, scale = 1.0f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.R1.name, offsetXFraction = 0.88f, offsetYFraction = 0.14f, scale = 1.0f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.SELECT.name, offsetXFraction = 0.40f, offsetYFraction = 0.24f, scale = 0.95f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.MENU.name, offsetXFraction = 0.50f, offsetYFraction = 0.24f, scale = 0.95f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.START.name, offsetXFraction = 0.60f, offsetYFraction = 0.24f, scale = 0.95f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.DPAD.name, offsetXFraction = 0.20f, offsetYFraction = 0.58f, scale = 1.15f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.BTN_Y.name, offsetXFraction = 0.82f, offsetYFraction = 0.38f, scale = 1.08f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.BTN_X.name, offsetXFraction = 0.73f, offsetYFraction = 0.54f, scale = 1.08f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.BTN_B.name, offsetXFraction = 0.91f, offsetYFraction = 0.54f, scale = 1.08f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.BTN_A.name, offsetXFraction = 0.82f, offsetYFraction = 0.70f, scale = 1.08f),
        ControlElementEntity(profileId = profileId, controlType = ControlType.LEFT_STICK.name, offsetXFraction = 0.35f, offsetYFraction = 0.74f, scale = 0.9f, visible = false),
        ControlElementEntity(profileId = profileId, controlType = ControlType.RIGHT_STICK.name, offsetXFraction = 0.65f, offsetYFraction = 0.74f, scale = 0.9f, visible = false),
        ControlElementEntity(profileId = profileId, controlType = ControlType.L2.name, offsetXFraction = 0.08f, offsetYFraction = 0.26f, scale = 0.9f, visible = false),
        ControlElementEntity(profileId = profileId, controlType = ControlType.R2.name, offsetXFraction = 0.92f, offsetYFraction = 0.26f, scale = 0.9f, visible = false)
    )

    fun defaultDualStickProfile() = ControllerProfileEntity(
        name = "Console Dual-Stick",
        layoutType = ProfileLayoutType.DUAL_STICK_CONSOLE.name,
        isDefault = true,
        isActive = true,
        buttonColorHex = 0xFF2979FFL,
        buttonOpacity = 0.90f,
        joystickSizeDp = 148f,
        joystickSensitivity = 1.0f,
        deadZonePercent = 12,
        showRightStick = true
    )

    fun defaultCompactProfile() = ControllerProfileEntity(
        name = "Arcade D-Pad",
        layoutType = ProfileLayoutType.COMPACT_DPAD.name,
        isDefault = true,
        isActive = false,
        buttonColorHex = 0xFF9D4EDDL,
        buttonOpacity = 0.90f,
        joystickSizeDp = 136f,
        joystickSensitivity = 1.0f,
        deadZonePercent = 14,
        showRightStick = false
    )
}
