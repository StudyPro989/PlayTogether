package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CompatibilityStatus
import com.example.data.model.ConnectionAvailability
import com.example.ui.theme.LocalPlayTogetherColors

@Composable
fun PlayTogetherLogoMark(modifier: Modifier = Modifier) {
    val ext = LocalPlayTogetherColors.current
    Canvas(modifier = modifier.size(44.dp)) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(ext.electricBlue.copy(alpha = 0.28f), ext.neonPurple.copy(alpha = 0.28f))
            ),
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f),
            size = Size(w, h)
        )
        drawRoundRect(
            color = ext.cyan.copy(alpha = 0.65f),
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f),
            style = Stroke(width = 2.dp.toPx()),
            size = Size(w, h)
        )
        // Minimalist controller bridge silhouette
        val padPath = Path().apply {
            moveTo(w * 0.28f, h * 0.42f)
            lineTo(w * 0.72f, h * 0.42f)
            quadraticTo(w * 0.84f, h * 0.42f, w * 0.82f, h * 0.66f)
            quadraticTo(w * 0.78f, h * 0.76f, w * 0.66f, h * 0.64f)
            lineTo(w * 0.34f, h * 0.64f)
            quadraticTo(w * 0.22f, h * 0.76f, w * 0.18f, h * 0.66f)
            quadraticTo(w * 0.16f, h * 0.42f, w * 0.28f, h * 0.42f)
            close()
        }
        drawPath(padPath, color = Color.White.copy(alpha = 0.94f))
        // D-pad & ABXY dots
        drawCircle(ext.electricBlue, radius = w * 0.045f, center = Offset(w * 0.32f, h * 0.53f))
        drawCircle(ext.cyan, radius = w * 0.036f, center = Offset(w * 0.68f, h * 0.49f))
        drawCircle(ext.neonPurple, radius = w * 0.036f, center = Offset(w * 0.63f, h * 0.55f))
        drawCircle(ext.verifiedGreen, radius = w * 0.036f, center = Offset(w * 0.73f, h * 0.55f))
        // Signal arc
        drawArc(
            color = ext.cyan,
            startAngle = 215f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(w * 0.32f, h * 0.16f),
            size = Size(w * 0.36f, h * 0.22f),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun NeonGamingCard(
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalPlayTogetherColors.current
    val borderColor = accentColor?.copy(alpha = if (ext.isHighContrast) 1f else 0.45f) ?: ext.neonBorder
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(MaterialTheme.shapes.large)
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = MaterialTheme.shapes.large,
        color = ext.cardSurface,
        border = BorderStroke(if (ext.isHighContrast) 1.5.dp else 1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            (accentColor ?: ext.electricBlue).copy(alpha = if (ext.isHighContrast) 0.05f else 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(18.dp),
            content = content
        )
    }
}

@Composable
fun AvailabilityBadge(
    availability: ConnectionAvailability,
    modifier: Modifier = Modifier
) {
    val ext = LocalPlayTogetherColors.current
    val (color, dotColor) = when (availability) {
        ConnectionAvailability.CONNECTED -> ext.verifiedGreen to ext.verifiedGreen
        ConnectionAvailability.AVAILABLE -> ext.cyan to ext.cyan
        ConnectionAvailability.CHECKING -> ext.warningAmber to ext.warningAmber
        ConnectionAvailability.UNSUPPORTED -> ext.errorCoral to ext.errorCoral
        ConnectionAvailability.NOT_CONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    StatusPill(label = availability.label, color = color, dotColor = dotColor, modifier = modifier)
}

@Composable
fun CompatibilityStatusBadge(
    status: CompatibilityStatus,
    modifier: Modifier = Modifier
) {
    val ext = LocalPlayTogetherColors.current
    val color = when (status) {
        CompatibilityStatus.SUPPORTED -> ext.verifiedGreen
        CompatibilityStatus.NOT_SUPPORTED -> ext.errorCoral
        CompatibilityStatus.PARTIALLY_SUPPORTED -> ext.warningAmber
        CompatibilityStatus.NEEDS_MANUAL_TESTING -> ext.cyan
        CompatibilityStatus.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    StatusPill(label = status.label, color = color, dotColor = color, modifier = modifier)
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    dotColor: Color = color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PlayerSlotSelector(
    selectedSlot: Int,
    onSelectSlot: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalPlayTogetherColors.current
    val slotColors = listOf(
        1 to ext.electricBlue,
        2 to ext.neonPurple,
        3 to ext.cyan,
        4 to ext.warningAmber
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        slotColors.forEach { (slot, color) ->
            val selected = slot == selectedSlot
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("player_slot_$slot")
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onSelectSlot(slot) },
                shape = MaterialTheme.shapes.small,
                color = if (selected) color.copy(alpha = 0.22f) else ext.controlWell,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) color else ext.neonBorder
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Player $slot",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun TvPairingDiagram(modifier: Modifier = Modifier) {
    val ext = LocalPlayTogetherColors.current
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(ext.controlWell)
    ) {
        val w = size.width
        val h = size.height

        // Left: Phone
        val phoneW = w * 0.14f
        val phoneH = h * 0.62f
        val phoneX = w * 0.14f
        val phoneY = (h - phoneH) / 2f
        drawRoundRect(
            color = ext.electricBlue.copy(alpha = 0.22f),
            topLeft = Offset(phoneX, phoneY),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
        drawRoundRect(
            color = ext.cyan,
            topLeft = Offset(phoneX, phoneY),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )

        // Center: Signal waves
        for (i in 1..3) {
            drawArc(
                color = ext.cyan.copy(alpha = 0.35f + i * 0.2f),
                startAngle = -35f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(w * 0.33f + i * 16.dp.toPx(), h * 0.24f),
                size = Size(32.dp.toPx(), h * 0.52f),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Right: Android TV screen
        val tvW = w * 0.30f
        val tvH = h * 0.64f
        val tvX = w * 0.58f
        val tvY = h * 0.14f
        drawRoundRect(
            color = ext.neonPurple.copy(alpha = 0.18f),
            topLeft = Offset(tvX, tvY),
            size = Size(tvW, tvH),
            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
        )
        drawRoundRect(
            color = ext.neonPurple,
            topLeft = Offset(tvX, tvY),
            size = Size(tvW, tvH),
            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )
        // TV stand
        drawLine(
            color = ext.neonPurple,
            start = Offset(tvX + tvW * 0.35f, tvY + tvH + 6.dp.toPx()),
            end = Offset(tvX + tvW * 0.65f, tvY + tvH + 6.dp.toPx()),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Gamepad badge inside TV
        drawCircle(
            color = ext.verifiedGreen,
            radius = 7.dp.toPx(),
            center = Offset(tvX + tvW * 0.5f, tvY + tvH * 0.5f)
        )
    }
}

@Composable
fun SectionHeader(title: String, subtitle: String? = null) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
