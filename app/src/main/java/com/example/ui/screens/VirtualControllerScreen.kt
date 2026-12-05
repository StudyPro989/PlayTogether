package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ControlElementEntity
import com.example.data.local.DefaultProfilePresets
import com.example.data.model.ControlType
import com.example.data.model.ControllerButtonBit
import com.example.data.model.ControllerInputState
import com.example.data.model.DpadDirection
import com.example.data.model.TransportConnectionState
import com.example.ui.PlayTogetherViewModel
import com.example.ui.components.AnalogJoystickControl
import com.example.ui.components.DpadControl
import com.example.ui.components.GamepadPillButton
import com.example.ui.components.GamepadRoundButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalPlayTogetherColors
import kotlin.math.roundToInt

@Composable
fun VirtualControllerScreen(
    viewModel: PlayTogetherViewModel,
    onBack: () -> Unit,
    onOpenCustomizer: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    val context = LocalContext.current
    val activity = context as? Activity
    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val activeProfileWithElements by viewModel.activeProfile.collectAsStateWithLifecycle()
    val allProfiles by viewModel.allProfiles.collectAsStateWithLifecycle()
    val activeTransport by viewModel.activeTransportState.collectAsStateWithLifecycle()
    val lastEncodedHex by viewModel.lastEncodedHex.collectAsStateWithLifecycle()

    var forceLandscape by remember(prefs.lockLandscapeInController) {
        mutableStateOf(prefs.lockLandscapeInController)
    }
    var showProfileMenu by remember { mutableStateOf(false) }

    // Synchronized input state for multitouch combination
    var inputState by remember { mutableStateOf(ControllerInputState()) }

    fun updateInput(transform: (ControllerInputState) -> ControllerInputState) {
        val next = transform(inputState).copy(timestampMs = System.currentTimeMillis())
        inputState = next
        viewModel.submitControllerInput(next)
    }

    fun releaseAllInputs() {
        inputState = ControllerInputState()
        viewModel.flushNeutralControllerState()
    }

    // Keep screen awake and restore neutral input + orientation when leaving controller
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            releaseAllInputs()
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(forceLandscape) {
        activity?.requestedOrientation = if (forceLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Flush neutral report if app pauses or loses focus so inputs never stick
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        releaseAllInputs()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        releaseAllInputs()
    }

    BackHandler {
        releaseAllInputs()
        onBack()
    }

    val profile = activeProfileWithElements?.profile ?: DefaultProfilePresets.defaultDualStickProfile()
    val elements = activeProfileWithElements?.elements ?: DefaultProfilePresets.dualStickConsoleElements()
    val buttonAccent = Color(profile.buttonColorHex)

    val connected = activeTransport as? TransportConnectionState.Connected

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(ext.cardSurface, ext.canvas),
                    radius = 1600f
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isLandscape = maxWidth >= maxHeight
            val density = LocalDensity.current
            val areaWidthPx = with(density) { maxWidth.toPx() }
            val areaHeightPx = with(density) { maxHeight.toPx() }

            // Compact top-center HUD bar (never overlaps edge shoulder buttons)
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp),
                shape = RoundedCornerShape(999.dp),
                color = ext.cardSurface.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, ext.neonBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            releaseAllInputs()
                            onBack()
                        },
                        modifier = Modifier.size(48.dp).testTag("controller_exit_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit controller")
                    }

                    StatusPill(
                        label = when {
                            connected != null && connected.isFullGamepad ->
                                "P${prefs.preferredPlayerSlot} • ${connected.peerName}"
                            connected != null ->
                                "P${prefs.preferredPlayerSlot} • ${connected.transport.displayName}"
                            else -> "P${prefs.preferredPlayerSlot} • Local Preview (Not Connected)"
                        },
                        color = when {
                            connected != null && connected.isFullGamepad -> ext.verifiedGreen
                            connected != null -> ext.warningAmber
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )

                    Box {
                        IconButton(
                            onClick = { showProfileMenu = true },
                            modifier = Modifier.size(48.dp).testTag("controller_profile_menu_button")
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = "Switch profile or customize")
                        }
                        DropdownMenu(
                            expanded = showProfileMenu,
                            onDismissRequest = { showProfileMenu = false }
                        ) {
                            allProfiles.forEach { item ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (item.profile.id == profile.id) "✓ ${item.profile.name}" else item.profile.name
                                        )
                                    },
                                    onClick = {
                                        showProfileMenu = false
                                        viewModel.setActiveProfile(item.profile.id)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Customize Layout...") },
                                onClick = {
                                    showProfileMenu = false
                                    releaseAllInputs()
                                    onOpenCustomizer()
                                }
                            )
                        }
                    }

                    IconButton(
                        onClick = { forceLandscape = !forceLandscape },
                        modifier = Modifier.size(48.dp).testTag("controller_rotate_button")
                    ) {
                        Icon(
                            Icons.Default.ScreenRotation,
                            contentDescription = "Toggle orientation lock",
                            tint = if (forceLandscape) ext.cyan else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Live Output Telemetry Strip (shows real-time button, stick, and packet output)
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 60.dp)
                    .testTag("controller_output_telemetry"),
                shape = RoundedCornerShape(999.dp),
                color = ext.controlWell.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, ext.neonBorder)
            ) {
                val activeBtns = inputState.activeButtonNames()
                val stickReadout = if (inputState.leftX != 0f || inputState.leftY != 0f || inputState.rightX != 0f || inputState.rightY != 0f) {
                    " • L(${"%.1f".format(inputState.leftX)},${"%.1f".format(inputState.leftY)}) R(${"%.1f".format(inputState.rightX)},${"%.1f".format(inputState.rightY)})"
                } else ""
                val btnReadout = if (activeBtns.isEmpty()) "Idle" else activeBtns.joinToString("+")
                val modePrefix = if (connected != null) "OUT" else "LOCAL"
                Text(
                    text = "$modePrefix: $btnReadout$stickReadout  [$lastEncodedHex]",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (activeBtns.isNotEmpty() || stickReadout.isNotEmpty()) ext.cyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    maxLines = 1
                )
            }

            if (isLandscape) {
                // Full-screen customizable landscape layout
                elements.filter { el ->
                    el.visible && (el.controlType != ControlType.RIGHT_STICK.name || profile.showRightStick)
                }.forEach { el ->
                    val type = runCatching { ControlType.valueOf(el.controlType) }.getOrNull() ?: return@forEach
                    val controlSizeDp = when (type) {
                        ControlType.LEFT_STICK, ControlType.RIGHT_STICK -> (profile.joystickSizeDp * el.scale).dp
                        ControlType.DPAD -> (134f * el.scale).dp
                        ControlType.BTN_A, ControlType.BTN_B, ControlType.BTN_X, ControlType.BTN_Y -> (62f * el.scale).dp
                        ControlType.L1, ControlType.R1, ControlType.L2, ControlType.R2 -> (74f * el.scale).dp
                        ControlType.START, ControlType.SELECT, ControlType.MENU -> (68f * el.scale).dp
                    }
                    val controlHeightDp = when (type) {
                        ControlType.L1, ControlType.R1, ControlType.L2, ControlType.R2,
                        ControlType.START, ControlType.SELECT, ControlType.MENU -> (48f * el.scale).coerceAtLeast(48f).dp
                        else -> controlSizeDp
                    }
                    val halfW = with(density) { (controlSizeDp / 2).toPx() }
                    val halfH = with(density) { (controlHeightDp / 2).toPx() }
                    val xPx = (el.offsetXFraction * areaWidthPx - halfW)
                        .coerceIn(0f, (areaWidthPx - halfW * 2).coerceAtLeast(0f))
                    val yPx = (el.offsetYFraction * areaHeightPx - halfH)
                        .coerceIn(0f, (areaHeightPx - halfH * 2).coerceAtLeast(0f))

                    RenderPositionedControl(
                        type = type,
                        element = el,
                        sizeDp = controlSizeDp,
                        heightDp = controlHeightDp,
                        buttonAccent = buttonAccent,
                        opacity = profile.buttonOpacity,
                        deadZone = profile.deadZonePercent,
                        hapticsEnabled = prefs.hapticsEnabled,
                        modifier = Modifier.offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) },
                        onLeftStickMove = { x, y -> updateInput { it.copy(leftX = x, leftY = y) } },
                        onRightStickMove = { x, y -> updateInput { it.copy(rightX = x, rightY = y) } },
                        onDpadChange = { dir -> updateInput { it.copy(dpad = dir) } },
                        onButtonChange = { bit, pressed ->
                            updateInput { cur ->
                                val mask = if (pressed) cur.buttonMask or bit else cur.buttonMask and bit.inv()
                                cur.copy(buttonMask = mask)
                            }
                        }
                    )
                }
            } else {
                // Ergonomic Portrait fallback layout
                PortraitControllerLayout(
                    profileColor = buttonAccent,
                    opacity = profile.buttonOpacity,
                    deadZone = profile.deadZonePercent,
                    showRightStick = profile.showRightStick,
                    hapticsEnabled = prefs.hapticsEnabled,
                    onLeftStickMove = { x, y -> updateInput { it.copy(leftX = x, leftY = y) } },
                    onRightStickMove = { x, y -> updateInput { it.copy(rightX = x, rightY = y) } },
                    onDpadChange = { dir -> updateInput { it.copy(dpad = dir) } },
                    onButtonChange = { bit, pressed ->
                        updateInput { cur ->
                            val mask = if (pressed) cur.buttonMask or bit else cur.buttonMask and bit.inv()
                            cur.copy(buttonMask = mask)
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 64.dp, bottom = 16.dp, start = 14.dp, end = 14.dp)
                )
            }
        }
    }
}

