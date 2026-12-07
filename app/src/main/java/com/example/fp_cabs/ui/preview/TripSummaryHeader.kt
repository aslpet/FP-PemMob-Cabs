package com.example.fp_cabs.ui.preview

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.util.Formatters

/**
 * Ringkasan di atas jadwal: kota, tanggal, lalu biaya, jarak dan kendaraan, supaya pengguna
 * langsung tahu gambaran perjalanannya sebelum membaca daftar destinasi.
 */
@Composable
fun TripSummaryHeader(itinerary: Itinerary, modifier: Modifier = Modifier) {
    val subtitle = listOf(
        itinerary.city.orEmpty(),
        Formatters.dateRange(itinerary.startDate, itinerary.endDate),
        if (itinerary.totalDays > 1) "${itinerary.totalDays} hari" else ""
    ).filter { it.isNotBlank() }.joinToString(" · ")

    val budget = itinerary.totalEstimatedBudget.takeIf { it > 0 }
        ?: itinerary.stops.sumOf { it.estimatedCost }
    val distance = itinerary.totalDistanceMeters.takeIf { it > 0 }
        ?: itinerary.dayRoutes.values.sumOf { it.distanceMeters }
    val transport = Formatters.transportMode(itinerary.transportMode).ifBlank { "–" }

    Column(modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
        if (subtitle.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Place,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .height(IntrinsicSize.Min)
                    .padding(vertical = 12.dp)
            ) {
                SummaryStat(
                    label = "Perkiraan biaya",
                    value = if (budget > 0) Formatters.rupiah(budget) else "–",
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.fillMaxHeight())
                SummaryStat(
                    label = "Jarak total",
                    value = if (distance > 0) Formatters.distance(distance.toDouble()) else "–",
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.fillMaxHeight())
                SummaryStat(
                    label = "Kendaraan",
                    value = transport,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(horizontal = 12.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
