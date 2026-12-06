package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CompatibilityStatus
import com.example.data.model.ConnectionAvailability
import com.example.data.model.ControllerMode
import com.example.data.model.ControllerModel
import com.example.data.model.TransportConnectionState
import com.example.ui.PlayTogetherViewModel
import com.example.ui.components.AvailabilityBadge
import com.example.ui.components.NeonGamingCard
import com.example.ui.components.PlayTogetherLogoMark
import com.example.ui.components.PlayerSlotSelector
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalPlayTogetherColors

@Composable
fun DashboardScreen(
    viewModel: PlayTogetherViewModel,
    onOpenBluetooth: () -> Unit,
    onOpenWifiHub: () -> Unit,
    onOpenController: () -> Unit,
    onOpenCustomizer: () -> Unit,
    onOpenCompatibility: () -> Unit,
    onOpenDiagnosticsHelp: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val btAvail by viewModel.bluetoothAvailability.collectAsStateWithLifecycle()
    val wifiAvail by viewModel.wifiAvailability.collectAsStateWithLifecycle()
    val activeTransport by viewModel.activeTransportState.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val compatItems by viewModel.compatibilityReport.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshCompatibility()
    }

    val connectedState = activeTransport as? TransportConnectionState.Connected
    val connectedCount = connectedState?.activeClientCount ?: 0

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ext.canvas,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(ext.electricBlue.copy(alpha = 0.08f), ext.canvas),
                        radius = 1200f
                    )
                )
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            PlayTogetherLogoMark()
                            Column {
                                Text(
                                    text = "PlayTogether",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "One TV. Multiple Controllers. More Fun.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.cyan
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("dashboard_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }

                // Active Connection / Quick Launch Banner
                item {
                    NeonGamingCard(
                        accentColor = if (connectedState != null) ext.verifiedGreen else ext.electricBlue
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = if (connectedState != null) {
                                        "Connected: ${connectedState.peerName}"
                                    } else {
                                        "Ready to Connect"
                                    },
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = connectedState?.detail
                                        ?: "Zero TV app required. Choose Bluetooth HID or a compatible Wi-Fi mode below.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                label = if (connectedState != null) "Connected" else "Not connected",
                                color = if (connectedState != null) ext.verifiedGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Controller Mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ControllerMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = prefs.controllerMode == mode,
                                    onClick = { viewModel.setControllerMode(mode) },
                                    label = { Text(mode.shortLabel) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("dashboard_mode_chip_${mode.name.lowercase()}")
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Controller Model",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ControllerModel.entries.forEach { model ->
                                FilterChip(
                                    selected = prefs.controllerModel == model,
                                    onClick = { viewModel.setControllerModel(model) },
                                    label = { Text(model.displayName) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("dashboard_model_chip_${model.name.lowercase()}")
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenController,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dashboard_open_controller_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (connectedState != null) ext.verifiedGreen else ext.electricBlue,
                                    contentColor = if (connectedState != null) ext.canvas else MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(Icons.Default.Gamepad, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (connectedState != null) "Open Controller" else "Preview Controller")
                            }
                            if (connectedState != null) {
                                OutlinedButton(
                                    onClick = { viewModel.disconnectAll() },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("dashboard_disconnect_button")
                                ) {
                                    Text("Disconnect")
                                }
                            }
                        }
                    }
                }

                // Bluetooth Controller Card (Primary)
                item {
                    NeonGamingCard(
                        accentColor = when (btAvail) {
                            ConnectionAvailability.CONNECTED -> ext.verifiedGreen
                            ConnectionAvailability.UNSUPPORTED -> ext.errorCoral
                            ConnectionAvailability.AVAILABLE -> ext.cyan
                            else -> ext.electricBlue
                        },
                        onClick = onOpenBluetooth,
                        modifier = Modifier.testTag("dashboard_bluetooth_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Bluetooth, contentDescription = null, tint = ext.electricBlue)
                                Column {
                                    Text("Bluetooth Controller", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        "Primary Full-Gamepad Mode (HID)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.cyan
                                    )
                                }
                            }
                            AvailabilityBadge(availability = btAvail)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = when (btAvail) {
                                ConnectionAvailability.UNSUPPORTED ->
                                    "Your phone does not support Bluetooth HID Device mode. Tap for details and Wi-Fi alternatives."
                                ConnectionAvailability.CONNECTED ->
                                    "Active Bluetooth HID gamepad link. Open the virtual controller to play."
                                ConnectionAvailability.AVAILABLE ->
                                    "Bluetooth HID gamepad profile verified on this phone. Tap to pair or connect to your TV."
                                ConnectionAvailability.CHECKING ->
                                    "Verifying Bluetooth HID Device hardware capability..."
                                ConnectionAvailability.NOT_CONNECTED ->
                                    "Tap to verify Bluetooth permissions, probe HID support, and pair with your TV."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Wi-Fi Controller Card (Conditional)
                item {
                    NeonGamingCard(
                        accentColor = when (wifiAvail) {
                            ConnectionAvailability.CONNECTED -> ext.verifiedGreen
                            ConnectionAvailability.AVAILABLE -> ext.neonPurple
                            else -> null
                        },
                        onClick = onOpenWifiHub,
                        modifier = Modifier.testTag("dashboard_wifi_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Wifi, contentDescription = null, tint = ext.neonPurple)
                                Column {
                                    Text("Wi-Fi Controller Modes", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        "Conditional • Receiver-Free Integrations",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.neonPurple
                                    )
                                }
                            }
                            AvailabilityBadge(availability = wifiAvail)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Game-specific network companions, TV Browser Receiver Bridge, or Basic Android TV Network Remote (D-Pad/OK/Back only). Requires a compatible existing TV interface.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Multiplayer & Player Slot Card
                item {
                    NeonGamingCard(accentColor = ext.cyan) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Groups, contentDescription = null, tint = ext.cyan)
                                Text("Player Identity & Multi-Phone", style = MaterialTheme.typography.titleMedium)
                            }
                            StatusPill(
                                label = "$connectedCount active link${if (connectedCount == 1) "" else "s"}",
                                color = if (connectedCount > 0) ext.verifiedGreen else ext.cyan
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        PlayerSlotSelector(
                            selectedSlot = prefs.preferredPlayerSlot,
                            onSelectSlot = viewModel::setPreferredPlayerSlot
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "For couch multiplayer, each friend runs PlayTogether on their own phone and pairs independently via TV Bluetooth settings (or connects to a multi-client Wi-Fi game/browser receiver), if the TV and game support multiple controllers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Compatibility Center & Customization Row
                item {
                    val supportedCount = compatItems.count { it.status == CompatibilityStatus.SUPPORTED }
                    val totalCount = compatItems.size
                    NeonGamingCard(
                        onClick = onOpenCompatibility,
                        modifier = Modifier.testTag("dashboard_compatibility_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = ext.verifiedGreen)
                                Column {
                                    Text("Device Compatibility Center", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "$supportedCount of $totalCount checks verified supported",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ext.cyan)
                        }
                    }
                }

                item {
                    NeonGamingCard(
                        onClick = onOpenCustomizer,
                        modifier = Modifier.testTag("dashboard_customizer_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = ext.electricBlue)
                                Column {
                                    Text("Controller Customization", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Model: ${prefs.controllerModel.displayName} • ${activeProfile?.profile?.name ?: "Console Dual-Stick"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusPill(label = "Edit Layout", color = ext.electricBlue)
                        }
                    }
                }

                // Connection Help & Diagnostics
                item {
                    NeonGamingCard(
                        onClick = onOpenDiagnosticsHelp,
                        modifier = Modifier.testTag("dashboard_diagnostics_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Build, contentDescription = null, tint = ext.warningAmber)
                                Column {
                                    Text("Connection Diagnostics & Help", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "HID probe, live input tester, pairing guide, and troubleshooting",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                contentDescription = null,
                                tint = ext.cyan
                            )
                        }
                    }
                }
            }
        }
    }
}
