package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.PlayTogetherViewModel
import com.example.ui.components.NeonGamingCard
import com.example.ui.components.PlayerSlotSelector
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalPlayTogetherColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: PlayTogetherViewModel,
    onBack: () -> Unit,
    onOpenCustomizer: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onRelaunchOnboarding: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = ext.canvas,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.canvas)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Theme Selection
            item {
                NeonGamingCard(accentColor = ext.electricBlue) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = ext.cyan)
                        Text("Theme Selection", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val options = listOf(
                            AppThemeMode.DARK_NEON to "Dark Neon",
                            AppThemeMode.LIGHT to "Light",
                            AppThemeMode.HIGH_CONTRAST to "High Contrast"
                        )
                        options.forEach { (mode, label) ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Haptics & Orientation & Reconnect
            item {
                NeonGamingCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Vibration, contentDescription = null, tint = ext.neonPurple)
                        Text("Controller & Connection Preferences", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    SettingToggleRow(
                        title = "Button Press Haptics",
                        subtitle = "Tactile pulse on virtual gamepad press (where device supports vibration)",
                        checked = prefs.hapticsEnabled,
                        onCheckedChange = viewModel::setHapticsEnabled,
                        tag = "settings_haptics_switch"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingToggleRow(
                        title = "Auto-Landscape Controller",
                        subtitle = "Open virtual controller in full-screen landscape dual-stick layout by default",
                        checked = prefs.lockLandscapeInController,
                        onCheckedChange = viewModel::setLockLandscapeInController,
                        tag = "settings_landscape_switch"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingToggleRow(
                        title = "Remember Last Reconnection Target",
                        subtitle = "Save last Wi-Fi host/port locally for quick reconnection",
                        checked = prefs.autoReconnect,
                        onCheckedChange = viewModel::setAutoReconnect,
                        tag = "settings_reconnect_switch"
                    )
                }
            }

            // Player Slot
            item {
                NeonGamingCard {
                    Text("Default Player Badge", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    PlayerSlotSelector(
                        selectedSlot = prefs.preferredPlayerSlot,
                        onSelectSlot = viewModel::setPreferredPlayerSlot
                    )
                }
            }

            // Shortcuts
            item {
                NeonGamingCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = ext.cyan)
                        Text("Layout & Diagnostics", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenCustomizer,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Customize Layout")
                        }
                        OutlinedButton(
                            onClick = onOpenDiagnostics,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Diagnostics & Help")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onRelaunchOnboarding,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Replay Setup & Pairing Wizard")
                    }
                }
            }

            // Privacy & About
            item {
                NeonGamingCard(accentColor = ext.verifiedGreen) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = ext.verifiedGreen)
                        Text("Privacy & Local-Only Guarantee", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "• No account or cloud login is required.\n" +
                            "• Controller inputs never leave your local Bluetooth or Wi-Fi connection.\n" +
                            "• All custom button layouts and profiles are stored locally on your phone.\n" +
                            "• Permissions are requested only when activating Bluetooth HID.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                NeonGamingCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = ext.cyan)
                        Text("About PlayTogether", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "PlayTogether — One TV. Multiple Controllers. More Fun.\nSmartphone-only controller utility for compatible Android TV and Google TV setups.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
