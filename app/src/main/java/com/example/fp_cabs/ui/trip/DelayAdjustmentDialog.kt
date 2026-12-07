package com.example.fp_cabs.ui.trip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.fp_cabs.model.ReplanSuggestion
import com.example.fp_cabs.ui.components.rememberCabsHaptics
import com.example.fp_cabs.ui.theme.LocalCabsColors

@Composable
fun DelayAdjustmentDialog(
    delayMinutes: Int,
    onShiftSchedule: () -> Unit,
    onRequestAiReplan: () -> Unit,
    onSkipStop: () -> Unit,
    onDismiss: () -> Unit
) {
    val cabsColors = LocalCabsColors.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = cabsColors.warningContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = cabsColors.warning,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Terlambat ~$delayMinutes menit dari jadwal",
                            style = MaterialTheme.typography.bodySmall,
                            color = cabsColors.warning
                        )
                    }
                }

                Text(
                    text = "Sesuaikan Jadwal",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                OptionCard(
                    icon = Icons.Rounded.Schedule,
                    title = "Geser Jadwal & Re-route",
                    subtitle = "Tetap menuju tempat ini, geser jam sisa destinasi hari ini.",
                    accentColor = MaterialTheme.colorScheme.primary,
                    borderColor = MaterialTheme.colorScheme.outline,
                    onClick = onShiftSchedule
                )

                OptionCard(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Minta AI Sesuaikan (Gemini Re-plan)",
                    subtitle = "AI menyarankan penyesuaian durasi, urutan, atau alternatif terdekat.",
                    accentColor = cabsColors.aiAccent,
                    borderColor = cabsColors.aiAccent.copy(alpha = 0.5f),
                    onClick = onRequestAiReplan
                )

                OptionCard(
                    icon = Icons.Rounded.SkipNext,
                    title = "Lewati Tempat Ini (Skip)",
                    subtitle = "Tandai terlewat dan langsung arahkan ke tujuan berikutnya.",
                    accentColor = cabsColors.warning,
                    borderColor = MaterialTheme.colorScheme.outline,
                    onClick = onSkipStop
                )

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Tutup")
                }
            }
        }
    }
}

@Composable
private fun OptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    val haptics = rememberCabsHaptics()
    Surface(
        onClick = {
            haptics.tick()
            onClick()
        },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AiReplanPreviewDialog(
    suggestion: ReplanSuggestion,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Saran Penyesuaian AI") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = suggestion.reasonSummary,
                    style = MaterialTheme.typography.bodyMedium
                )
                suggestion.adjustedStops.forEach { stop ->
                    Text(
                        text = "• ${stop.startTime}–${stop.endTime}: ${stop.name}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onApply) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