@Composable
private fun RenderPositionedControl(
    type: ControlType,
    element: ControlElementEntity,
    sizeDp: androidx.compose.ui.unit.Dp,
    heightDp: androidx.compose.ui.unit.Dp,
    buttonAccent: Color,
    opacity: Float,
    deadZone: Int,
    hapticsEnabled: Boolean,
    modifier: Modifier,
    onLeftStickMove: (Float, Float) -> Unit,
    onRightStickMove: (Float, Float) -> Unit,
    onDpadChange: (DpadDirection) -> Unit,
    onButtonChange: (Int, Boolean) -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    when (type) {
        ControlType.LEFT_STICK -> AnalogJoystickControl(
            label = "L",
            sizeDp = sizeDp,
            accentColor = ext.cyan,
            opacity = opacity,
            deadZonePercent = deadZone,
            onMove = onLeftStickMove,
            modifier = modifier.testTag("ctrl_left_stick")
        )
        ControlType.RIGHT_STICK -> AnalogJoystickControl(
            label = "R",
            sizeDp = sizeDp,
            accentColor = ext.neonPurple,
            opacity = opacity,
            deadZonePercent = deadZone,
            onMove = onRightStickMove,
            modifier = modifier.testTag("ctrl_right_stick")
        )
        ControlType.DPAD -> DpadControl(
            sizeDp = sizeDp,
            accentColor = ext.electricBlue,
            opacity = opacity,
            hapticsEnabled = hapticsEnabled,
            onDirectionChanged = onDpadChange,
            modifier = modifier.testTag("ctrl_dpad")
        )
        ControlType.BTN_A -> GamepadRoundButton(
            label = "A",
            sizeDp = sizeDp,
            accentColor = ext.verifiedGreen,
            opacity = opacity,
            hapticsEnabled = hapticsEnabled,
            onPressedChange = { onButtonChange(ControllerButtonBit.A, it) },
            modifier = modifier.testTag("ctrl_btn_a")
        )
        ControlType.BTN_B -> GamepadRoundButton(
            label = "B",
            sizeDp = sizeDp,
            accentColor = ext.errorCoral,
            opacity = opacity,
            hapticsEnabled = hapticsEnabled,
            onPressedChange = { onButtonChange(ControllerButtonBit.B, it) },
            modifier = modifier.testTag("ctrl_btn_b")
        )
        ControlType.BTN_X -> GamepadRoundButton(
            label = "X",
            sizeDp = sizeDp,
            accentColor = buttonAccent,
            opacity = opacity,
            hapticsEnabled = hapticsEnabled,
            onPressedChange = { onButtonChange(ControllerButtonBit.X, it) },
            modifier = modifier.testTag("ctrl_btn_x")
        )
        ControlType.BTN_Y -> GamepadRoundButton(
            label = "Y",
            sizeDp = sizeDp,
            accentColor = ext.warningAmber,
            opacity = opacity,
            hapticsEnabled = hapticsEnabled,
            onPressedChange = { onButtonChange(ControllerButtonBit.Y, it) },
            modifier = modifier.testTag("ctrl_btn_y")
        )
        else -> {
            val bit = ControllerButtonBit.fromControlType(type) ?: return
            GamepadPillButton(
                label = type.label,
                widthDp = sizeDp,
                heightDp = heightDp,
                accentColor = buttonAccent,
                opacity = opacity,
                hapticsEnabled = hapticsEnabled,
                onPressedChange = { onButtonChange(bit, it) },
                modifier = modifier.testTag("ctrl_btn_${type.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun PortraitControllerLayout(
    profileColor: Color,
    opacity: Float,
    deadZone: Int,
    showRightStick: Boolean,
    hapticsEnabled: Boolean,
    onLeftStickMove: (Float, Float) -> Unit,
    onRightStickMove: (Float, Float) -> Unit,
    onDpadChange: (DpadDirection) -> Unit,
    onButtonChange: (Int, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalPlayTogetherColors.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Shoulders
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GamepadPillButton("L2", 64.dp, 48.dp, profileColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.L2, it) })
                GamepadPillButton("L1", 64.dp, 48.dp, profileColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.L1, it) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GamepadPillButton("R1", 64.dp, 48.dp, profileColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.R1, it) })
                GamepadPillButton("R2", 64.dp, 48.dp, profileColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.R2, it) })
            }
        }

        // System pills
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GamepadPillButton("Select", 74.dp, 48.dp, profileColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.SELECT, it) })
            GamepadPillButton("Menu", 74.dp, 48.dp, profileColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.MENU, it) })
            GamepadPillButton("Start", 74.dp, 48.dp, profileColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.START, it) })
        }

        // Main sticks row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnalogJoystickControl("L", 136.dp, ext.cyan, opacity, deadZone, onLeftStickMove)
            if (showRightStick) {
                AnalogJoystickControl("R", 124.dp, ext.neonPurple, opacity, deadZone, onRightStickMove)
            }
        }

        // D-Pad + ABXY row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DpadControl(136.dp, ext.electricBlue, opacity, hapticsEnabled, onDpadChange)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GamepadRoundButton("Y", 58.dp, ext.warningAmber, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.Y, it) })
                Row(horizontalArrangement = Arrangement.spacedBy(34.dp)) {
                    GamepadRoundButton("X", 58.dp, profileColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.X, it) })
                    GamepadRoundButton("B", 58.dp, ext.errorCoral, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.B, it) })
                }
                GamepadRoundButton("A", 58.dp, ext.verifiedGreen, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.A, it) })
            }
        }
    }
}
