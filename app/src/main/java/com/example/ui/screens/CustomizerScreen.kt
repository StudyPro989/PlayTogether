package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ControlElementEntity
import com.example.data.local.DefaultProfilePresets
import com.example.data.model.ControlType
import com.example.data.model.ControllerModel
import com.example.ui.PlayTogetherViewModel
import com.example.ui.components.AnalogJoystickControl
import com.example.ui.components.ControllerShellBackdrop
import com.example.ui.components.DpadControl
import com.example.ui.components.GamepadRoundButton
import com.example.ui.components.NeonGamingCard
import com.example.ui.components.resolveFaceButtonVisual
import com.example.ui.components.stickAccentColorFor
import com.example.ui.theme.LocalPlayTogetherColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizerScreen(
    viewModel: PlayTogetherViewModel,
    onBack: () -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val profiles by viewModel.allProfiles.collectAsStateWithLifecycle()
    val activeProfileWithElements by viewModel.activeProfile.collectAsStateWithLifecycle()
    val activeModel = prefs.controllerModel

    var editingProfile by remember { mutableStateOf(DefaultProfilePresets.defaultDualStickProfile()) }
    var editingElements by remember { mutableStateOf(DefaultProfilePresets.dualStickConsoleElements()) }
    var selectedControlType by remember { mutableStateOf(ControlType.BTN_A.name) }
    var showNewProfileDialog by remember { mutableStateOf(false) }
    var newProfileName by remember { mutableStateOf("") }
    var savedBanner by remember { mutableStateOf(false) }

    LaunchedEffect(activeProfileWithElements) {
        activeProfileWithElements?.let { loaded ->
            editingProfile = loaded.profile
            editingElements = loaded.elements
        }
    }

    val colorChoices = listOf(
        0xFF2979FFL to "Electric Blue",
        0xFF9D4EDDL to "Neon Purple",
        0xFF00E5FFL to "Cyan",
        0xFF00E676L to "Neon Green",
        0xFFFFB300L to "Amber",
        0xFFFF4D6DL to "Coral"
    )

    Scaffold(
        containerColor = ext.canvas,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Controller Customization", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("customizer_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showNewProfileDialog = true },
                        modifier = Modifier.testTag("customizer_new_profile_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Create new profile")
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
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Profile Selector Strip
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(profiles, key = { it.profile.id }) { item ->
                        FilterChip(
                            selected = item.profile.id == editingProfile.id,
                            onClick = { viewModel.setActiveProfile(item.profile.id) },
                            label = { Text(item.profile.name) }
                        )
                    }
                }
            }

            // Controller Model Selector Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Controller Model", style = MaterialTheme.typography.labelLarge, color = ext.cyan)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ControllerModel.entries, key = { it.name }) { model ->
                            FilterChip(
                                selected = model == activeModel,
                                onClick = { viewModel.setControllerModel(model) },
                                label = { Text(model.displayName) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("customizer_model_chip_${model.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Live Interactive Preview Canvas (16:9 miniature landscape controller)
            item {
                NeonGamingCard(accentColor = ext.cyan) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Live Layout Preview (Drag Controls)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Selected: ${runCatching { ControlType.valueOf(selectedControlType).label }.getOrDefault(selectedControlType)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.cyan
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(MaterialTheme.shapes.medium)
                            .background(ext.canvas)
                    ) {
                        ControllerShellBackdrop(model = activeModel)
                        val density = LocalDensity.current
                        val canvasW = with(density) { maxWidth.toPx() }
                        val canvasH = with(density) { maxHeight.toPx() }

                        editingElements.filter { el ->
                            el.controlType != ControlType.RIGHT_STICK.name || editingProfile.showRightStick
                        }.forEach { el ->
                            val type = runCatching { ControlType.valueOf(el.controlType) }.getOrNull() ?: return@forEach
                            val isSelected = el.controlType == selectedControlType
                            val baseDp = when (type) {
                                ControlType.LEFT_STICK, ControlType.RIGHT_STICK -> editingProfile.joystickSizeDp * 0.42f * el.scale
                                ControlType.DPAD -> 54f * el.scale
                                ControlType.BTN_A, ControlType.BTN_B, ControlType.BTN_X, ControlType.BTN_Y -> 28f * el.scale
                                else -> 34f * el.scale
                            }.dp
                            val basePx = with(density) { baseDp.toPx() }
                            val xPx = (el.offsetXFraction * canvasW - basePx / 2f).coerceIn(0f, (canvasW - basePx).coerceAtLeast(0f))
                            val yPx = (el.offsetYFraction * canvasH - basePx / 2f).coerceIn(0f, (canvasH - basePx).coerceAtLeast(0f))

                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                                    .alpha(if (el.visible) editingProfile.buttonOpacity else 0.25f)
                                    .pointerInput(el.controlType, canvasW, canvasH) {
                                        detectDragGestures(
                                            onDragStart = { selectedControlType = el.controlType }
                                        ) { change, dragAmount ->
                                            change.consume()
                                            editingElements = editingElements.map { item ->
                                                if (item.controlType == el.controlType) {
                                                    val nextX = (item.offsetXFraction + dragAmount.x / canvasW).coerceIn(0.06f, 0.94f)
                                                    val nextY = (item.offsetYFraction + dragAmount.y / canvasH).coerceIn(0.08f, 0.92f)
                                                    item.copy(offsetXFraction = nextX, offsetYFraction = nextY)
                                                } else item
                                            }
                                            savedBanner = false
                                        }
                                    }
                                    .clickable { selectedControlType = el.controlType },
                                contentAlignment = Alignment.Center
                            ) {
                                when (type) {
                                    ControlType.LEFT_STICK, ControlType.RIGHT_STICK -> AnalogJoystickControl(
                                        label = if (type == ControlType.LEFT_STICK) "L" else "R",
                                        sizeDp = baseDp,
                                        accentColor = if (isSelected) ext.cyan else stickAccentColorFor(type == ControlType.LEFT_STICK, activeModel, ext),
                                        opacity = editingProfile.buttonOpacity,
                                        deadZonePercent = editingProfile.deadZonePercent,
                                        onMove = { _, _ -> },
                                        enabled = false
                                    )
                                    ControlType.DPAD -> DpadControl(
                                        sizeDp = baseDp,
                                        accentColor = if (isSelected) ext.cyan else Color(activeModel.accentHex),
                                        opacity = editingProfile.buttonOpacity,
                                        hapticsEnabled = false,
                                        onDirectionChanged = {},
                                        enabled = false
                                    )
                                    ControlType.BTN_A, ControlType.BTN_B, ControlType.BTN_X, ControlType.BTN_Y -> {
                                        val visual = resolveFaceButtonVisual(type, activeModel, Color(editingProfile.buttonColorHex), ext)
                                        GamepadRoundButton(
                                            label = visual.label,
                                            sizeDp = baseDp,
                                            accentColor = if (isSelected) ext.cyan else visual.accentColor,
                                            opacity = editingProfile.buttonOpacity,
                                            hapticsEnabled = false,
                                            onPressedChange = {},
                                            enabled = false,
                                            glyph = visual.glyph,
                                            containerColor = visual.containerColor
                                        )
                                    }
                                    else -> Surface(
                                        modifier = Modifier.size(baseDp),
                                        shape = CircleShape,
                                        color = Color(activeModel.accentHex).copy(alpha = 0.25f),
                                        border = BorderStroke(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) ext.cyan else Color(activeModel.accentHex)
                                        )
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(activeModel.buttonLabelFor(type), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Selected Control Size & Visibility
            val selectedElement = editingElements.firstOrNull { it.controlType == selectedControlType }
            if (selectedElement != null) {
                item {
                    NeonGamingCard {
                        Text(
                            "Selected Control: ${runCatching { ControlType.valueOf(selectedElement.controlType).label }.getOrDefault("")}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Button / Control Size: ${(selectedElement.scale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = selectedElement.scale,
                            onValueChange = { scale ->
                                editingElements = editingElements.map {
                                    if (it.controlType == selectedElement.controlType) it.copy(scale = scale) else it
                                }
                                savedBanner = false
                            },
                            valueRange = 0.7f..1.45f
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Visible on Controller", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = selectedElement.visible,
                                onCheckedChange = { vis ->
                                    editingElements = editingElements.map {
                                        if (it.controlType == selectedElement.controlType) it.copy(visible = vis) else it
                                    }
                                    savedBanner = false
                                }
                            )
                        }
                    }
                }
            }

            // Global Appearance & Joystick Tuning
            item {
                NeonGamingCard {
                    Text("Button Color & Transparency", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        colorChoices.forEach { (hex, _) ->
                            val selected = editingProfile.buttonColorHex == hex
                            Surface(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        editingProfile = editingProfile.copy(buttonColorHex = hex)
                                        savedBanner = false
                                    },
                                shape = CircleShape,
                                color = Color(hex),
                                border = BorderStroke(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) Color.White else ext.neonBorder
                                )
                            ) {}
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Transparency / Opacity: ${(editingProfile.buttonOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = editingProfile.buttonOpacity,
                        onValueChange = {
                            editingProfile = editingProfile.copy(buttonOpacity = it)
                            savedBanner = false
                        },
                        valueRange = 0.35f..1.0f
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Joystick Size: ${editingProfile.joystickSizeDp.roundToInt()} dp", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = editingProfile.joystickSizeDp,
                        onValueChange = {
                            editingProfile = editingProfile.copy(joystickSizeDp = it)
                            savedBanner = false
                        },
                        valueRange = 110f..190f
                    )

                    Text("Joystick Sensitivity: ${"%.2f".format(editingProfile.joystickSensitivity)}x", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = editingProfile.joystickSensitivity,
                        onValueChange = {
                            editingProfile = editingProfile.copy(joystickSensitivity = it)
                            savedBanner = false
                        },
                        valueRange = 0.5f..1.8f
                    )

                    Text("Analog Dead Zone: ${editingProfile.deadZonePercent}%", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = editingProfile.deadZonePercent.toFloat(),
                        onValueChange = {
                            editingProfile = editingProfile.copy(deadZonePercent = it.roundToInt())
                            savedBanner = false
                        },
                        valueRange = 0f..35f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show Right Analog Stick", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = editingProfile.showRightStick,
                            onCheckedChange = {
                                editingProfile = editingProfile.copy(showRightStick = it)
                                savedBanner = false
                            }
                        )
                    }
                }
            }

            // Save / Restore / Delete Actions
            item {
                if (savedBanner) {
                    Text(
                        "Layout saved locally to ${editingProfile.name}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.verifiedGreen
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.saveCustomLayout(editingProfile, editingElements)
                            savedBanner = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("customizer_save_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.electricBlue)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Save Layout")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.restoreDefaultLayout(editingProfile)
                            savedBanner = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("customizer_restore_button")
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Restore Default")
                    }
                }
                if (!editingProfile.isDefault) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            viewModel.deleteCustomProfile(editingProfile.id)
                            profiles.firstOrNull()?.let { viewModel.setActiveProfile(it.profile.id) }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = ext.errorCoral)
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Delete Custom Profile", color = ext.errorCoral)
                    }
                }
            }
        }
    }

    if (showNewProfileDialog) {
        AlertDialog(
            onDismissRequest = { showNewProfileDialog = false },
            title = { Text("New Controller Profile") },
            text = {
                OutlinedTextField(
                    value = newProfileName,
                    onValueChange = { newProfileName = it },
                    label = { Text("Profile Name (e.g. Racing, FPS)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val current = activeProfileWithElements
                        if (current != null) {
                            viewModel.createProfileCopy(newProfileName, current)
                        }
                        newProfileName = ""
                        showNewProfileDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewProfileDialog = false }) { Text("Cancel") }
            }
        )
    }
}
