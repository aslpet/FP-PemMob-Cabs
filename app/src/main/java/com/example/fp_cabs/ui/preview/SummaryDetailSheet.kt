package com.example.fp_cabs.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.ui.components.CabsBottomSheet
import com.example.fp_cabs.ui.components.CategoryIcon
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.ui.theme.dayHue
import com.example.fp_cabs.util.Formatters

/** Kotak ringkasan di atas jadwal yang bisa diketuk untuk melihat rinciannya. */
enum class SummaryStatKind { DISTANCE, TRANSPORT, COST }

/**
 * Rincian dari kotak ringkasan: jarak per hari dan antar-tempat, waktu perjalanan dengan kendaraan
 * yang dipilih, atau biaya per tempat. Dikelompokkan per hari dengan warna hari masing-masing.
 */
@Composable
fun SummaryDetailSheet(
    itinerary: Itinerary,
    kind: SummaryStatKind,
    onDismiss: () -> Unit
) {
    val cabs = LocalCabsColors.current
    val days = itinerary.stops
        .sortedWith(compareBy<ItineraryStop> { it.dayNumber }.thenBy { it.order })
        .groupBy { it.dayNumber }
    val mode = Formatters.transportMode(itinerary.transportMode).ifBlank { "Kendaraan" }

    val totalCost = itinerary.totalEstimatedBudget.takeIf { it > 0 } ?: itinerary.stops.sumOf { it.estimatedCost }
    val totalDistance = itinerary.totalDistanceMeters.takeIf { it > 0 }
        ?: itinerary.dayRoutes.values.sumOf { it.distanceMeters }.takeIf { it > 0 }
        ?: itinerary.stops.sumOf { it.travelDistanceFromPrevM }
    val totalTravelMin = itinerary.stops.sumOf { it.travelDurationFromPrevMin }

    val (title, headline, caption) = when (kind) {
        SummaryStatKind.DISTANCE -> Triple("Jarak total", Formatters.distance(totalDistance.toDouble()), "Jarak tempuh di jalan, per hari dan antar-tempat.")
        SummaryStatKind.TRANSPORT -> Triple(
            "Kendaraan", mode,
            if (totalTravelMin > 0) "Sekitar ${Formatters.duration(totalTravelMin)} di jalan selama perjalanan." else "Waktu tempuh belum dihitung."
        )
        SummaryStatKind.COST -> Triple(
            "Perkiraan biaya", if (totalCost > 0) Formatters.rupiah(totalCost) else "–",
            "Perkiraan per tempat (makan, tiket, belanja). Bensin dan parkir belum termasuk."
        )
    }

    CabsBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = cabs.textMuted)
                Text(headline, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(caption, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            days.forEach { (day, stops) ->
                val hue = dayHue(day)
                val dayRoute = itinerary.dayRoutes[day.toString()]
                val dayTotal = when (kind) {
                    SummaryStatKind.DISTANCE -> Formatters.distance(
                        (dayRoute?.distanceMeters?.takeIf { it > 0 } ?: stops.sumOf { it.travelDistanceFromPrevM }).toDouble()
                    )
                    SummaryStatKind.TRANSPORT -> Formatters.duration(stops.sumOf { it.travelDurationFromPrevMin })
                    SummaryStatKind.COST -> Formatters.rupiah(stops.sumOf { it.estimatedCost })
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(hue.accent, CircleShape)
                        )
                        Text(
                            "Hari $day",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .weight(1f)
                        )
                        Text(dayTotal, style = MaterialTheme.typography.titleSmall, color = hue.accent)
                    }
                    stops.forEachIndexed { i, stop ->
                        when (kind) {
                            SummaryStatKind.COST -> BreakdownRow(
                                leading = { CategoryIcon(stop = stop, size = 28.dp) },
                                label = stop.name,
                                value = if (stop.estimatedCost > 0) Formatters.rupiah(stop.estimatedCost) else "–"
                            )
                            else -> if (i > 0) {
                                val prev = stops[i - 1]
                                val value = if (kind == SummaryStatKind.DISTANCE) {
                                    if (stop.travelDistanceFromPrevM > 0) Formatters.distance(stop.travelDistanceFromPrevM.toDouble()) else "–"
                                } else {
                                    if (stop.travelDurationFromPrevMin > 0) "±" + Formatters.duration(stop.travelDurationFromPrevMin) else "–"
                                }
                                BreakdownRow(
                                    leading = null,
                                    label = "${prev.name} → ${stop.name}",
                                    value = value
                                )
                            }
                        }
                    }
                    if (kind != SummaryStatKind.COST && stops.size < 2) {
                        Text("Hanya satu tempat di hari ini.", style = MaterialTheme.typography.bodySmall, color = cabs.textMuted)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
private fun BreakdownRow(leading: (@Composable () -> Unit)?, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        leading?.invoke()
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
