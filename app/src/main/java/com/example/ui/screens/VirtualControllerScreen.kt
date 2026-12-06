package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.data.model.ControllerMode
import com.example.data.model.ControllerModel
import com.example.data.model.DpadDirection
import com.example.data.model.StickTopology
import com.example.data.model.TransportConnectionState
import com.example.data.model.TransportType
import com.example.ui.PlayTogetherViewModel
import com.example.ui.components.AnalogJoystickControl
import com.example.ui.components.ControllerModeSwitchDialog
import com.example.ui.components.ControllerShellBackdrop
import com.example.ui.components.DpadControl
import com.example.ui.components.GamepadPillButton
import com.example.ui.components.GamepadRoundButton
import com.example.ui.components.TvNavigationControllerLayout
import com.example.ui.components.resolveFaceButtonVisual
import com.example.ui.components.stickAccentColorFor
import com.example.ui.theme.LocalPlayTogetherColors
import kotlin.math.roundToInt

@Composable
fun VirtualControllerScreen(
    viewModel: PlayTogetherViewModel,
    onBack: () -> Unit,
    onOpenCustomizer: () -> Unit,
    onOpenBluetooth: () -> Unit = {},
    onOpenWifiHubTab: (Int) -> Unit = {}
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
    var showModeSwitcher by remember { mutableStateOf(false) }
    var dismissedRemoteHint by remember { mutableStateOf(false) }
    val controllerMode = prefs.controllerMode
    val controllerModel = prefs.controllerModel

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
    val transportShortLabel = when (connected?.transport) {
        TransportType.BLUETOOTH_HID -> "BT HID"
        TransportType.WIFI_GAME_COMPANION -> "Wi-Fi Companion"
        TransportType.WIFI_BROWSER_BRIDGE -> "Browser Bridge"
        TransportType.WIFI_TV_REMOTE -> "TV Remote"
        else -> "Local"
    }
    val modeBadgeColor = when {
        connected != null && connected.isFullGamepad -> ext.verifiedGreen
        connected != null -> ext.warningAmber
        else -> ext.cyan
    }

    if (showModeSwitcher) {
        ControllerModeSwitchDialog(
            selectedMode = controllerMode,
            selectedModel = controllerModel,
            activeTransport = activeTransport,
            onDismiss = { showModeSwitcher = false },
            onSelectMode = { mode ->
                releaseAllInputs()
                viewModel.setControllerMode(mode)
            },
            onSelectModel = { model ->
                releaseAllInputs()
                viewModel.setControllerModel(model)
            },
            onSwitchToBluetooth = {
                releaseAllInputs()
                onOpenBluetooth()
            },
            onSwitchToWifiTab = { tabIndex ->
                releaseAllInputs()
                onOpenWifiHubTab(tabIndex)
            },
            onSwitchToLocalPreview = {
                releaseAllInputs()
                viewModel.disconnectAll()
            }
        )
    }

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
        if (controllerMode != ControllerMode.TV_REMOTE) {
            ControllerShellBackdrop(model = controllerModel)
        }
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

                    Surface(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { showModeSwitcher = true }
                            .testTag("controller_mode_switch_button"),
                        shape = RoundedCornerShape(999.dp),
                        color = modeBadgeColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, modeBadgeColor.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = "Switch controller mode",
                                tint = modeBadgeColor,
                                modifier = Modifier.size(16.dp)
                            )
                            val modeChipLabel = if (controllerMode == ControllerMode.TV_REMOTE) {
                                controllerMode.shortLabel
                            } else {
                                controllerModel.shortLabel
                            }
                            Text(
                                text = "P${prefs.preferredPlayerSlot} • $modeChipLabel • $transportShortLabel",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = modeBadgeColor,
                                maxLines = 1
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { showProfileMenu = true },
                            modifier = Modifier.size(48.dp).testTag("controller_profile_menu_button")
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = "Switch mode, profile or customize")
                        }
                        DropdownMenu(
                            expanded = showProfileMenu,
                            onDismissRequest = { showProfileMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Switch Connection / Mode...") },
                                onClick = {
                                    showProfileMenu = false
                                    showModeSwitcher = true
                                }
                            )
                            HorizontalDivider()
                            ControllerMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (mode == controllerMode) "✓ Mode: ${mode.shortLabel}" else "Mode: ${mode.shortLabel}"
                                        )
                                    },
                                    onClick = {
                                        showProfileMenu = false
                                        releaseAllInputs()
                                        viewModel.setControllerMode(mode)
                                    }
                                )
                            }
                            HorizontalDivider()
                            ControllerModel.entries.forEach { model ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (model == controllerModel && controllerMode != ControllerMode.TV_REMOTE) {
                                                "✓ Model: ${model.displayName}"
                                            } else {
                                                "Model: ${model.displayName}"
                                            }
                                        )
                                    },
                                    onClick = {
                                        showProfileMenu = false
                                        releaseAllInputs()
                                        viewModel.setControllerModel(model)
                                    }
                                )
                            }
                            HorizontalDivider()
                            allProfiles.forEach { item ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (item.profile.id == profile.id && controllerMode != ControllerMode.TV_REMOTE) {
                                                "✓ ${item.profile.name}"
                                            } else {
                                                item.profile.name
                                            }
                                        )
                                    },
                                    onClick = {
                                        showProfileMenu = false
                                        releaseAllInputs()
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

            val showTvRemoteGamepadNotice = connected?.transport == TransportType.WIFI_TV_REMOTE &&
                controllerMode != ControllerMode.TV_REMOTE &&
                !dismissedRemoteHint

            if (controllerMode == ControllerMode.TV_REMOTE) {
                TvNavigationControllerLayout(
                    buttonAccent = buttonAccent,
                    opacity = profile.buttonOpacity,
                    hapticsEnabled = prefs.hapticsEnabled,
                    onDpadChange = { dir -> updateInput { it.copy(dpad = dir) } },
                    onButtonChange = { bit, pressed ->
                        updateInput { cur ->
                            val mask = if (pressed) cur.buttonMask or bit else cur.buttonMask and bit.inv()
                            cur.copy(buttonMask = mask)
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 84.dp)
                )
            } else if (isLandscape) {
                // Full-screen customizable landscape layout filtered by controllerMode
                val visibleElements = if (controllerMode == ControllerMode.ARCADE_DPAD) {
                    elements.filter { el ->
                        el.visible &&
                            el.controlType != ControlType.LEFT_STICK.name &&
                            el.controlType != ControlType.RIGHT_STICK.name &&
                            el.controlType != ControlType.L2.name &&
                            el.controlType != ControlType.R2.name
                    }
                } else {
                    elements.filter { el ->
                        el.visible && (el.controlType != ControlType.RIGHT_STICK.name || profile.showRightStick)
                    }
                }
                visibleElements.forEach { el ->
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
                        controllerModel = controllerModel,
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
                    controllerMode = controllerMode,
                    controllerModel = controllerModel,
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
                        .padding(
                            top = if (showTvRemoteGamepadNotice) 136.dp else 84.dp,
                            bottom = 16.dp,
                            start = 14.dp,
                            end = 14.dp
                        )
                )
            }

            if (showTvRemoteGamepadNotice) {
                Surface(
                    modifier = Modifier
                        .align(if (isLandscape) Alignment.BottomCenter else Alignment.TopCenter)
                        .padding(
                            top = if (isLandscape) 0.dp else 88.dp,
                            bottom = if (isLandscape) 6.dp else 0.dp,
                            start = 12.dp,
                            end = 12.dp
                        )
                        .testTag("controller_tv_remote_gamepad_notice"),
                    shape = RoundedCornerShape(999.dp),
                    color = ext.cardSurface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, ext.warningAmber.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isLandscape) "Wi-Fi TV Remote: D-Pad & keys only" else "TV Remote: keys only",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.warningAmber,
                            maxLines = 1,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    releaseAllInputs()
                                    onOpenBluetooth()
                                }
                                .testTag("controller_switch_to_bt_banner_button"),
                            shape = RoundedCornerShape(999.dp),
                            color = ext.electricBlue.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, ext.electricBlue)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bluetooth,
                                    contentDescription = "Switch to Bluetooth HID",
                                    tint = ext.cyan,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Use Bluetooth",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ext.cyan
                                )
                            }
                        }
                        IconButton(
                            onClick = { dismissedRemoteHint = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("controller_dismiss_bt_banner_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss hint",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RenderPositionedControl(
    type: ControlType,
    element: ControlElementEntity,
    controllerModel: ControllerModel,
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
    val modelAccent = Color(controllerModel.accentHex)
    when (type) {
        ControlType.LEFT_STICK -> AnalogJoystickControl(
            label = "L",
            sizeDp = sizeDp,
            accentColor = stickAccentColorFor(isLeft = true, model = controllerModel, ext = ext),
            opacity = opacity,
            deadZonePercent = deadZone,
            onMove = onLeftStickMove,
            modifier = modifier.testTag("ctrl_left_stick")
        )
        ControlType.RIGHT_STICK -> AnalogJoystickControl(
            label = "R",
            sizeDp = sizeDp,
            accentColor = stickAccentColorFor(isLeft = false, model = controllerModel, ext = ext),
            opacity = opacity,
            deadZonePercent = deadZone,
            onMove = onRightStickMove,
            modifier = modifier.testTag("ctrl_right_stick")
        )
        ControlType.DPAD -> DpadControl(
            sizeDp = sizeDp,
            accentColor = modelAccent,
            opacity = opacity,
            hapticsEnabled = hapticsEnabled,
            onDirectionChanged = onDpadChange,
            modifier = modifier.testTag("ctrl_dpad")
        )
        ControlType.BTN_A, ControlType.BTN_B, ControlType.BTN_X, ControlType.BTN_Y -> {
            val visual = resolveFaceButtonVisual(type, controllerModel, buttonAccent, ext)
            val bit = ControllerButtonBit.fromControlType(type) ?: return
            GamepadRoundButton(
                label = visual.label,
                sizeDp = sizeDp,
                accentColor = visual.accentColor,
                opacity = opacity,
                hapticsEnabled = hapticsEnabled,
                onPressedChange = { onButtonChange(bit, it) },
                modifier = modifier.testTag("ctrl_${type.name.lowercase()}"),
                glyph = visual.glyph,
                containerColor = visual.containerColor
            )
        }
        else -> {
            val bit = ControllerButtonBit.fromControlType(type) ?: return
            GamepadPillButton(
                label = controllerModel.buttonLabelFor(type),
                widthDp = sizeDp,
                heightDp = heightDp,
                accentColor = modelAccent,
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
    controllerMode: ControllerMode,
    controllerModel: ControllerModel,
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
    val modelAccent = Color(controllerModel.accentHex)
    val showSticks = controllerMode == ControllerMode.DUAL_STICK &&
        controllerModel.topology != StickTopology.CLASSIC_DPAD
    val isSymmetrical = controllerModel.topology == StickTopology.SYMMETRICAL

    val aVisual = resolveFaceButtonVisual(ControlType.BTN_A, controllerModel, profileColor, ext)
    val bVisual = resolveFaceButtonVisual(ControlType.BTN_B, controllerModel, profileColor, ext)
    val xVisual = resolveFaceButtonVisual(ControlType.BTN_X, controllerModel, profileColor, ext)
    val yVisual = resolveFaceButtonVisual(ControlType.BTN_Y, controllerModel, profileColor, ext)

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
                if (showSticks) {
                    GamepadPillButton(controllerModel.l2Label, 64.dp, 48.dp, modelAccent, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.L2, it) })
                }
                GamepadPillButton(controllerModel.l1Label, 64.dp, 48.dp, modelAccent, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.L1, it) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GamepadPillButton(controllerModel.r1Label, 64.dp, 48.dp, modelAccent, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.R1, it) })
                if (showSticks) {
                    GamepadPillButton(controllerModel.r2Label, 64.dp, 48.dp, modelAccent, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.R2, it) })
                }
            }
        }

        // System pills
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GamepadPillButton(controllerModel.selectLabel, 76.dp, 48.dp, modelAccent, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.SELECT, it) })
            GamepadPillButton(controllerModel.menuLabel, 76.dp, 48.dp, modelAccent, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.MENU, it) })
            GamepadPillButton(controllerModel.startLabel, 76.dp, 48.dp, modelAccent, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.START, it) })
        }

        if (isSymmetrical && showSticks) {
            // PlayStation ergonomics: D-Pad + Face Symbols above symmetrical sticks
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DpadControl(136.dp, modelAccent, opacity, hapticsEnabled, onDpadChange)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GamepadRoundButton(yVisual.label, 58.dp, yVisual.accentColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.Y, it) }, glyph = yVisual.glyph, containerColor = yVisual.containerColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(34.dp)) {
                        GamepadRoundButton(xVisual.label, 58.dp, xVisual.accentColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.X, it) }, glyph = xVisual.glyph, containerColor = xVisual.containerColor)
                        GamepadRoundButton(bVisual.label, 58.dp, bVisual.accentColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.B, it) }, glyph = bVisual.glyph, containerColor = bVisual.containerColor)
                    }
                    GamepadRoundButton(aVisual.label, 58.dp, aVisual.accentColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.A, it) }, glyph = aVisual.glyph, containerColor = aVisual.containerColor)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnalogJoystickControl("L", 132.dp, stickAccentColorFor(true, controllerModel, ext), opacity, deadZone, onLeftStickMove)
                if (showRightStick) {
                    AnalogJoystickControl("R", 132.dp, stickAccentColorFor(false, controllerModel, ext), opacity, deadZone, onRightStickMove)
                }
            }
        } else {
            // Asymmetrical (Xbox / Switch / Neon) or stickless (Retro SNES / Arcade)
            if (showSticks) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnalogJoystickControl("L", 136.dp, stickAccentColorFor(true, controllerModel, ext), opacity, deadZone, onLeftStickMove)
                    if (showRightStick) {
                        AnalogJoystickControl("R", 124.dp, stickAccentColorFor(false, controllerModel, ext), opacity, deadZone, onRightStickMove)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DpadControl(136.dp, modelAccent, opacity, hapticsEnabled, onDpadChange)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GamepadRoundButton(yVisual.label, 58.dp, yVisual.accentColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.Y, it) }, glyph = yVisual.glyph, containerColor = yVisual.containerColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(34.dp)) {
                        GamepadRoundButton(xVisual.label, 58.dp, xVisual.accentColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.X, it) }, glyph = xVisual.glyph, containerColor = xVisual.containerColor)
                        GamepadRoundButton(bVisual.label, 58.dp, bVisual.accentColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.B, it) }, glyph = bVisual.glyph, containerColor = bVisual.containerColor)
                    }
                    GamepadRoundButton(aVisual.label, 58.dp, aVisual.accentColor, opacity, hapticsEnabled, { onButtonChange(ControllerButtonBit.A, it) }, glyph = aVisual.glyph, containerColor = aVisual.containerColor)
                }
            }
        }
    }
}
