package com.example.fp_cabs.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.model.StopStatus
import com.example.fp_cabs.ui.theme.LocalCabsColors

@Composable
fun CompactTimeline(
    stops: List<ItineraryStop>,
    showNotesPreview: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        stops.forEachIndexed { index, stop ->
            CompactTimelineRow(
                stop = stop,
                isLast = index == stops.lastIndex,
                showNotesPreview = showNotesPreview
            )
        }
    }
}

@Composable
private fun CompactTimelineRow(
    stop: ItineraryStop,
    isLast: Boolean,
    showNotesPreview: Boolean
) {
    val cabsColors = LocalCabsColors.current
    val status = stop.status
    val isActive = status == StopStatus.ACTIVE
    val isDone = status == StopStatus.DONE
    val isSkipped = status == StopStatus.SKIPPED

    val pulseTransition = rememberInfiniteTransition(label = "active_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        // Left timeline indicator column
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(32.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(24.dp)
            ) {
                when {
                    isDone -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(20.dp)
                                .background(cabsColors.success, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selesai",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    isActive -> {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .alpha(pulseAlpha)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        )
                    }
                    isSkipped -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(20.dp)
                                .background(cabsColors.warningContainer, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dilewati",
                                tint = cabsColors.warning,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .border(2.dp, cabsColors.outlineStrong, CircleShape)
                        )
                    }
                }
            }

            if (!isLast) {
                val lineColor = if (isDone) cabsColors.success else cabsColors.outlineStrong
                val dashed = !isDone
                Canvas(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .padding(vertical = 2.dp)
                ) {
                    drawLine(
                        color = lineColor,
                        start = Offset(size.width / 2f, 0f),
                        end = Offset(size.width / 2f, size.height),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) else null
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Right content card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface,
            border = if (isActive) BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 4.dp else 10.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stop.startTime} – ${stop.endTime}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when (status) {
                            StopStatus.ACTIVE -> "AKTIF"
                            StopStatus.DONE -> "SELESAI"
                            StopStatus.SKIPPED -> "DILEWATI"
                            else -> stop.category
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when (status) {
                            StopStatus.ACTIVE -> MaterialTheme.colorScheme.primary
                            StopStatus.DONE -> cabsColors.success
                            StopStatus.SKIPPED -> cabsColors.warning
                            else -> cabsColors.textMuted
                        }
                    )
                }

                Text(
                    text = stop.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isSkipped) cabsColors.textMuted else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (isSkipped) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (showNotesPreview && stop.notes.isNotBlank()) {
                    Text(
                        text = stop.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
