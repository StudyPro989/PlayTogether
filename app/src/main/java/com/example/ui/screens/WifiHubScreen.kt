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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ControllerMode
import com.example.data.model.TransportConnectionState
import com.example.data.model.TransportType
import com.example.data.model.WifiCompanionProtocol
import com.example.transport.DeviceCapabilityChecker
import com.example.transport.wifi.TvRemoteKey
import com.example.ui.PlayTogetherViewModel
import com.example.ui.components.NeonGamingCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalPlayTogetherColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiHubScreen(
    viewModel: PlayTogetherViewModel,
    onBack: () -> Unit,
    onOpenController: () -> Unit,
    onOpenBluetooth: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    val context = LocalContext.current
    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val preferredTab by viewModel.selectedWifiTab.collectAsStateWithLifecycle()
    val wifiConnected = DeviceCapabilityChecker.isWifiConnected(context)

    var selectedTab by rememberSaveable { mutableIntStateOf(preferredTab.coerceIn(0, 2)) }
    LaunchedEffect(preferredTab) {
        selectedTab = preferredTab.coerceIn(0, 2)
    }
    val tabs = listOf("Game Companion", "Browser Bridge", "TV Remote")

    Scaffold(
        containerColor = ext.canvas,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Wi-Fi Controller Hub", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("wifi_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.canvas)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 720.dp)
        ) {
            if (!wifiConnected) {
                NeonGamingCard(
                    accentColor = ext.errorCoral,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = ext.errorCoral)
                        Text("Wi-Fi is disconnected", style = MaterialTheme.typography.titleMedium, color = ext.errorCoral)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Connect your phone and TV to the same local Wi-Fi network to use Wi-Fi modes, or use Bluetooth HID instead.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ext.cardSurface,
                contentColor = ext.cyan
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = {
                            selectedTab = index
                            viewModel.selectWifiTab(index)
                        },
                        text = { Text(title, maxLines = 1) },
                        modifier = Modifier.testTag("wifi_tab_$index")
                    )
                }
            }

            when (selectedTab) {
                0 -> GameCompanionTab(viewModel, prefs.lastCompanionHost, prefs.lastCompanionPort, prefs.lastCompanionProtocol, onOpenController, onOpenBluetooth)
                1 -> BrowserBridgeTab(viewModel, onOpenController)
                2 -> TvRemoteTab(
                    viewModel = viewModel,
                    initialHost = prefs.lastTvRemoteHost,
                    onOpenBluetooth = onOpenBluetooth,
                    onOpenController = {
                        viewModel.setControllerMode(ControllerMode.TV_REMOTE)
                        onOpenController()
                    }
                )
            }
        }
    }
}

