package com.example.data.model

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class ControlType(val label: String) {
    LEFT_STICK("L-Stick"),
    RIGHT_STICK("R-Stick"),
    DPAD("D-Pad"),
    BTN_A("A"),
    BTN_B("B"),
    BTN_X("X"),
    BTN_Y("Y"),
    L1("L1"),
    R1("R1"),
    L2("L2"),
    R2("R2"),
    SELECT("Select"),
    START("Start"),
    MENU("Menu")
}

enum class ProfileLayoutType(val displayName: String) {
    DUAL_STICK_CONSOLE("Dual-Stick Console"),
    COMPACT_DPAD("Compact D-Pad"),
    CUSTOM("Custom Layout")
}

enum class ControllerMode(
    val shortLabel: String,
    val displayName: String,
    val subtitle: String
) {
    DUAL_STICK(
        shortLabel = "Dual-Stick",
        displayName = "Dual-Stick Gamepad",
        subtitle = "Full console layout with L/R analog sticks, D-Pad & triggers"
    ),
    ARCADE_DPAD(
        shortLabel = "Arcade D-Pad",
        displayName = "Arcade D-Pad",
        subtitle = "Compact D-Pad, ABXY & shoulder buttons without sticks"
    ),
    TV_REMOTE(
        shortLabel = "TV Remote",
        displayName = "TV Navigation Remote",
        subtitle = "Focused D-Pad, OK, Back, Home & Menu navigation"
    )
}

enum class StickTopology {
    SYMMETRICAL,
    ASYMMETRICAL,
    CLASSIC_DPAD
}

enum class FaceButtonStyle {
    ABXY,
    PLAYSTATION,
    RETRO_SNES
}

