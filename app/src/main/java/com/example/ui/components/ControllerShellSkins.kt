package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.model.ControlType
import com.example.data.model.ControllerModel
import com.example.data.model.FaceButtonStyle
import com.example.ui.theme.PlayTogetherExtendedColors

data class ModelButtonVisual(
    val label: String,
    val glyph: FaceButtonGlyph,
    val accentColor: Color,
    val containerColor: Color? = null
)

fun resolveFaceButtonVisual(
    type: ControlType,
    model: ControllerModel,
    fallbackAccent: Color,
    ext: PlayTogetherExtendedColors
): ModelButtonVisual = when (model.faceStyle) {
    FaceButtonStyle.PLAYSTATION -> when (type) {
        ControlType.BTN_A -> ModelButtonVisual(
            label = "Cross",
            glyph = FaceButtonGlyph.PS_CROSS,
            accentColor = Color(0xFF38BDF8),
            containerColor = if (model == ControllerModel.PS5_DUALSENSE) Color(0xFF151E2E) else null
        )
        ControlType.BTN_B -> ModelButtonVisual(
            label = "Circle",
            glyph = FaceButtonGlyph.PS_CIRCLE,
            accentColor = Color(0xFFFB7185),
            containerColor = if (model == ControllerModel.PS5_DUALSENSE) Color(0xFF151E2E) else null
        )
        ControlType.BTN_X -> ModelButtonVisual(
            label = "Square",
            glyph = FaceButtonGlyph.PS_SQUARE,
            accentColor = Color(0xFFE879F9),
            containerColor = if (model == ControllerModel.PS5_DUALSENSE) Color(0xFF151E2E) else null
        )
        ControlType.BTN_Y -> ModelButtonVisual(
            label = "Triangle",
            glyph = FaceButtonGlyph.PS_TRIANGLE,
            accentColor = Color(0xFF34D399),
            containerColor = if (model == ControllerModel.PS5_DUALSENSE) Color(0xFF151E2E) else null
        )
        else -> ModelButtonVisual(type.label, FaceButtonGlyph.TEXT, fallbackAccent)
    }

    FaceButtonStyle.RETRO_SNES -> when (type) {
        ControlType.BTN_A -> ModelButtonVisual("A", FaceButtonGlyph.TEXT, Color(0xFFC4B5FD), Color(0xFF5B21B6).copy(alpha = 0.45f))
        ControlType.BTN_B -> ModelButtonVisual("B", FaceButtonGlyph.TEXT, Color(0xFFC4B5FD), Color(0xFF5B21B6).copy(alpha = 0.45f))
        ControlType.BTN_X -> ModelButtonVisual("X", FaceButtonGlyph.TEXT, Color(0xFFEDE9FE), Color(0xFF7C3AED).copy(alpha = 0.35f))
        ControlType.BTN_Y -> ModelButtonVisual("Y", FaceButtonGlyph.TEXT, Color(0xFFEDE9FE), Color(0xFF7C3AED).copy(alpha = 0.35f))
        else -> ModelButtonVisual(type.label, FaceButtonGlyph.TEXT, fallbackAccent)
    }

    FaceButtonStyle.ABXY -> when (model) {
        ControllerModel.XBOX_SERIES -> when (type) {
            ControlType.BTN_A -> ModelButtonVisual("A", FaceButtonGlyph.TEXT, Color(0xFF22C55E))
            ControlType.BTN_B -> ModelButtonVisual("B", FaceButtonGlyph.TEXT, Color(0xFFEF4444))
            ControlType.BTN_X -> ModelButtonVisual("X", FaceButtonGlyph.TEXT, Color(0xFF3B82F6))
            ControlType.BTN_Y -> ModelButtonVisual("Y", FaceButtonGlyph.TEXT, Color(0xFFF59E0B))
            else -> ModelButtonVisual(type.label, FaceButtonGlyph.TEXT, fallbackAccent)
        }
        ControllerModel.SWITCH_PRO -> when (type) {
            ControlType.BTN_A -> ModelButtonVisual("A", FaceButtonGlyph.TEXT, Color(0xFF00C3E3))
            ControlType.BTN_B -> ModelButtonVisual("B", FaceButtonGlyph.TEXT, Color(0xFFFF4554))
            ControlType.BTN_X -> ModelButtonVisual("X", FaceButtonGlyph.TEXT, Color(0xFFE2E8F0))
            ControlType.BTN_Y -> ModelButtonVisual("Y", FaceButtonGlyph.TEXT, Color(0xFF94A3B8))
            else -> ModelButtonVisual(type.label, FaceButtonGlyph.TEXT, fallbackAccent)
        }
        else -> when (type) {
            ControlType.BTN_A -> ModelButtonVisual("A", FaceButtonGlyph.TEXT, ext.verifiedGreen)
            ControlType.BTN_B -> ModelButtonVisual("B", FaceButtonGlyph.TEXT, ext.errorCoral)
            ControlType.BTN_X -> ModelButtonVisual("X", FaceButtonGlyph.TEXT, fallbackAccent)
            ControlType.BTN_Y -> ModelButtonVisual("Y", FaceButtonGlyph.TEXT, ext.warningAmber)
            else -> ModelButtonVisual(type.label, FaceButtonGlyph.TEXT, fallbackAccent)
        }
    }
}

