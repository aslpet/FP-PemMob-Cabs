package com.example.fp_cabs.ui.chat

import com.example.fp_cabs.ui.components.popIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.R
import com.example.fp_cabs.domain.ItineraryScheduler
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.ui.theme.Scrim

/** Label yang ditampilkan untuk tiap tahap ItineraryScheduler.Stage, sesuai urutan enum. */
private val StepTitles = listOf(
    "AI menyusun jadwal",
    "Mencari lokasi di peta",
    "Menghitung rute"
)

/**
 * Layar tunggu saat itinerary disusun (Figma: 02 · Planner · Finalize overlay). Prosesnya bisa
 * 20–90 detik, jadi pengguna perlu melihat tahap yang sedang berjalan dan bahwa aplikasi tidak macet.
 *
 * @param stageLabel label tahap dari ChatUiState.finalizingStageLabel (berasal dari Stage.getLabel()).
 */
@Composable
fun FinalizeProgressOverlay(visible: Boolean, stageLabel: String?) {
    if (!visible) return

    val cabsColors = LocalCabsColors.current
    val stages = ItineraryScheduler.Stage.values()
    val currentIndex = stages.indexOfFirst { it.label == stageLabel }.coerceAtLeast(0)
    // Tahap aktif dihitung setengah jalan supaya bar selalu terlihat bergerak.
    val progress by animateFloatAsState(
        targetValue = (currentIndex + 0.75f) / StepTitles.size,
        animationSpec = tween(600),
        label = "finalize_progress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Scrim)
            // Menahan sentuhan supaya chat di belakang tidak bisa diketuk selama proses.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 12.dp,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(cabsColors.aiContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_spark),
                        contentDescription = null,
                        tint = cabsColors.aiAccent,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = "Menyusun itinerary-mu",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                ) {
                    StepTitles.forEachIndexed { index, title ->
                        StepRow(
                            title = title,
                            state = when {
                                index < currentIndex -> StepState.DONE
                                index == currentIndex -> StepState.ACTIVE
                                else -> StepState.PENDING
                            }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                }

                Text(
                    text = "Biasanya 20–60 detik. Jangan tutup aplikasi dulu ya.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cabsColors.textMuted
                )
            }
        }
    }
}

private enum class StepState { DONE, ACTIVE, PENDING }

@Composable
private fun StepRow(title: String, state: StepState) {
    val cabsColors = LocalCabsColors.current
    val badgeColor by animateColorAsState(
        targetValue = when (state) {
            StepState.DONE -> MaterialTheme.colorScheme.primary
            StepState.ACTIVE -> MaterialTheme.colorScheme.primaryContainer
            StepState.PENDING -> MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = tween(350),
        label = "step_badge"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(badgeColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            when (state) {
                StepState.DONE -> Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .size(16.dp)
                        .popIn()
                )
                StepState.ACTIVE -> {
                    val pulse = rememberInfiniteTransition(label = "step_pulse")
                    val scale by pulse.animateFloat(
                        initialValue = 0.8f,
                        targetValue = 1.2f,
                        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
                        label = "step_pulse_scale"
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .graphicsLayer { scaleX = scale; scaleY = scale }
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                }
                StepState.PENDING -> Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(cabsColors.outlineStrong, CircleShape)
                )
            }
        }
        Text(
            text = title,
            style = if (state == StepState.PENDING) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleSmall,
            color = if (state == StepState.PENDING) cabsColors.textMuted else MaterialTheme.colorScheme.onSurface
        )
    }
}
