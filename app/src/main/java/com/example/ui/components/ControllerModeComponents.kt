package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.ControllerButtonBit
import com.example.data.model.ControllerMode
import com.example.data.model.ControllerModel
import com.example.data.model.DpadDirection
import com.example.data.model.TransportConnectionState
import com.example.data.model.TransportType
import com.example.ui.theme.LocalPlayTogetherColors

@Composable
fun ControllerModeSwitchDialog(
    selectedMode: ControllerMode,
    selectedModel: ControllerModel,
    activeTransport: TransportConnectionState,
    onDismiss: () -> Unit,
    onSelectMode: (ControllerMode) -> Unit,
    onSelectModel: (ControllerModel) -> Unit,
    onSwitchToBluetooth: () -> Unit,
    onSwitchToWifiTab: (Int) -> Unit,
    onSwitchToLocalPreview: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    val connected = activeTransport as? TransportConnectionState.Connected

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp)
                .heightIn(max = 520.dp),
            shape = MaterialTheme.shapes.large,
            color = ext.cardSurface,
            border = BorderStroke(1.dp, ext.neonBorder)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = ext.cyan)
                        Text("Switch Controller Mode", style = MaterialTheme.typography.titleLarge)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp).testTag("mode_dialog_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Text(
                    "Input Layout Mode",
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.cyan
                )

                ControllerMode.entries.forEach { mode ->
                    val isSelected = mode == selectedMode
                    val icon = when (mode) {
                        ControllerMode.DUAL_STICK -> Icons.Default.Gamepad
                        ControllerMode.ARCADE_DPAD -> Icons.Default.SportsEsports
                        ControllerMode.TV_REMOTE -> Icons.Default.SettingsRemote
                    }
                    ModeChoiceRow(
                        title = mode.displayName,
                        subtitle = mode.subtitle,
                        icon = icon,
                        selected = isSelected,
                        accentColor = ext.electricBlue,
                        tag = "mode_option_${mode.name.lowercase()}",
                        onClick = {
                            onSelectMode(mode)
                            onDismiss()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Controller Model",
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.verifiedGreen
                )

                ControllerModel.entries.forEach { model ->
                    val isSelected = model == selectedModel
                    ModeChoiceRow(
                        title = model.displayName,
                        subtitle = model.subtitle,
                        icon = Icons.Default.Gamepad,
                        selected = isSelected,
                        accentColor = Color(model.accentHex),
                        tag = "model_option_${model.name.lowercase()}",
                        onClick = {
                            onSelectModel(model)
                            onDismiss()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Connection / Output Mode",
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.neonPurple
                )

                ModeChoiceRow(
                    title = "Bluetooth HID Gamepad",
                    subtitle = if (connected?.transport == TransportType.BLUETOOTH_HID) {
                        "Active: ${connected.peerName}"
                    } else {
                        "Primary full gamepad mode for Android TV"
                    },
                    icon = Icons.Default.Bluetooth,
                    selected = connected?.transport == TransportType.BLUETOOTH_HID,
                    accentColor = ext.verifiedGreen,
                    tag = "transport_option_bluetooth",
                    onClick = {
                        onDismiss()
                        onSwitchToBluetooth()
                    }
                )

                ModeChoiceRow(
                    title = "Wi-Fi Game Companion",
                    subtitle = if (connected?.transport == TransportType.WIFI_GAME_COMPANION) {
                        "Active: ${connected.peerName}"
                    } else {
                        "WebSocket / UDP network controller for compatible games"
                    },
                    icon = Icons.Default.SportsEsports,
                    selected = connected?.transport == TransportType.WIFI_GAME_COMPANION,
                    accentColor = ext.neonPurple,
                    tag = "transport_option_companion",
                    onClick = {
                        onDismiss()
                        onSwitchToWifiTab(0)
                    }
                )

                ModeChoiceRow(
                    title = "TV Browser Bridge",
                    subtitle = if (connected?.transport == TransportType.WIFI_BROWSER_BRIDGE) {
                        "Active: ${connected.peerName}"
                    } else {
                        "Host a local webpage controller for your TV browser"
                    },
                    icon = Icons.Default.Language,
                    selected = connected?.transport == TransportType.WIFI_BROWSER_BRIDGE,
                    accentColor = ext.cyan,
                    tag = "transport_option_bridge",
                    onClick = {
                        onDismiss()
                        onSwitchToWifiTab(1)
                    }
                )

                ModeChoiceRow(
                    title = "Android TV Basic Remote",
                    subtitle = if (connected?.transport == TransportType.WIFI_TV_REMOTE) {
                        "Active: ${connected.peerName}"
                    } else {
                        "Wi-Fi D-Pad, OK, Back, Home & Menu navigation"
                    },
                    icon = Icons.Default.Tv,
                    selected = connected?.transport == TransportType.WIFI_TV_REMOTE,
                    accentColor = ext.warningAmber,
                    tag = "transport_option_tv_remote",
                    onClick = {
                        onDismiss()
                        onSwitchToWifiTab(2)
                    }
                )

                if (connected != null) {
                    OutlinedButton(
                        onClick = {
                            onSwitchToLocalPreview()
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("transport_option_local_preview")
                    ) {
                        Text("Disconnect & Use Local Preview")
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeChoiceRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) accentColor.copy(alpha = 0.14f) else ext.controlWell,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentColor else ext.neonBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Active mode",
                    tint = accentColor
                )
            }
        }
    }
}

@Composable
fun TvNavigationControllerLayout(
    buttonAccent: Color,
    opacity: Float,
    hapticsEnabled: Boolean,
    onDpadChange: (DpadDirection) -> Unit,
    onButtonChange: (Int, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalPlayTogetherColors.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isLandscape = maxWidth >= maxHeight
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DpadControl(
                    sizeDp = 172.dp,
                    accentColor = ext.electricBlue,
                    opacity = opacity,
                    hapticsEnabled = hapticsEnabled,
                    onDirectionChanged = onDpadChange,
                    modifier = Modifier.testTag("tv_ctrl_dpad")
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    GamepadRoundButton(
                        label = "OK",
                        sizeDp = 82.dp,
                        accentColor = ext.verifiedGreen,
                        opacity = opacity,
                        hapticsEnabled = hapticsEnabled,
                        onPressedChange = { onButtonChange(ControllerButtonBit.A, it) },
                        modifier = Modifier.testTag("tv_ctrl_ok")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GamepadPillButton(
                            label = "Back",
                            widthDp = 96.dp,
                            heightDp = 50.dp,
                            accentColor = ext.errorCoral,
                            opacity = opacity,
                            hapticsEnabled = hapticsEnabled,
                            onPressedChange = { onButtonChange(ControllerButtonBit.B, it) },
                            modifier = Modifier.testTag("tv_ctrl_back")
                        )
                        GamepadPillButton(
                            label = "Home",
                            widthDp = 96.dp,
                            heightDp = 50.dp,
                            accentColor = buttonAccent,
                            opacity = opacity,
                            hapticsEnabled = hapticsEnabled,
                            onPressedChange = { onButtonChange(ControllerButtonBit.SELECT, it) },
                            modifier = Modifier.testTag("tv_ctrl_home")
                        )
                        GamepadPillButton(
                            label = "Menu",
                            widthDp = 96.dp,
                            heightDp = 50.dp,
                            accentColor = ext.neonPurple,
                            opacity = opacity,
                            hapticsEnabled = hapticsEnabled,
                            onPressedChange = { onButtonChange(ControllerButtonBit.MENU, it) },
                            modifier = Modifier.testTag("tv_ctrl_menu")
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                DpadControl(
                    sizeDp = 184.dp,
                    accentColor = ext.electricBlue,
                    opacity = opacity,
                    hapticsEnabled = hapticsEnabled,
                    onDirectionChanged = onDpadChange,
                    modifier = Modifier.testTag("tv_ctrl_dpad")
                )

                GamepadRoundButton(
                    label = "OK",
                    sizeDp = 86.dp,
                    accentColor = ext.verifiedGreen,
                    opacity = opacity,
                    hapticsEnabled = hapticsEnabled,
                    onPressedChange = { onButtonChange(ControllerButtonBit.A, it) },
                    modifier = Modifier.testTag("tv_ctrl_ok")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    GamepadPillButton(
                        label = "Back",
                        widthDp = 96.dp,
                        heightDp = 50.dp,
                        accentColor = ext.errorCoral,
                        opacity = opacity,
                        hapticsEnabled = hapticsEnabled,
                        onPressedChange = { onButtonChange(ControllerButtonBit.B, it) },
                        modifier = Modifier.testTag("tv_ctrl_back")
                    )
                    GamepadPillButton(
                        label = "Home",
                        widthDp = 96.dp,
                        heightDp = 50.dp,
                        accentColor = buttonAccent,
                        opacity = opacity,
                        hapticsEnabled = hapticsEnabled,
                        onPressedChange = { onButtonChange(ControllerButtonBit.SELECT, it) },
                        modifier = Modifier.testTag("tv_ctrl_home")
                    )
                    GamepadPillButton(
                        label = "Menu",
                        widthDp = 96.dp,
                        heightDp = 50.dp,
                        accentColor = ext.neonPurple,
                        opacity = opacity,
                        hapticsEnabled = hapticsEnabled,
                        onPressedChange = { onButtonChange(ControllerButtonBit.MENU, it) },
                        modifier = Modifier.testTag("tv_ctrl_menu")
                    )
                }
            }
        }
    }
}
