package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.DpadDirection
import com.example.ui.theme.LocalPlayTogetherColors
import kotlin.math.atan2
import kotlin.math.hypot

@Composable
fun AnalogJoystickControl(
    label: String,
    sizeDp: Dp,
    accentColor: Color,
    opacity: Float,
    deadZonePercent: Int,
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val ext = LocalPlayTogetherColors.current
    var knobNormalized by remember { mutableStateOf(Offset.Zero) }
    var activePointer by remember { mutableStateOf<PointerId?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            onMove(0f, 0f)
        }
    }

    Box(
        modifier = modifier
            .size(sizeDp)
            .alpha(opacity.coerceIn(0.35f, 1f))
            .then(
                if (enabled) {
                    Modifier.pointerInput(sizeDp) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val maxRadius = (size.width / 2f) * 0.72f

                                if (activePointer == null) {
                                    val down = event.changes.firstOrNull { it.pressed }
                                    if (down != null) {
                                        activePointer = down.id
                                    }
                                }

                                val currentChange = activePointer?.let { pid ->
                                    event.changes.firstOrNull { it.id == pid }
                                }

                                if (currentChange == null || !currentChange.pressed) {
                                    if (activePointer != null) {
                                        activePointer = null
                                        knobNormalized = Offset.Zero
                                        onMove(0f, 0f)
                                    }
                                } else {
                                    currentChange.consume()
                                    val delta = currentChange.position - center
                                    val dist = hypot(delta.x, delta.y)
                                    val clamped = if (dist > maxRadius && dist > 0f) {
                                        delta * (maxRadius / dist)
                                    } else {
                                        delta
                                    }
                                    val nx = (clamped.x / maxRadius).coerceIn(-1f, 1f)
                                    val ny = (clamped.y / maxRadius).coerceIn(-1f, 1f)
                                    knobNormalized = Offset(nx, ny)
                                    onMove(nx, ny)
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val deadZoneRadius = radius * 0.72f * (deadZonePercent.coerceIn(0, 45) / 100f)
            val active = activePointer != null

            // Outer housing
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ext.controlWell, ext.cardSurface),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
            drawCircle(
                color = if (active) accentColor else ext.neonBorder,
                radius = radius - 1.5.dp.toPx(),
                center = center,
                style = Stroke(width = if (active) 2.5.dp.toPx() else 1.5.dp.toPx())
            )

            // Dead-zone guide circle
            if (deadZonePercent > 0) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.25f),
                    radius = deadZoneRadius,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Movable thumb puck
            val maxTravel = radius * 0.54f
            val puckCenter = Offset(
                x = center.x + knobNormalized.x * maxTravel,
                y = center.y + knobNormalized.y * maxTravel
            )
            val puckRadius = radius * 0.38f

            if (active) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.24f),
                    radius = puckRadius * 1.28f,
                    center = puckCenter
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.92f), ext.cardSurface),
                    center = puckCenter,
                    radius = puckRadius
                ),
                radius = puckRadius,
                center = puckCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = puckRadius,
                center = puckCenter,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
        if (activePointer == null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
fun DpadControl(
    sizeDp: Dp,
    accentColor: Color,
    opacity: Float,
    hapticsEnabled: Boolean,
    onDirectionChanged: (DpadDirection) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val ext = LocalPlayTogetherColors.current
    val haptics = LocalHapticFeedback.current
    var currentDir by remember { mutableStateOf(DpadDirection.NEUTRAL) }
    var activePointer by remember { mutableStateOf<PointerId?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            onDirectionChanged(DpadDirection.NEUTRAL)
        }
    }

    Box(
        modifier = modifier
            .size(sizeDp)
            .alpha(opacity.coerceIn(0.35f, 1f))
            .then(
                if (enabled) {
                    Modifier.pointerInput(sizeDp) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val center = Offset(size.width / 2f, size.height / 2f)

                                if (activePointer == null) {
                                    val down = event.changes.firstOrNull { it.pressed }
                                    if (down != null) {
                                        activePointer = down.id
                                    }
                                }

                                val currentChange = activePointer?.let { pid ->
                                    event.changes.firstOrNull { it.id == pid }
                                }

                                if (currentChange == null || !currentChange.pressed) {
                                    if (activePointer != null) {
                                        activePointer = null
                                        if (currentDir != DpadDirection.NEUTRAL) {
                                            currentDir = DpadDirection.NEUTRAL
                                            onDirectionChanged(DpadDirection.NEUTRAL)
                                        }
                                    }
                                } else {
                                    currentChange.consume()
                                    val delta = currentChange.position - center
                                    val dist = hypot(delta.x, delta.y)
                                    val nextDir = if (dist < minOf(size.width, size.height) * 0.12f) {
                                        DpadDirection.NEUTRAL
                                    } else {
                                        angleToDpadDirection(delta.x, delta.y)
                                    }
                                    if (nextDir != currentDir) {
                                        currentDir = nextDir
                                        if (hapticsEnabled && nextDir != DpadDirection.NEUTRAL) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onDirectionChanged(nextDir)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val armThickness = w * 0.34f
            val corner = CornerRadius(10.dp.toPx(), 10.dp.toPx())

            // Vertical bar
            drawRoundRect(
                color = ext.controlWell,
                topLeft = Offset((w - armThickness) / 2f, 2.dp.toPx()),
                size = Size(armThickness, h - 4.dp.toPx()),
                cornerRadius = corner
            )
            // Horizontal bar
            drawRoundRect(
                color = ext.controlWell,
                topLeft = Offset(2.dp.toPx(), (h - armThickness) / 2f),
                size = Size(w - 4.dp.toPx(), armThickness),
                cornerRadius = corner
            )

            // Active arm highlight
            val upActive = currentDir in listOf(DpadDirection.NORTH, DpadDirection.NORTH_EAST, DpadDirection.NORTH_WEST)
            val downActive = currentDir in listOf(DpadDirection.SOUTH, DpadDirection.SOUTH_EAST, DpadDirection.SOUTH_WEST)
            val leftActive = currentDir in listOf(DpadDirection.WEST, DpadDirection.NORTH_WEST, DpadDirection.SOUTH_WEST)
            val rightActive = currentDir in listOf(DpadDirection.EAST, DpadDirection.NORTH_EAST, DpadDirection.SOUTH_EAST)

            if (upActive) {
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.72f),
                    topLeft = Offset((w - armThickness) / 2f, 4.dp.toPx()),
                    size = Size(armThickness, h * 0.34f),
                    cornerRadius = corner
                )
            }
            if (downActive) {
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.72f),
                    topLeft = Offset((w - armThickness) / 2f, h * 0.66f - 4.dp.toPx()),
                    size = Size(armThickness, h * 0.34f),
                    cornerRadius = corner
                )
            }
            if (leftActive) {
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.72f),
                    topLeft = Offset(4.dp.toPx(), (h - armThickness) / 2f),
                    size = Size(w * 0.34f, armThickness),
                    cornerRadius = corner
                )
            }
            if (rightActive) {
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.72f),
                    topLeft = Offset(w * 0.66f - 4.dp.toPx(), (h - armThickness) / 2f),
                    size = Size(w * 0.34f, armThickness),
                    cornerRadius = corner
                )
            }

            // Center pivot circle
            drawCircle(
                color = if (currentDir != DpadDirection.NEUTRAL) accentColor else ext.neonBorder,
                radius = armThickness * 0.34f,
                center = Offset(w / 2f, h / 2f),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}

