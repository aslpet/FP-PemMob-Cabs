package com.example.fp_cabs.ui.preview

import com.example.fp_cabs.ui.components.rememberCountUp
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.R
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.Formatters

/**
 * Ringkasan di atas jadwal & peta (Figma: 03 · Itinerary, "trip summary"): judul, tanggal,
 * kartu statistik, lalu tab Jadwal/Peta. Tetap di tempat saat isi tab digulir.
 */
@Composable
fun TripSummaryHeader(
    itinerary: Itinerary,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Kotak statistik diketuk → tampilkan rinciannya. */
    onStatClick: (SummaryStatKind) -> Unit = {}
) {
    val subtitle = listOf(
        Formatters.dateRange(itinerary.startDate, itinerary.endDate),
        "${itinerary.totalDays.coerceAtLeast(1)} hari",
        "${itinerary.stops.size} tempat"
    ).filter { it.isNotBlank() }.joinToString(" · ")

    val budget = itinerary.totalEstimatedBudget.takeIf { it > 0 }
        ?: itinerary.stops.sumOf { it.estimatedCost }
    val distance = itinerary.totalDistanceMeters.takeIf { it > 0 }
        ?: itinerary.dayRoutes.values.sumOf { it.distanceMeters }
    val transport = Formatters.transportMode(itinerary.transportMode).ifBlank { "–" }

    Column(
        modifier = modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = itinerary.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SummaryStat(
                    iconRes = R.drawable.ic_route,
                    label = "Jarak total",
                    value = if (distance > 0) Formatters.distance(distance.toDouble()) else "–",
                    onClick = { onStatClick(SummaryStatKind.DISTANCE) },
                    modifier = Modifier.weight(1f)
                )
                SummaryStat(
                    iconRes = R.drawable.ic_car,
                    label = "Kendaraan",
                    value = transport,
                    onClick = { onStatClick(SummaryStatKind.TRANSPORT) },
                    modifier = Modifier.weight(1f)
                )
                SummaryStat(
                    iconRes = R.drawable.ic_wallet,
                    label = "Biaya",
                    value = if (budget > 0) Formatters.rupiahCompact(budget) else "–",
                    onClick = { onStatClick(SummaryStatKind.COST) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SegmentedTabs(
            labels = listOf("Jadwal", "Peta"),
            selected = selectedTab,
            onSelect = onSelectTab
        )
    }
}

@Composable
private fun SummaryStat(
    @DrawableRes iconRes: Int,
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val muted = LocalCabsColors.current.textMuted
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClickLabel = "Lihat rincian $label", onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(painterResource(iconRes), contentDescription = null, tint = muted, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            text = rememberCountUp(value),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Tab bersegmen: wadah surfaceVariant, tab aktif berupa kartu surface yang sedikit terangkat. */
@Composable
fun SegmentedTabs(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val isSelected = index == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (isSelected) Modifier.shadow(2.dp, MaterialTheme.shapes.extraSmall) else Modifier
                    )
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .selectable(selected = isSelected, onClick = { onSelect(index) }, role = Role.Tab)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
