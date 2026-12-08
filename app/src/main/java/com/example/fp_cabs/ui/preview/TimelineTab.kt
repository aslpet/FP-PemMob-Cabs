package com.example.fp_cabs.ui.preview

import com.example.fp_cabs.ui.components.pressScale
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.R
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.ui.components.DayFilterChips
import com.example.fp_cabs.ui.components.staggeredAppear
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.Formatters

@Composable
fun TimelineTab(
    itinerary: Itinerary,
    selectedDay: Int,
    isEditable: Boolean,
    onSelectDay: (Int) -> Unit,
    onEditStop: (ItineraryStop) -> Unit,
    onAddPlaceClick: () -> Unit
) {
    val filteredStops = if (selectedDay == 0) {
        itinerary.stops
    } else {
        itinerary.stops.filter { it.dayNumber == selectedDay }
    }
    val unverifiedCount = filteredStops.count { !it.isGeocodeVerified() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (itinerary.totalDays > 1) {
            item(key = "day_chips") {
                DayFilterChips(
                    totalDays = itinerary.totalDays,
                    selectedDay = selectedDay,
                    onSelectDay = onSelectDay,
                    includeAllOption = true
                )
            }
        }

        // Satu peringatan untuk semua lokasi yang belum ditemukan, bukan diulang di setiap kartu.
        if (unverifiedCount > 0) {
            item(key = "unverified_banner") {
                UnverifiedLocationsBanner(
                    unverifiedCount = unverifiedCount,
                    totalCount = filteredStops.size,
                    isEditable = isEditable
                )
            }
        }

        filteredStops.forEachIndexed { idx, stop ->
            if (idx == 0 || filteredStops[idx - 1].dayNumber != stop.dayNumber) {
                item(key = "day_${stop.dayNumber}") { DayChip(stop.dayNumber) }
            }
            item(key = stop.id) {
                val nextSameDay = filteredStops.getOrNull(idx + 1)?.takeIf { it.dayNumber == stop.dayNumber }
                // Kartu muncul berurutan saat itinerary pertama kali dibuka.
                Box(modifier = Modifier.staggeredAppear(key = "timeline_${stop.id}", index = idx)) {
                    TimelineStopCard(
                        stop = stop,
                        nextStopTravel = nextSameDay,
                        transportMode = itinerary.transportMode,
                        isEditable = isEditable,
                        onClick = { onEditStop(stop) }
                    )
                }
            }
        }

        if (isEditable) {
            item(key = "add_stop_btn") {
                val pressAdd = remember { MutableInteractionSource() }
                OutlinedButton(
                    interactionSource = pressAdd,
                    onClick = onAddPlaceClick,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, LocalCabsColors.current.outlineStrong),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier.pressScale(pressAdd)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                        .height(52.dp)
                ) {
                    Icon(painterResource(R.drawable.ic_plus), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Tambah destinasi", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun UnverifiedLocationsBanner(
    unverifiedCount: Int,
    totalCount: Int,
    isEditable: Boolean
) {
    val cabsColors = LocalCabsColors.current
    val title = if (unverifiedCount == totalCount) {
        "Lokasi belum ditemukan di peta"
    } else {
        "$unverifiedCount dari $totalCount lokasi belum ditemukan di peta"
    }
    val body = buildString {
        append(
            if (unverifiedCount == totalCount) "Posisi dan rutenya masih perkiraan."
            else "Posisi dan rute tempat yang diberi tanda peringatan masih perkiraan."
        )
        if (isEditable) append(" Ketuk destinasinya untuk mengganti tempat.")
    }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = cabsColors.warningContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = cabsColors.warning,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TimelineStopCard(
    stop: ItineraryStop,
    nextStopTravel: ItineraryStop?,
    transportMode: String,
    isEditable: Boolean,
    onClick: () -> Unit
) {
    val cabsColors = LocalCabsColors.current

    // Figma: kolom jam (44 dp) · nomor + garis penghubung · kartu destinasi.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .width(44.dp)
                .padding(top = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stop.startTime.replace(':', '.'),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            if (stop.durationMinutes > 0) {
                Text(
                    text = Formatters.duration(stop.durationMinutes),
                    style = MaterialTheme.typography.labelSmall,
                    color = cabsColors.textMuted,
                    maxLines = 1
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxHeight()
                .padding(top = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stop.order.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
            if (nextStopTravel != null) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .background(cabsColors.outlineStrong, CircleShape)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            val pressCard = remember { MutableInteractionSource() }
            Surface(
                interactionSource = pressCard,
                onClick = onClick,
                enabled = isEditable,
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.pressScale(pressCard).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = stop.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!stop.isGeocodeVerified()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = cabsColors.warning,
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(16.dp)
                                    .semantics { contentDescription = "Lokasi perkiraan" }
                            )
                        }
                    }

                    if (stop.notes.isNotBlank()) {
                        Text(
                            text = stop.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (isEditable) {
                        Text(
                            text = "Ketuk untuk menambah catatan",
                            style = MaterialTheme.typography.bodySmall,
                            color = cabsColors.textMuted
                        )
                    }

                    if (stop.estimatedCost > 0L) {
                        Row(
                            modifier = Modifier.padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_wallet),
                                contentDescription = null,
                                tint = cabsColors.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = Formatters.rupiah(stop.estimatedCost),
                                style = MaterialTheme.typography.labelMedium,
                                color = cabsColors.textMuted
                            )
                        }
                    }
                }
            }

            // Tidak ada di frame Figma, tapi info perjalanan ke tempat berikutnya tetap berguna.
            if (nextStopTravel != null && nextStopTravel.travelDurationFromPrevMin > 0) {
                val parts = listOf(
                    Formatters.transportMode(transportMode),
                    Formatters.duration(nextStopTravel.travelDurationFromPrevMin),
                    Formatters.distance(nextStopTravel.travelDistanceFromPrevM.toDouble())
                ).filter { it.isNotBlank() }
                Text(
                    text = parts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = cabsColors.textMuted,
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                )
            }
        }
    }
}

/** Figma: Chip "Hari N" berwarna primaryContainer di awal tiap hari. */
@Composable
private fun DayChip(day: Int) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.padding(horizontal = 24.dp)
    ) {
        Text(
            text = "Hari $day",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
