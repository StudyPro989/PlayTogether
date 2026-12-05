package com.example.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.TransportConnectionState
import com.example.data.model.TransportType
import com.example.ui.PlayTogetherViewModel
import com.example.ui.components.AvailabilityBadge
import com.example.ui.components.NeonGamingCard
import com.example.ui.components.TvPairingDiagram
import com.example.ui.theme.LocalPlayTogetherColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BluetoothSetupScreen(
    viewModel: PlayTogetherViewModel,
    onBack: () -> Unit,
    onOpenController: () -> Unit,
    onOpenWifiHub: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    val context = LocalContext.current
    val btHw by viewModel.bluetoothHardware.collectAsStateWithLifecycle()
    val btState by viewModel.bluetoothState.collectAsStateWithLifecycle()
    val btAvail by viewModel.bluetoothAvailability.collectAsStateWithLifecycle()

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.probeBluetoothHid()
    }

    val discoverableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshCompatibility()
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.probeBluetoothHid()
    }

    LaunchedEffect(Unit) {
        viewModel.refreshCompatibility()
    }

    Scaffold(
        containerColor = ext.canvas,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Bluetooth Controller", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("bt_back_button")) {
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
            // Current Status Card
            item {
                NeonGamingCard(
                    accentColor = when (btState) {
                        is TransportConnectionState.Connected -> ext.verifiedGreen
                        is TransportConnectionState.Unsupported, is TransportConnectionState.Error -> ext.errorCoral
                        is TransportConnectionState.WaitingForPeer -> ext.cyan
                        else -> ext.electricBlue
                    }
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
                            Text("HID Gamepad Status", style = MaterialTheme.typography.titleLarge)
                        }
                        AvailabilityBadge(availability = btAvail)
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    when (val state = btState) {
                        is TransportConnectionState.Connected -> {
                            Text(
                                "Connected to ${state.peerName} as a standard Bluetooth Gamepad.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = ext.verifiedGreen
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Open a gamepad-compatible game on your TV and launch the controller below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onOpenController,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("bt_open_controller_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.verifiedGreen,
                                        contentColor = ext.canvas
                                    )
                                ) {
                                    Icon(Icons.Default.Gamepad, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open Controller")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.disconnectBluetooth() },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Disconnect")
                                }
                            }
                        }

                        is TransportConnectionState.Unsupported -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = ext.errorCoral)
                                Text(state.reason, style = MaterialTheme.typography.titleMedium, color = ext.errorCoral)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                state.recoveryHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onOpenWifiHub,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("bt_fallback_wifi_button")
                            ) {
                                Text("Check Wi-Fi Controller Options")
                            }
                        }

                        is TransportConnectionState.WaitingForPeer -> {
                            Text(
                                state.detail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.cyan
                            )
                            if (state.endpointInfo.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Look for this phone on your TV: \"${state.endpointInfo}\"",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                                            putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 180)
                                        }
                                        discoverableLauncher.launch(intent)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("bt_make_discoverable_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.electricBlue)
                            ) {
                                Icon(Icons.Default.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Make Phone Discoverable (3 min)")
                            }
                        }

                        is TransportConnectionState.Error -> {
                            Text(state.message, style = MaterialTheme.typography.titleMedium, color = ext.errorCoral)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                state.recoveryHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            BluetoothActionPrimaryButton(
                                hasPermissions = btHw.hasPermissions,
                                isBtEnabled = btHw.isEnabled,
                                onRequestPerms = {
                                    permLauncher.launch(viewModel.transport.bluetoothEngine.requiredPermissions())
                                },
                                onEnableBt = {
                                    runCatching {
                                        enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                    }.onFailure {
                                        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                                    }
                                },
                                onProbeHid = { viewModel.probeBluetoothHid() }
                            )
                        }

                        is TransportConnectionState.Checking -> {
                            Text(
                                state.message,
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.warningAmber
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = ext.cyan
                            )
                        }

                        else -> {
                            Text(
                                "Verify Bluetooth HID Device support on this phone and register it as a standard gamepad.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            BluetoothActionPrimaryButton(
                                hasPermissions = btHw.hasPermissions,
                                isBtEnabled = btHw.isEnabled,
                                onRequestPerms = {
                                    permLauncher.launch(viewModel.transport.bluetoothEngine.requiredPermissions())
                                },
                                onEnableBt = {
                                    runCatching {
                                        enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                    }.onFailure {
                                        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                                    }
                                },
                                onProbeHid = { viewModel.probeBluetoothHid() }
                            )
                        }
                    }
                }
            }

            // TV Pairing Guide
            item {
                NeonGamingCard(accentColor = ext.neonPurple) {
                    Text("TV Bluetooth Pairing Steps", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(10.dp))
                    TvPairingDiagram()
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "1. Tap 'Enable Gamepad Mode' above and make your phone discoverable.\n" +
                            "2. On Android TV / Google TV, go to Settings -> Remotes & Accessories -> Pair Accessory.\n" +
                            "3. Select your phone when it appears and accept the pairing prompt on both devices.\n" +
                            "4. Note: Not all TVs accept smartphones as Bluetooth gamepads, and not all games support multiple controllers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Already Paired Bluetooth Devices
            if (btHw.hasPermissions && btHw.isEnabled) {
                item {
                    Text("Previously Paired Bluetooth Devices", style = MaterialTheme.typography.titleMedium)
                }
                if (btHw.bondedDevices.isEmpty()) {
                    item {
                        NeonGamingCard {
                            Text(
                                "No paired Bluetooth devices found yet. Pair from your TV's Bluetooth menu first, then tap a TV here to reconnect.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(btHw.bondedDevices, key = { it.address }) { peer ->
                        NeonGamingCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Tv, contentDescription = null, tint = ext.cyan)
                                    Column {
                                        Text(peer.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            peer.address,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                val isConnecting = btState is TransportConnectionState.Checking
                                val isConnected = (btState as? TransportConnectionState.Connected)?.transport == TransportType.BLUETOOTH_HID
                                Button(
                                    onClick = { viewModel.connectBondedBluetooth(peer) },
                                    enabled = btHw.hidRegistered && !isConnecting && !isConnected,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(if (isConnecting) "Connecting..." else "Connect")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BluetoothActionPrimaryButton(
    hasPermissions: Boolean,
    isBtEnabled: Boolean,
    onRequestPerms: () -> Unit,
    onEnableBt: () -> Unit,
    onProbeHid: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    when {
        !hasPermissions -> {
            Button(
                onClick = onRequestPerms,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("bt_grant_permissions_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ext.electricBlue)
            ) {
                Text("Grant Bluetooth Permissions")
            }
        }
        !isBtEnabled -> {
            Button(
                onClick = onEnableBt,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("bt_enable_radio_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ext.electricBlue)
            ) {
                Text("Turn On Bluetooth")
            }
        }
        else -> {
            Button(
                onClick = onProbeHid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("bt_enable_hid_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ext.electricBlue)
            ) {
                Text("Enable HID Gamepad Mode")
            }
        }
    }
}