private fun angleToDpadDirection(dx: Float, dy: Float): DpadDirection {
    val deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).let {
        if (it < 0) it + 360.0 else it
    }
    return when {
        deg >= 337.5 || deg < 22.5 -> DpadDirection.EAST
        deg < 67.5 -> DpadDirection.SOUTH_EAST
        deg < 112.5 -> DpadDirection.SOUTH
        deg < 157.5 -> DpadDirection.SOUTH_WEST
        deg < 202.5 -> DpadDirection.WEST
        deg < 247.5 -> DpadDirection.NORTH_WEST
        deg < 292.5 -> DpadDirection.NORTH
        else -> DpadDirection.NORTH_EAST
    }
}

enum class FaceButtonGlyph {
    TEXT,
    PS_CROSS,
    PS_CIRCLE,
    PS_SQUARE,
    PS_TRIANGLE
}

@Composable
fun GamepadRoundButton(
    label: String,
    sizeDp: Dp,
    accentColor: Color,
    opacity: Float,
    hapticsEnabled: Boolean,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    glyph: FaceButtonGlyph = FaceButtonGlyph.TEXT,
    containerColor: Color? = null
) {
    val ext = LocalPlayTogetherColors.current
    val haptics = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (isPressed) onPressedChange(false)
        }
    }

    val glyphColor = if (isPressed) Color.White else accentColor
    val bgColor = if (isPressed) {
        accentColor.copy(alpha = 0.45f)
    } else {
        containerColor ?: ext.controlWell
    }

    Surface(
        modifier = modifier
            .then(if (enabled) Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp) else Modifier)
            .size(sizeDp)
            .scale(if (isPressed) 0.91f else 1.0f)
            .alpha(opacity.coerceIn(0.35f, 1f))
            .then(
                if (enabled) {
                    Modifier.pointerInput(label, glyph) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val down = event.changes.any { it.pressed }
                                event.changes.forEach { if (it.pressed) it.consume() }
                                if (down != isPressed) {
                                    isPressed = down
                                    if (down && hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    onPressedChange(down)
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            ),
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(if (isPressed) 2.5.dp else 1.5.dp, accentColor.copy(alpha = if (isPressed) 1f else 0.78f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (glyph == FaceButtonGlyph.TEXT) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = glyphColor
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize().padding(sizeDp * 0.24f)) {
                    val strokePx = (size.minDimension * 0.14f).coerceAtLeast(1.5.dp.toPx())
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension * 0.36f
                    when (glyph) {
                        FaceButtonGlyph.PS_CROSS -> {
                            drawLine(
                                color = glyphColor,
                                start = Offset(cx - r, cy - r),
                                end = Offset(cx + r, cy + r),
                                strokeWidth = strokePx,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = glyphColor,
                                start = Offset(cx + r, cy - r),
                                end = Offset(cx - r, cy + r),
                                strokeWidth = strokePx,
                                cap = StrokeCap.Round
                            )
                        }
                        FaceButtonGlyph.PS_CIRCLE -> {
                            drawCircle(
                                color = glyphColor,
                                radius = r,
                                center = Offset(cx, cy),
                                style = Stroke(width = strokePx)
                            )
                        }
                        FaceButtonGlyph.PS_SQUARE -> {
                            drawRoundRect(
                                color = glyphColor,
                                topLeft = Offset(cx - r * 0.92f, cy - r * 0.92f),
                                size = Size(r * 1.84f, r * 1.84f),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                                style = Stroke(width = strokePx, join = StrokeJoin.Round)
                            )
                        }
                        FaceButtonGlyph.PS_TRIANGLE -> {
                            val top = Offset(cx, cy - r * 0.95f)
                            val bottomLeft = Offset(cx - r * 0.96f, cy + r * 0.78f)
                            val bottomRight = Offset(cx + r * 0.96f, cy + r * 0.78f)
                            val path = Path().apply {
                                moveTo(top.x, top.y)
                                lineTo(bottomRight.x, bottomRight.y)
                                lineTo(bottomLeft.x, bottomLeft.y)
                                close()
                            }
                            drawPath(
                                path = path,
                                color = glyphColor,
                                style = Stroke(width = strokePx, join = StrokeJoin.Round, cap = StrokeCap.Round)
                            )
                        }
                        FaceButtonGlyph.TEXT -> Unit
                    }
                }
            }
        }
    }
}

@Composable
fun GamepadPillButton(
    label: String,
    widthDp: Dp,
    heightDp: Dp,
    accentColor: Color,
    opacity: Float,
    hapticsEnabled: Boolean,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val ext = LocalPlayTogetherColors.current
    val haptics = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (isPressed) onPressedChange(false)
        }
    }

    Surface(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .width(widthDp)
            .height(heightDp)
            .scale(if (isPressed) 0.94f else 1.0f)
            .alpha(opacity.coerceIn(0.35f, 1f))
            .then(
                if (enabled) {
                    Modifier.pointerInput(label) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val down = event.changes.any { it.pressed }
                                event.changes.forEach { if (it.pressed) it.consume() }
                                if (down != isPressed) {
                                    isPressed = down
                                    if (down && hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onPressedChange(down)
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(14.dp),
        color = if (isPressed) accentColor.copy(alpha = 0.42f) else ext.controlWell,
        border = BorderStroke(if (isPressed) 2.dp else 1.dp, if (isPressed) accentColor else ext.neonBorder)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (isPressed) Color.White else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
