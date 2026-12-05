package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CompatibilityStatus
import com.example.transport.DeviceCapabilityChecker
import com.example.ui.PlayTogetherViewModel
import com.example.ui.components.CompatibilityStatusBadge
import com.example.ui.components.NeonGamingCard
import com.example.ui.components.PlayTogetherLogoMark
import com.example.ui.components.TvPairingDiagram
import com.example.ui.theme.LocalPlayTogetherColors

@Composable
fun OnboardingScreen(
    viewModel: PlayTogetherViewModel,
    onFinishToDashboard: () -> Unit,
    onFinishToBluetoothSetup: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    val context = LocalContext.current
    val btHw by viewModel.bluetoothHardware.collectAsStateWithLifecycle()
    val compatItems by viewModel.compatibilityReport.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.probeBluetoothHid()
        viewModel.refreshCompatibility()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ext.canvas, ext.cardSurface.copy(alpha = 0.75f), ext.canvas)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PlayTogetherLogoMark()
                    Column {
                        Text("PlayTogether", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Setup Wizard • Step ${step + 1} of 4",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.cyan
                        )
                    }
                }
                TextButton(
                    onClick = {
                        viewModel.completeOnboarding()
                        onFinishToDashboard()
                    },
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text("Skip")
                }
            }

            LinearProgressIndicator(
                progress = { (step + 1) / 4f },
                modifier = Modifier.fillMaxWidth(),
                color = ext.cyan,
                trackColor = ext.controlWell
            )

            when (step) {
                0 -> {
                    NeonGamingCard(accentColor = ext.electricBlue) {
                        Icon(
                            imageVector = Icons.Default.Tv,
                            contentDescription = "Zero TV Installation",
                            tint = ext.cyan,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            "One TV. Multiple Controllers. More Fun.",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "PlayTogether turns your Android smartphone into a virtual game controller for compatible games on Android TV and Google TV.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        TvPairingDiagram()
                    }

                    NeonGamingCard(accentColor = ext.neonPurple) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = ext.neonPurple)
                            Text("Smartphone-Only & Private", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "• Nothing to install on your Android TV or Google TV.\n" +
                                "• No account required and zero controller inputs leave your local network.\n" +
                                "• Honest capability detection—we never fake pairing or game support.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                1 -> {
                    NeonGamingCard(accentColor = ext.cyan) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Bluetooth, contentDescription = null, tint = ext.cyan)
                            Text("Permissions & Compatibility Probe", style = MaterialTheme.typography.titleLarge)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Bluetooth Connect and Advertise permissions are needed ONLY so your phone can register as a standard Bluetooth game controller and let your TV pair with it.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                if (btHw.hasPermissions) {
                                    viewModel.probeBluetoothHid()
                                } else {
                                    permissionLauncher.launch(viewModel.transport.bluetoothEngine.requiredPermissions())
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("onboarding_check_permissions_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ext.electricBlue)
                        ) {
                            Text(if (btHw.hasPermissions) "Run Phone Capability Probe" else "Grant Bluetooth Access & Probe")
                        }
                    }

                    NeonGamingCard {
                        Text("Live Phone Diagnostics", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        compatItems.filter { it.category.name == "PHONE" }.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(item.title, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        item.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                CompatibilityStatusBadge(status = item.status)
                            }
                        }
                    }
                }

                2 -> {
                    val hidSupported = btHw.hidProxyAvailable == true
                    val wifiReady = DeviceCapabilityChecker.isWifiConnected(context)
                    NeonGamingCard(
                        accentColor = if (hidSupported) ext.verifiedGreen else ext.warningAmber
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (hidSupported) Icons.Default.CheckCircle else Icons.Default.Wifi,
                                contentDescription = null,
                                tint = if (hidSupported) ext.verifiedGreen else ext.warningAmber
                            )
                            Text(
                                text = if (hidSupported) {
                                    "Recommended: Bluetooth HID Gamepad"
                                } else {
                                    "Recommended: Review Compatibility & Wi-Fi Modes"
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = when {
                                hidSupported ->
                                    "Your phone supports Bluetooth HID Device mode! This provides full analog dual-stick and ABXY gamepad support for compatible Android TV games."
                                btHw.hidProxyAvailable == false ->
                                    "Your phone does not support Bluetooth HID Device mode. You can still use Wi-Fi modes when a compatible TV browser game, network-enabled game, or Android TV remote interface is available."
                                !btHw.hasPermissions ->
                                    "Bluetooth permissions were not granted yet. Grant permissions or explore receiver-free Wi-Fi options on the dashboard."
                                else ->
                                    "Tap 'Run Phone Capability Probe' on the previous step to verify Bluetooth HID support, or continue with ${if (wifiReady) "Wi-Fi options" else "the dashboard"}."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    NeonGamingCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Devices, contentDescription = null, tint = ext.cyan)
                            Text("Available Wi-Fi Integrations", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "• Game-Specific Companion: For games that expose a documented network controller endpoint.\n" +
                                "• TV Browser Bridge: Hosts a local webpage opened in your TV's web browser for web games.\n" +
                                "• Basic TV Remote: Official Android TV Remote v2 navigation (D-Pad, OK, Back, Home) — not a full gamepad.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                3 -> {
                    NeonGamingCard(accentColor = ext.electricBlue) {
                        Text("How to Pair with Your TV", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(10.dp))
                        TvPairingDiagram()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "1. Activate Bluetooth Controller mode in PlayTogether.\n" +
                                "2. On your Android TV or Google TV, open Settings -> Remotes & Accessories -> Pair Accessory.\n" +
                                "3. Select your phone when it appears and confirm pairing on both screens.\n" +
                                "4. Launch a gamepad-compatible TV game and tap Open Controller!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("onboarding_back_button")
                    ) {
                        Text("Back")
                    }
                }
                Button(
                    onClick = {
                        if (step < 3) {
                            if (step == 1 && btHw.hasPermissions && btHw.hidProxyAvailable == null) {
                                viewModel.probeBluetoothHid()
                            }
                            step += 1
                        } else {
                            viewModel.completeOnboarding()
                            if (btHw.hidProxyAvailable == true) {
                                onFinishToBluetoothSetup()
                            } else {
                                onFinishToDashboard()
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("onboarding_next_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.electricBlue)
                ) {
                    Text(if (step < 3) "Continue" else "Start PlayTogether")
                    Spacer(modifier = Modifier.size(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
