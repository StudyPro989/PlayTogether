package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ControllerButtonBit
import com.example.data.model.ControllerInputState
import com.example.data.model.DpadDirection
import com.example.transport.DeviceCapabilityChecker
import com.example.ui.PlayTogetherViewModel
import com.example.ui.components.NeonGamingCard
import com.example.ui.components.TvPairingDiagram
import com.example.ui.theme.LocalPlayTogetherColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsHelpScreen(
    viewModel: PlayTogetherViewModel,
    onBack: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenWifiHub: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    val context = LocalContext.current
    val logs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
    val lastHex by viewModel.lastEncodedHex.collectAsStateWithLifecycle()
    val lastInput by viewModel.lastInputState.collectAsStateWithLifecycle()
    val btHw by viewModel.bluetoothHardware.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = ext.canvas,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Diagnostics & Help", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("diag_back_button")) {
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
            // Quick Diagnostic Tests
            item {
                NeonGamingCard(accentColor = ext.electricBlue) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.BugReport, contentDescription = null, tint = ext.cyan)
                        Text("Hardware & Interface Tests", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val localIp = DeviceCapabilityChecker.getLocalWifiIpv4Address()
                    Text(
                        "• Bluetooth Radio: ${if (btHw.isEnabled) "On" else "Off"} • Permissions: ${if (btHw.hasPermissions) "Granted" else "Missing"}\n" +
                            "• HID Device Profile: ${when (btHw.hidProxyAvailable) { true -> "Supported"; false -> "Unsupported"; null -> "Not probed yet" }}\n" +
                            "• Wi-Fi LAN IP: ${localIp ?: "Disconnected"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { viewModel.probeBluetoothHid() },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("diag_run_hid_test_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ext.electricBlue)
                        ) {
                            Text("Test HID Support")
                        }
                        OutlinedButton(
                            onClick = onOpenWifiHub,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("diag_test_wifi_button")
                        ) {
                            Icon(Icons.Default.Wifi, contentDescription = null)
                            Text(" Wi-Fi Hub")
                        }
                    }
                }
            }

            // Live Input Responsiveness & HID Report Tester
            item {
                NeonGamingCard(accentColor = ext.cyan) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Gamepad, contentDescription = null, tint = ext.cyan)
                        Text("Input Responsiveness Tester", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Hold buttons simultaneously to verify multitouch and inspect the live 7-byte HID gamepad packet (sent to TV if connected).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DiagTestButton("A", ControllerButtonBit.A, lastInput, viewModel, Modifier.weight(1f))
                        DiagTestButton("B", ControllerButtonBit.B, lastInput, viewModel, Modifier.weight(1f))
                        DiagTestButton("X", ControllerButtonBit.X, lastInput, viewModel, Modifier.weight(1f))
                        DiagTestButton("Y", ControllerButtonBit.Y, lastInput, viewModel, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "HID Packet: [$lastHex]",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.cyan
                    )
                    Text(
                        text = "Active inputs: ${lastInput.activeButtonNames().ifEmpty { listOf("None") }.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Illustrated Help & Common Errors Guide
            item {
                NeonGamingCard(accentColor = ext.neonPurple) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Help, contentDescription = null, tint = ext.neonPurple)
                        Text("Illustrated Pairing & Troubleshooting", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    TvPairingDiagram()
                    Spacer(modifier = Modifier.height(10.dp))
                    TroubleshootingRow(
                        "\"Your phone does not support Bluetooth HID Device mode.\"",
                        "Some phone manufacturers disable the HID profile in firmware. Use Wi-Fi Game Companion or TV Browser Bridge where supported."
                    )
                    TroubleshootingRow(
                        "\"Your TV may support Bluetooth controllers, but this phone cannot act as one.\"",
                        "Your TV can still use standard USB/Bluetooth gamepads, or a compatible Wi-Fi integration."
                    )
                    TroubleshootingRow(
                        "\"Wi-Fi controller mode requires a compatible existing TV interface.\"",
                        "PlayTogether does not install a TV receiver app. Open the Browser Bridge in your TV's web browser, connect to a network-capable game, or use Basic TV Remote."
                    )
                    TroubleshootingRow(
                        "\"Your phone is paired, but the selected game may not support gamepad input.\"",
                        "Test D-Pad/A on the TV home screen first. Some TV games only accept TV remote D-Pad keys or single-player input."
                    )
                }
            }

            // Diagnostic Event Log
            item {
                Text("Recent Transport Event Log", style = MaterialTheme.typography.titleMedium)
            }
            if (logs.isEmpty()) {
                item {
                    NeonGamingCard {
                        Text(
                            "No transport events logged yet. Run a HID probe or Wi-Fi scan above.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(logs.take(15), key = { it.id }) { entry ->
                    NeonGamingCard(
                        accentColor = if (entry.isError) ext.errorCoral else null
                    ) {
                        Text(
                            "${entry.timestamp} • ${entry.source}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (entry.isError) ext.errorCoral else ext.cyan
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(entry.message, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagTestButton(
    label: String,
    bit: Int,
    current: ControllerInputState,
    viewModel: PlayTogetherViewModel,
    modifier: Modifier = Modifier
) {
    val ext = LocalPlayTogetherColors.current
    val pressed = current.isButtonPressed(bit)
    Surface(
        modifier = modifier
            .height(48.dp)
            .pointerInput(bit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val anyDown = event.changes.any { it.pressed }
                        val latest = viewModel.lastInputState.value
                        val nextMask = if (anyDown) latest.buttonMask or bit else latest.buttonMask and bit.inv()
                        if (nextMask != latest.buttonMask) {
                            viewModel.submitControllerInput(latest.copy(buttonMask = nextMask))
                        }
                    }
                }
            },
        shape = MaterialTheme.shapes.small,
        color = if (pressed) ext.cyan.copy(alpha = 0.25f) else ext.controlWell,
        border = BorderStroke(1.dp, if (pressed) ext.cyan else ext.neonBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (pressed) ext.cyan else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun TroubleshootingRow(title: String, detail: String) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