enum class ControllerModel(
    val shortLabel: String,
    val displayName: String,
    val subtitle: String,
    val topology: StickTopology,
    val faceStyle: FaceButtonStyle,
    val defaultMode: ControllerMode,
    val accentHex: Long,
    val secondaryAccentHex: Long,
    val shellPrimaryHex: Long,
    val shellSecondaryHex: Long,
    val l1Label: String,
    val l2Label: String,
    val r1Label: String,
    val r2Label: String,
    val selectLabel: String,
    val menuLabel: String,
    val startLabel: String
) {
    PLAYTOGETHER_NEON(
        shortLabel = "Neon",
        displayName = "PlayTogether Neon",
        subtitle = "Asymmetric dual sticks with Electric Blue & Cyan ABXY",
        topology = StickTopology.ASYMMETRICAL,
        faceStyle = FaceButtonStyle.ABXY,
        defaultMode = ControllerMode.DUAL_STICK,
        accentHex = 0xFF2979FFL,
        secondaryAccentHex = 0xFF00E5FFL,
        shellPrimaryHex = 0xFF162038L,
        shellSecondaryHex = 0xFF0B0E17L,
        l1Label = "L1",
        l2Label = "L2",
        r1Label = "R1",
        r2Label = "R2",
        selectLabel = "Select",
        menuLabel = "Menu",
        startLabel = "Start"
    ),
    PS5_DUALSENSE(
        shortLabel = "PS5",
        displayName = "PS5 DualSense",
        subtitle = "Symmetrical lower sticks, geometric △○✕□ buttons & lightbar",
        topology = StickTopology.SYMMETRICAL,
        faceStyle = FaceButtonStyle.PLAYSTATION,
        defaultMode = ControllerMode.DUAL_STICK,
        accentHex = 0xFF38BDF8L,
        secondaryAccentHex = 0xFF60A5FAL,
        shellPrimaryHex = 0xFFCBD5E1L,
        shellSecondaryHex = 0xFF0F172AL,
        l1Label = "L1",
        l2Label = "L2",
        r1Label = "R1",
        r2Label = "R2",
        selectLabel = "Create",
        menuLabel = "PS",
        startLabel = "Options"
    ),
    PS4_DUALSHOCK(
        shortLabel = "PS4",
        displayName = "PS4 DualShock",
        subtitle = "Symmetrical PlayStation sticks, obsidian shell & △○✕□ glyphs",
        topology = StickTopology.SYMMETRICAL,
        faceStyle = FaceButtonStyle.PLAYSTATION,
        defaultMode = ControllerMode.DUAL_STICK,
        accentHex = 0xFF3B82F6L,
        secondaryAccentHex = 0xFF93C5FDL,
        shellPrimaryHex = 0xFF1E293BL,
        shellSecondaryHex = 0xFF090D16L,
        l1Label = "L1",
        l2Label = "L2",
        r1Label = "R1",
        r2Label = "R2",
        selectLabel = "Share",
        menuLabel = "PS",
        startLabel = "Options"
    ),
    XBOX_SERIES(
        shortLabel = "Xbox",
        displayName = "Xbox Series X|S",
        subtitle = "Offset thumbsticks, Velocity Green guide & LB/LT RB/RT",
        topology = StickTopology.ASYMMETRICAL,
        faceStyle = FaceButtonStyle.ABXY,
        defaultMode = ControllerMode.DUAL_STICK,
        accentHex = 0xFF22C55EL,
        secondaryAccentHex = 0xFF107C10L,
        shellPrimaryHex = 0xFF1F2421L,
        shellSecondaryHex = 0xFF0B0D0CL,
        l1Label = "LB",
        l2Label = "LT",
        r1Label = "RB",
        r2Label = "RT",
        selectLabel = "View",
        menuLabel = "Xbox",
        startLabel = "Menu"
    ),
    SWITCH_PRO(
        shortLabel = "Switch",
        displayName = "Switch Pro",
        subtitle = "Asymmetric Neon Blue & Red sticks with L/ZL R/ZR triggers",
        topology = StickTopology.ASYMMETRICAL,
        faceStyle = FaceButtonStyle.ABXY,
        defaultMode = ControllerMode.DUAL_STICK,
        accentHex = 0xFF00C3E3L,
        secondaryAccentHex = 0xFFFF4554L,
        shellPrimaryHex = 0xFF232730L,
        shellSecondaryHex = 0xFF12151BL,
        l1Label = "L",
        l2Label = "ZL",
        r1Label = "R",
        r2Label = "ZR",
        selectLabel = "Minus",
        menuLabel = "Home",
        startLabel = "Plus"
    ),
    RETRO_SNES(
        shortLabel = "Retro",
        displayName = "Retro SNES",
        subtitle = "Stickless 16-bit D-Pad & plum/lilac buttons with L/R shoulders",
        topology = StickTopology.CLASSIC_DPAD,
        faceStyle = FaceButtonStyle.RETRO_SNES,
        defaultMode = ControllerMode.ARCADE_DPAD,
        accentHex = 0xFF8B5CF6L,
        secondaryAccentHex = 0xFFC4B5FDL,
        shellPrimaryHex = 0xFF4B5563L,
        shellSecondaryHex = 0xFF1F2937L,
        l1Label = "L",
        l2Label = "L2",
        r1Label = "R",
        r2Label = "R2",
        selectLabel = "Select",
        menuLabel = "Mode",
        startLabel = "Start"
    );

    fun buttonLabelFor(type: ControlType): String = when (type) {
        ControlType.L1 -> l1Label
        ControlType.L2 -> l2Label
        ControlType.R1 -> r1Label
        ControlType.R2 -> r2Label
        ControlType.SELECT -> selectLabel
        ControlType.MENU -> menuLabel
        ControlType.START -> startLabel
        else -> type.label
    }
}

