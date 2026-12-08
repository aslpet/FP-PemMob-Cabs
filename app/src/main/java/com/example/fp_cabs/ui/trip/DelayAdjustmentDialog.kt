package com.example.fp_cabs.ui.trip

import com.example.fp_cabs.ui.components.pressScale
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.R
import com.example.fp_cabs.model.ReplanSuggestion
import com.example.fp_cabs.ui.components.CabsDialog
import com.example.fp_cabs.ui.components.CabsOutlinedButton
import com.example.fp_cabs.ui.components.CabsPrimaryButton
import com.example.fp_cabs.ui.components.DialogIconBadge
import com.example.fp_cabs.ui.components.rememberCabsHaptics
import com.example.fp_cabs.ui.theme.LocalCabsColors

/** Figma: Active Trip · Delay — tiga pilihan saat terlambat dari jadwal. */
@Composable
fun DelayAdjustmentDialog(
    delayMinutes: Int,
    stopName: String?,
    onShiftSchedule: () -> Unit,
    onRequestAiReplan: () -> Unit,
    onSkipStop: () -> Unit,
    onDismiss: () -> Unit
) {
    val cabsColors = LocalCabsColors.current

    CabsDialog(onDismissRequest = onDismiss, spacing = 12.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Sesuaikan Jadwal",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = buildString {
                    append("Kamu terlambat $delayMinutes menit dari jadwal")
                    if (!stopName.isNullOrBlank()) append(" di $stopName")
                    append('.')
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OptionCard(
            iconRes = R.drawable.ic_route,
            title = "Geser Jadwal & Re-route",
            subtitle = "Tetap menuju tempat ini, geser jam sisa destinasi hari ini.",
            onClick = onShiftSchedule
        )
        OptionCard(
            iconRes = R.drawable.ic_skip,
            title = "Lewati Tempat Ini (Skip)",
            subtitle = "Tandai terlewat dan langsung arahkan ke tujuan berikutnya.",
            onClick = onSkipStop
        )
        OptionCard(
            iconRes = R.drawable.ic_spark,
            title = "Minta AI Sesuaikan (Gemini Re-plan)",
            subtitle = "AI menyarankan penyesuaian durasi, urutan, atau alternatif terdekat.",
            containerColor = cabsColors.aiContainer,
            contentColor = cabsColors.onAiContainer,
            iconContainerColor = MaterialTheme.colorScheme.surface,
            iconTint = cabsColors.aiAccent,
            border = null,
            onClick = onRequestAiReplan
        )

        TextButton(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 4.dp)
        ) {
            Text(
                text = "Kembali",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OptionCard(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    iconContainerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    border: BorderStroke? = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
) {
    val haptics = rememberCabsHaptics()
    val press = remember { MutableInteractionSource() }
    Surface(
        interactionSource = press,
        onClick = {
            haptics.tick()
            onClick()
        },
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = border,
        modifier = Modifier.pressScale(press).fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(iconContainerColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (border == null) contentColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Saran jadwal baru dari AI; gaya mengikuti dialog Active Trip lain (tidak ada frame Figma khusus). */
@Composable
fun AiReplanPreviewDialog(
    suggestion: ReplanSuggestion,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    val cabsColors = LocalCabsColors.current
    CabsDialog(onDismissRequest = onDismiss) {
        DialogIconBadge(
            iconRes = R.drawable.ic_spark,
            containerColor = cabsColors.aiContainer,
            iconTint = cabsColors.aiAccent,
            iconSize = 28.dp
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Saran Penyesuaian AI",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = suggestion.reasonSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            suggestion.adjustedStops.forEach { stop ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${stop.startTime.replace(':', '.')}–${stop.endTime.replace(':', '.')}",
                        style = MaterialTheme.typography.labelMedium,
                        color = cabsColors.textMuted
                    )
                    Text(
                        text = stop.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        Column(
            modifier = Modifier.padding(top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CabsPrimaryButton(text = "Terapkan", onClick = onApply)
            CabsOutlinedButton(text = "Batal", onClick = onDismiss)
        }
    }
}