fun stickAccentColorFor(
    isLeft: Boolean,
    model: ControllerModel,
    ext: PlayTogetherExtendedColors
): Color = when (model) {
    ControllerModel.SWITCH_PRO -> if (isLeft) Color(0xFF00C3E3) else Color(0xFFFF4554)
    ControllerModel.PS5_DUALSENSE -> Color(0xFF38BDF8)
    ControllerModel.PS4_DUALSHOCK -> Color(0xFF60A5FA)
    ControllerModel.XBOX_SERIES -> Color(0xFF22C55E)
    ControllerModel.RETRO_SNES -> Color(0xFFA78BFA)
    ControllerModel.PLAYTOGETHER_NEON -> if (isLeft) ext.cyan else ext.neonPurple
}

@Composable
fun ControllerShellBackdrop(
    model: ControllerModel,
    modifier: Modifier = Modifier
) {
    val primary = Color(model.shellPrimaryHex)
    val secondary = Color(model.shellSecondaryHex)
    val accent = Color(model.accentHex)
    val secondaryAccent = Color(model.secondaryAccentHex)

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        // Base ambient glow tuned to console model
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.14f), secondary, Color(0xFF06080F)),
                center = Offset(cx, cy * 0.85f),
                radius = maxOf(w, h) * 0.72f
            )
        )

        // Subtle sculpted controller shell silhouette
        val shellW = w * 0.88f
        val shellH = h * 0.78f
        val shellLeft = (w - shellW) / 2f
        val shellTop = (h - shellH) * 0.62f

        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    primary.copy(alpha = if (model == ControllerModel.PS5_DUALSENSE) 0.17f else 0.30f),
                    secondary.copy(alpha = 0.50f)
                )
            ),
            topLeft = Offset(shellLeft, shellTop),
            size = Size(shellW, shellH),
            cornerRadius = CornerRadius(48.dp.toPx(), 48.dp.toPx())
        )
        drawRoundRect(
            color = accent.copy(alpha = 0.24f),
            topLeft = Offset(shellLeft, shellTop),
            size = Size(shellW, shellH),
            cornerRadius = CornerRadius(48.dp.toPx(), 48.dp.toPx()),
            style = Stroke(width = 1.5.dp.toPx())
        )

        when (model) {
            ControllerModel.PS5_DUALSENSE -> {
                // Iconic DualSense two-tone dark center collar + V lightbar touchpad outline
                val padW = w * 0.28f
                val padH = h * 0.22f
                val padLeft = cx - padW / 2f
                val padTop = h * 0.17f

                val collar = Path().apply {
                    moveTo(padLeft - w * 0.06f, padTop + padH * 0.2f)
                    lineTo(padLeft + padW + w * 0.06f, padTop + padH * 0.2f)
                    lineTo(cx + padW * 0.88f, h * 0.84f)
                    lineTo(cx - padW * 0.88f, h * 0.84f)
                    close()
                }
                drawPath(collar, color = Color(0xFF090D16).copy(alpha = 0.58f))

                drawRoundRect(
                    color = Color(0xFF1E293B).copy(alpha = 0.65f),
                    topLeft = Offset(padLeft, padTop),
                    size = Size(padW, padH),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                )
                // Signature DualSense glowing cyan side strips
                drawLine(
                    color = accent.copy(alpha = 0.78f),
                    start = Offset(padLeft - 4.dp.toPx(), padTop + 4.dp.toPx()),
                    end = Offset(padLeft + 10.dp.toPx(), padTop + padH),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = accent.copy(alpha = 0.78f),
                    start = Offset(padLeft + padW + 4.dp.toPx(), padTop + 4.dp.toPx()),
                    end = Offset(padLeft + padW - 10.dp.toPx(), padTop + padH),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            ControllerModel.PS4_DUALSHOCK -> {
                val barW = w * 0.24f
                val barLeft = cx - barW / 2f
                val barTop = h * 0.16f
                drawRoundRect(
                    color = Color(0xFF0B1220).copy(alpha = 0.7f),
                    topLeft = Offset(barLeft, barTop),
                    size = Size(barW, h * 0.20f),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
                drawLine(
                    color = accent.copy(alpha = 0.85f),
                    start = Offset(barLeft + 12.dp.toPx(), barTop + 3.dp.toPx()),
                    end = Offset(barLeft + barW - 12.dp.toPx(), barTop + 3.dp.toPx()),
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            ControllerModel.XBOX_SERIES -> {
                // Iconic glowing Xbox center ring halo
                drawCircle(
                    color = accent.copy(alpha = 0.28f),
                    radius = minOf(w, h) * 0.085f,
                    center = Offset(cx, h * 0.30f),
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            ControllerModel.SWITCH_PRO -> {
                // Neon Blue left wing & Neon Red right wing edge highlights
                drawLine(
                    color = accent.copy(alpha = 0.55f),
                    start = Offset(shellLeft + 10.dp.toPx(), shellTop + shellH * 0.22f),
                    end = Offset(shellLeft + 10.dp.toPx(), shellTop + shellH * 0.78f),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = secondaryAccent.copy(alpha = 0.55f),
                    start = Offset(shellLeft + shellW - 10.dp.toPx(), shellTop + shellH * 0.22f),
                    end = Offset(shellLeft + shellW - 10.dp.toPx(), shellTop + shellH * 0.78f),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            ControllerModel.RETRO_SNES -> {
                // Classic SNES center oval motif behind ABXY & D-Pad
                drawRoundRect(
                    color = Color(0xFF312E81).copy(alpha = 0.22f),
                    topLeft = Offset(shellLeft + shellW * 0.08f, shellTop + shellH * 0.14f),
                    size = Size(shellW * 0.84f, shellH * 0.72f),
                    cornerRadius = CornerRadius(32.dp.toPx(), 32.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            ControllerModel.PLAYTOGETHER_NEON -> Unit
        }
    }
}