enum class DpadDirection(val hidValue: Byte, val label: String) {
    NEUTRAL(0x00, "Center"),
    NORTH(0x01, "Up"),
    NORTH_EAST(0x02, "Up-Right"),
    EAST(0x03, "Right"),
    SOUTH_EAST(0x04, "Down-Right"),
    SOUTH(0x05, "Down"),
    SOUTH_WEST(0x06, "Down-Left"),
    WEST(0x07, "Left"),
    NORTH_WEST(0x08, "Up-Left")
}

object ControllerButtonBit {
    // Standard Android/Linux HID gamepad button mapping (Usage Page 0x09, Buttons 1..16)
    const val A = 1 shl 0       // Button 1 -> BTN_A / KEYCODE_BUTTON_A
    const val B = 1 shl 1       // Button 2 -> BTN_B / KEYCODE_BUTTON_B
    const val X = 1 shl 3       // Button 4 -> BTN_X / KEYCODE_BUTTON_X
    const val Y = 1 shl 4       // Button 5 -> BTN_Y / KEYCODE_BUTTON_Y
    const val L1 = 1 shl 6      // Button 7 -> BTN_TL / KEYCODE_BUTTON_L1
    const val R1 = 1 shl 7      // Button 8 -> BTN_TR / KEYCODE_BUTTON_R1
    const val L2 = 1 shl 8      // Button 9 -> BTN_TL2 / KEYCODE_BUTTON_L2
    const val R2 = 1 shl 9      // Button 10 -> BTN_TR2 / KEYCODE_BUTTON_R2
    const val SELECT = 1 shl 10 // Button 11 -> BTN_SELECT / KEYCODE_BUTTON_SELECT
    const val START = 1 shl 11  // Button 12 -> BTN_START / KEYCODE_BUTTON_START
    const val MENU = 1 shl 12   // Button 13 -> BTN_MODE / KEYCODE_BUTTON_MODE
    const val L3 = 1 shl 13     // Button 14 -> BTN_THUMBL
    const val R3 = 1 shl 14     // Button 15 -> BTN_THUMBR

    fun fromControlType(type: ControlType): Int? = when (type) {
        ControlType.BTN_A -> A
        ControlType.BTN_B -> B
        ControlType.BTN_X -> X
        ControlType.BTN_Y -> Y
        ControlType.L1 -> L1
        ControlType.R1 -> R1
        ControlType.L2 -> L2
        ControlType.R2 -> R2
        ControlType.SELECT -> SELECT
        ControlType.START -> START
        ControlType.MENU -> MENU
        else -> null
    }
}

data class ControllerInputState(
    val dpad: DpadDirection = DpadDirection.NEUTRAL,
    val buttonMask: Int = 0,
    val leftX: Float = 0f,
    val leftY: Float = 0f,
    val rightX: Float = 0f,
    val rightY: Float = 0f,
    val timestampMs: Long = System.currentTimeMillis()
) {
    fun isButtonPressed(bit: Int): Boolean = (buttonMask and bit) != 0

    fun activeButtonNames(): List<String> = buildList {
        if (isButtonPressed(ControllerButtonBit.A)) add("A")
        if (isButtonPressed(ControllerButtonBit.B)) add("B")
        if (isButtonPressed(ControllerButtonBit.X)) add("X")
        if (isButtonPressed(ControllerButtonBit.Y)) add("Y")
        if (isButtonPressed(ControllerButtonBit.L1)) add("L1")
        if (isButtonPressed(ControllerButtonBit.R1)) add("R1")
        if (isButtonPressed(ControllerButtonBit.L2)) add("L2")
        if (isButtonPressed(ControllerButtonBit.R2)) add("R2")
        if (isButtonPressed(ControllerButtonBit.SELECT)) add("Select")
        if (isButtonPressed(ControllerButtonBit.START)) add("Start")
        if (isButtonPressed(ControllerButtonBit.MENU)) add("Menu")
        if (dpad != DpadDirection.NEUTRAL) add("D-Pad:${dpad.label}")
    }
}