@Composable
private fun GameCompanionTab(
    viewModel: PlayTogetherViewModel,
    initialHost: String,
    initialPort: Int,
    initialProtocol: WifiCompanionProtocol,
    onOpenController: () -> Unit,
    onOpenBluetooth: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    val compState by viewModel.companionState.collectAsStateWithLifecycle()
    val discovered by viewModel.discoveredCompanionEndpoints.collectAsStateWithLifecycle()
    val scanning by viewModel.isCompanionScanning.collectAsStateWithLifecycle()

    var host by remember(initialHost) { mutableStateOf(initialHost) }
    var portText by remember(initialPort) { mutableStateOf(initialPort.toString()) }
    var protocol by remember(initialProtocol) { mutableStateOf(initialProtocol) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NeonGamingCard(accentColor = ext.neonPurple) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.SportsEsports, contentDescription = null, tint = ext.neonPurple)
                    Text("Game-Specific Companion", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Connects to games that already provide a documented local network controller interface (WebSocket or UDP JSON). Not all games support network controllers—if your TV has no compatible receiver, use Bluetooth HID instead.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            NeonGamingCard {
                Text("Endpoint Configuration", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("TV / Game IP Address (e.g. 192.168.1.45)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("companion_host_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Port (e.g. 9090)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("companion_port_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WifiCompanionProtocol.entries.forEach { item ->
                        FilterChip(
                            selected = protocol == item,
                            onClick = { protocol = item },
                            label = { Text(item.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            viewModel.connectWifiCompanion(host, portText.toIntOrNull() ?: 9090, protocol)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("companion_connect_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.electricBlue)
                    ) {
                        Text("Connect")
                    }
                    OutlinedButton(
                        onClick = {
                            if (scanning) viewModel.stopWifiCompanionScan() else viewModel.scanWifiCompanion()
                        },
                        modifier = Modifier.height(48.dp).testTag("companion_scan_button")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (scanning) "Stop Scan" else "Scan LAN")
                    }
                }
            }
        }

        // State Feedback
        item {
            when (val st = compState) {
                is TransportConnectionState.Connected -> {
                    NeonGamingCard(accentColor = ext.verifiedGreen) {
                        Text("Connected to ${st.peerName}", style = MaterialTheme.typography.titleMedium, color = ext.verifiedGreen)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(st.detail, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onOpenController,
                                modifier = Modifier.weight(1f).height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.verifiedGreen, contentColor = ext.canvas)
                            ) {
                                Icon(Icons.Default.Gamepad, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Controller")
                            }
                            OutlinedButton(
                                onClick = { viewModel.disconnectWifiCompanion() },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Disconnect")
                            }
                        }
                    }
                }
                is TransportConnectionState.Error -> {
                    NeonGamingCard(accentColor = ext.errorCoral) {
                        Text(st.message, style = MaterialTheme.typography.titleMedium, color = ext.errorCoral)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(st.recoveryHint, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(onClick = onOpenBluetooth, modifier = Modifier.height(48.dp)) {
                            Text("Try Bluetooth HID Instead")
                        }
                    }
                }
                is TransportConnectionState.Checking -> {
                    NeonGamingCard(accentColor = ext.warningAmber) {
                        Text(st.message, style = MaterialTheme.typography.bodyMedium, color = ext.warningAmber)
                    }
                }
                else -> {}
            }
        }

        if (discovered.isNotEmpty()) {
            item { Text("Discovered LAN Services", style = MaterialTheme.typography.titleMedium) }
            items(discovered) { ep ->
                NeonGamingCard(
                    onClick = {
                        host = ep.host
                        portText = ep.port.toString()
                    }
                ) {
                    Text(ep.serviceName, style = MaterialTheme.typography.titleMedium)
                    Text("${ep.host}:${ep.port} (${ep.serviceType})", style = MaterialTheme.typography.labelMedium, color = ext.cyan)
                }
            }
        }
    }
}

@Composable
private fun BrowserBridgeTab(
    viewModel: PlayTogetherViewModel,
    onOpenController: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    val clipboard = LocalClipboardManager.current
    val bridgeState by viewModel.bridgeState.collectAsStateWithLifecycle()
    val hostedUrl by viewModel.browserBridgeUrl.collectAsStateWithLifecycle()
    val clientCount by viewModel.browserBridgeClients.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NeonGamingCard(accentColor = ext.cyan) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Language, contentDescription = null, tint = ext.cyan)
                    Text("TV Browser-Based Controller Bridge", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Your phone hosts a local controller webpage. Open the URL in your TV's existing web browser—the browser tab acts as the receiver for compatible browser-based games or web experiences. It cannot inject inputs into native Android TV apps.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            NeonGamingCard(
                accentColor = when {
                    clientCount > 0 -> ext.verifiedGreen
                    hostedUrl != null -> ext.cyan
                    else -> null
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Local Bridge Server", style = MaterialTheme.typography.titleMedium)
                    StatusPill(
                        label = when {
                            clientCount > 0 -> "$clientCount browser connected"
                            hostedUrl != null -> "Waiting for TV browser"
                            else -> "Stopped"
                        },
                        color = when {
                            clientCount > 0 -> ext.verifiedGreen
                            hostedUrl != null -> ext.cyan
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                if (hostedUrl != null) {
                    Text("Open this address in your TV's web browser:", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = hostedUrl.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.cyan,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { clipboard.setText(AnnotatedString(hostedUrl.orEmpty())) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy Bridge URL")
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onOpenController,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("bridge_open_controller_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (clientCount > 0) ext.verifiedGreen else ext.electricBlue,
                                contentColor = if (clientCount > 0) ext.canvas else MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(if (clientCount > 0) "Open Controller" else "Open Controller (Waiting)")
                        }
                        OutlinedButton(
                            onClick = { viewModel.stopBrowserBridge() },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("bridge_stop_button")
                        ) {
                            Text("Stop Bridge")
                        }
                    }
                } else {
                    Button(
                        onClick = { viewModel.startBrowserBridge() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("bridge_start_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.electricBlue)
                    ) {
                        Text("Start TV Browser Bridge")
                    }
                }

                if (bridgeState is TransportConnectionState.Error) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        (bridgeState as TransportConnectionState.Error).message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.errorCoral
                    )
                }
            }
        }
    }
}

@Composable
private fun TvRemoteTab(
    viewModel: PlayTogetherViewModel,
    initialHost: String,
    onOpenBluetooth: () -> Unit,
    onOpenController: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    val remoteState by viewModel.tvRemoteState.collectAsStateWithLifecycle()
    val discoveredTvs by viewModel.discoveredTvRemotes.collectAsStateWithLifecycle()
    val scanning by viewModel.isTvRemoteScanning.collectAsStateWithLifecycle()

    var manualIp by remember(initialHost) { mutableStateOf(initialHost) }
    var pinInput by remember { mutableStateOf("") }
    val isConnecting = remoteState is TransportConnectionState.Checking

    LaunchedEffect(remoteState) {
        if (remoteState is TransportConnectionState.PairingRequired) {
            pinInput = ""
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NeonGamingCard(accentColor = ext.warningAmber) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.SettingsRemote, contentDescription = null, tint = ext.warningAmber)
                    Text("Basic Android TV Network Remote", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Uses the Android TV Remote v2 interface (_androidtvremote2._tcp) to send D-Pad, OK, Back, Home, Menu, and key-based controls. Many TV games require a physical gamepad device—pair via Bluetooth HID to play all gamepad games and use dual analog sticks.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenBluetooth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("tv_remote_switch_bluetooth_button")
                ) {
                    Text("Switch to Bluetooth HID for Full Games")
                }
            }
        }

        item {
            NeonGamingCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Find Android TV / Google TV", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = {
                            if (scanning) viewModel.stopTvRemoteScan() else viewModel.scanTvRemotes()
                        },
                        modifier = Modifier.height(48.dp).testTag("tv_remote_scan_button")
                    ) {
                        Text(if (scanning) "Stop Scan" else "Scan for TVs")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = manualIp,
                    onValueChange = { manualIp = it },
                    label = { Text("Or enter TV IP Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tv_remote_ip_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { viewModel.connectTvRemote(manualIp, manualIp) },
                    enabled = !isConnecting,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("tv_remote_connect_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.electricBlue)
                ) {
                    Text(if (isConnecting) "Connecting..." else "Connect / Pair Remote")
                }
            }
        }

        if (discoveredTvs.isNotEmpty()) {
            items(discoveredTvs) { tv ->
                NeonGamingCard(
                    onClick = {
                        if (!isConnecting) {
                            manualIp = tv.host
                            viewModel.connectTvRemote(tv.host, tv.serviceName)
                        }
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Tv, contentDescription = null, tint = ext.cyan)
                        Column {
                            Text(tv.serviceName, style = MaterialTheme.typography.titleMedium)
                            Text(tv.host, style = MaterialTheme.typography.labelMedium, color = ext.cyan)
                        }
                    }
                }
            }
        }

        item {
            when (val st = remoteState) {
                is TransportConnectionState.PairingRequired -> {
                    NeonGamingCard(accentColor = ext.cyan) {
                        Text("Enter TV Pairing Code", style = MaterialTheme.typography.titleMedium, color = ext.cyan)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(st.prompt, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { raw ->
                                pinInput = raw.uppercase().filter { ch -> ch in '0'..'9' || ch in 'A'..'F' }.take(6)
                            },
                            label = { Text("6-character TV code (Hex)") },
                            supportingText = { Text("${pinInput.length}/6 hex characters") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("tv_remote_pin_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.submitTvRemotePin(pinInput) },
                            enabled = pinInput.length == 6,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("tv_remote_submit_pin_button")
                        ) {
                            Text("Verify Pairing Code")
                        }
                    }
                }

                is TransportConnectionState.Connected -> {
                    if (st.transport == TransportType.WIFI_TV_REMOTE) {
                        NeonGamingCard(accentColor = ext.verifiedGreen) {
                            Text("Connected: ${st.peerName}", style = MaterialTheme.typography.titleMedium, color = ext.verifiedGreen)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onOpenController,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("tv_remote_open_controller_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.verifiedGreen,
                                        contentColor = ext.canvas
                                    )
                                ) {
                                    Icon(Icons.Default.Gamepad, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open TV Remote")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.disconnectTvRemote() },
                                    modifier = Modifier.height(48.dp).testTag("tv_remote_disconnect_button")
                                ) {
                                    Text("Disconnect")
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            // Basic Navigation Pad
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.sendTvRemoteKey(TvRemoteKey.DPAD_UP) },
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Up")
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { viewModel.sendTvRemoteKey(TvRemoteKey.DPAD_LEFT) },
                                        modifier = Modifier.size(64.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Left")
                                    }
                                    Button(
                                        onClick = { viewModel.sendTvRemoteKey(TvRemoteKey.DPAD_CENTER) },
                                        modifier = Modifier.size(64.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = ext.cyan, contentColor = ext.canvas)
                                    ) {
                                        Text("OK")
                                    }
                                    Button(
                                        onClick = { viewModel.sendTvRemoteKey(TvRemoteKey.DPAD_RIGHT) },
                                        modifier = Modifier.size(64.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Right")
                                    }
                                }
                                Button(
                                    onClick = { viewModel.sendTvRemoteKey(TvRemoteKey.DPAD_DOWN) },
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Down")
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = { viewModel.sendTvRemoteKey(TvRemoteKey.BACK) },
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("Back") }
                                    OutlinedButton(
                                        onClick = { viewModel.sendTvRemoteKey(TvRemoteKey.HOME) },
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("Home") }
                                    OutlinedButton(
                                        onClick = { viewModel.sendTvRemoteKey(TvRemoteKey.MENU) },
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("Menu") }
                                }
                            }
                        }
                    }
                }

                is TransportConnectionState.Error -> {
                    NeonGamingCard(accentColor = ext.errorCoral) {
                        Text(st.message, style = MaterialTheme.typography.titleMedium, color = ext.errorCoral)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(st.recoveryHint, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                is TransportConnectionState.Checking -> {
                    NeonGamingCard(accentColor = ext.warningAmber) {
                        Text(st.message, style = MaterialTheme.typography.bodyMedium, color = ext.warningAmber)
                    }
                }

                else -> {}
            }
        }
    }
}
