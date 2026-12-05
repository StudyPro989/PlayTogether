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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CompatibilityCategory
import com.example.data.model.CompatibilityStatus
import com.example.ui.PlayTogetherViewModel
import com.example.ui.components.CompatibilityStatusBadge
import com.example.ui.components.NeonGamingCard
import com.example.ui.theme.LocalPlayTogetherColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompatibilityScreen(
    viewModel: PlayTogetherViewModel,
    onBack: () -> Unit,
    onRunHidProbe: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    val report by viewModel.compatibilityReport.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshCompatibility()
    }

    Scaffold(
        containerColor = ext.canvas,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Device Compatibility Center", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("compat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.refreshCompatibility() },
                        modifier = Modifier.testTag("compat_refresh_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh compatibility checks")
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NeonGamingCard(accentColor = ext.cyan) {
                    Text("Honest Compatibility Verification", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "PlayTogether verifies your phone's real hardware and OS capabilities. TV and game support cannot be assumed solely from a connection—games independently decide whether to accept gamepad and multiplayer input.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onRunHidProbe,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("compat_probe_hid_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.electricBlue)
                    ) {
                        Text("Run Bluetooth HID Hardware Probe")
                    }
                }
            }

            CompatibilityCategory.entries.forEach { category ->
                val itemsForCat = report.filter { it.category == category }
                if (itemsForCat.isNotEmpty()) {
                    item(key = "cat_${category.name}") {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(category.title, style = MaterialTheme.typography.titleLarge, color = ext.cyan)
                    }
                    items(itemsForCat, key = { it.id }) { check ->
                        val accent = when (check.status) {
                            CompatibilityStatus.SUPPORTED -> ext.verifiedGreen
                            CompatibilityStatus.NOT_SUPPORTED -> ext.errorCoral
                            CompatibilityStatus.PARTIALLY_SUPPORTED -> ext.warningAmber
                            CompatibilityStatus.NEEDS_MANUAL_TESTING -> ext.cyan
                            CompatibilityStatus.UNKNOWN -> null
                        }
                        NeonGamingCard(accentColor = accent) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = check.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                CompatibilityStatusBadge(status = check.status)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = check.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!check.recoveryAction.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Next step: ${check.recoveryAction}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.warningAmber
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