object StickAxisMath {
    /**
     * Applies a radial dead zone (0..45%) and sensitivity multiplier (0.5f..2.0f),
     * returning smoothly rescaled coordinates clamped to the unit circle.
     */
    fun applyDeadZoneAndSensitivity(
        rawX: Float,
        rawY: Float,
        deadZonePercent: Int,
        sensitivity: Float
    ): Pair<Float, Float> {
        val deadZone = (deadZonePercent.coerceIn(0, 45)) / 100f
        val sens = sensitivity.coerceIn(0.4f, 2.0f)
        val magnitude = hypot(rawX.toDouble(), rawY.toDouble()).toFloat()
        if (magnitude <= deadZone || magnitude == 0f) {
            return 0f to 0f
        }
        val clampedMag = min(1f, magnitude)
        val rescaled = ((clampedMag - deadZone) / max(0.001f, 1f - deadZone)) * sens
        val finalMag = min(1f, rescaled)
        val scale = finalMag / magnitude
        return (rawX * scale).coerceIn(-1f, 1f) to (rawY * scale).coerceIn(-1f, 1f)
    }

    fun toSignedHidByte(axis: Float): Byte {
        val scaled = (axis.coerceIn(-1f, 1f) * 127f).toInt().coerceIn(-127, 127)
        return scaled.toByte()
    }
}

enum class ConnectionAvailability(val label: String) {
    CHECKING("Checking compatibility"),
    AVAILABLE("Available"),
    UNSUPPORTED("Unsupported"),
    CONNECTED("Connected"),
    NOT_CONNECTED("Not connected")
}

enum class CompatibilityStatus(val label: String) {
    SUPPORTED("Supported"),
    NOT_SUPPORTED("Not supported"),
    PARTIALLY_SUPPORTED("Partially supported"),
    NEEDS_MANUAL_TESTING("Needs manual testing"),
    UNKNOWN("Unknown")
}

enum class CompatibilityCategory(val title: String) {
    PHONE("Phone Capabilities"),
    TV("Android TV / Google TV"),
    GAME("Game Compatibility")
}

data class CompatibilityCheckItem(
    val id: String,
    val category: CompatibilityCategory,
    val title: String,
    val status: CompatibilityStatus,
    val summary: String,
    val recoveryAction: String? = null
)

enum class TransportType(val displayName: String, val isFullGamepad: Boolean) {
    NONE("No Active Connection", false),
    BLUETOOTH_HID("Bluetooth HID Gamepad", true),
    WIFI_GAME_COMPANION("Wi-Fi Game Companion", true),
    WIFI_BROWSER_BRIDGE("TV Browser Bridge", false),
    WIFI_TV_REMOTE("Android TV Basic Remote", false)
}

enum class WifiCompanionProtocol(val label: String) {
    WEBSOCKET_JSON("WebSocket (JSON)"),
    UDP_JSON("UDP (JSON)")
}

sealed interface TransportConnectionState {
    data object Idle : TransportConnectionState
    data class Checking(val message: String) : TransportConnectionState
    data class Ready(val detail: String) : TransportConnectionState
    data class WaitingForPeer(val detail: String, val endpointInfo: String = "") : TransportConnectionState
    data class PairingRequired(val targetName: String, val targetHost: String, val prompt: String) : TransportConnectionState
    data class Connected(
        val transport: TransportType,
        val peerName: String,
        val detail: String,
        val activeClientCount: Int = 1,
        val isFullGamepad: Boolean = transport.isFullGamepad
    ) : TransportConnectionState
    data class Unsupported(val reason: String, val recoveryHint: String) : TransportConnectionState
    data class Error(val message: String, val recoveryHint: String) : TransportConnectionState
}

data class DiscoveredNetworkEndpoint(
    val serviceName: String,
    val serviceType: String,
    val host: String,
    val port: Int
)

data class DiagnosticLogEntry(
    val id: Long = System.nanoTime(),
    val timestamp: String,
    val source: String,
    val message: String,
    val isError: Boolean = false
)
