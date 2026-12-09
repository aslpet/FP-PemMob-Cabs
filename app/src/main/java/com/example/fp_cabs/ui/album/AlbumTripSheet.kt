package com.example.fp_cabs.ui.album

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.model.ItineraryStatus
import com.example.fp_cabs.model.StopStatus
import com.example.fp_cabs.ui.components.CabsBottomSheet
import com.example.fp_cabs.ui.components.CabsOutlinedButton
import com.example.fp_cabs.ui.components.CabsPrimaryButton
import com.example.fp_cabs.ui.components.RouteThumbnail
import com.example.fp_cabs.ui.components.StartCountdown
import com.example.fp_cabs.ui.components.SwipeToConfirm
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.Formatters

/**
 * Popup saat rencana di Album diketuk: peta rute, ringkasan, "Lihat detail", lalu geser untuk mulai
 * (rencana) atau tombol lanjutkan (perjalanan yang sedang berjalan).
 */
@Composable
fun AlbumTripSheet(
    itinerary: Itinerary,
    onViewDetail: () -> Unit,
    onStartOrResume: () -> Unit,
    onDismiss: () -> Unit
) {
    val isInProgress = itinerary.status == ItineraryStatus.IN_PROGRESS
    var counting by remember { mutableStateOf(false) }

    if (counting) {
        StartCountdown(onFinished = onStartOrResume)
        return
    }

    CabsBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            RouteThumbnail(
                itinerary = itinerary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(MaterialTheme.shapes.large)
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = itinerary.title.ifBlank { itinerary.city.orEmpty() },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tripMeta(itinerary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isInProgress) {
                val total = itinerary.stops.size
                val resolved = itinerary.stops.count {
                    it.status == StopStatus.DONE || it.status == StopStatus.SKIPPED
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Sedang berjalan · Hari ${itinerary.currentDayNumber} · $resolved dari $total tempat selesai",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalCabsColors.current.textMuted
                    )
                    LinearProgressIndicator(
                        progress = { if (total == 0) 0f else resolved.toFloat() / total },
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isInProgress) {
                    CabsPrimaryButton(text = "Lanjutkan perjalanan", onClick = onStartOrResume)
                } else {
                    // Mulai tidak bisa dibatalkan (SAVED → IN_PROGRESS), jadi pakai geser, bukan ketuk.
                    SwipeToConfirm(text = "Geser untuk mulai", onConfirm = { counting = true })
                }
                CabsOutlinedButton(text = "Lihat detail", onClick = onViewDetail)
            }
        }
    }
}

/** "13 Des 2026 · 2 hari · 8 tempat · ±Rp300.000". */
private fun tripMeta(itinerary: Itinerary): String = buildList {
    val dates = Formatters.dateRange(itinerary.startDate, itinerary.endDate)
    if (dates.isNotBlank()) add(dates)
    add("${maxOf(1, itinerary.totalDays)} hari")
    add("${itinerary.stops.size} tempat")
    val cost = if (itinerary.totalEstimatedBudget > 0) itinerary.totalEstimatedBudget
    else itinerary.stops.sumOf { it.estimatedCost }
    if (cost > 0) add("±${Formatters.rupiah(cost)}")
}.joinToString(" · ")
