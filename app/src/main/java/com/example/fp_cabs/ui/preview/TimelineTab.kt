package com.example.fp_cabs.ui.preview

import com.example.fp_cabs.ui.components.staggeredAppear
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.ui.components.DayFilterChips
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.Formatters

private val CardShape = RoundedCornerShape(16.dp)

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
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(key = "summary") {
            TripSummaryHeader(itinerary = itinerary)
        }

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

        item(key = "header") {
            Text(
                text = "${filteredStops.size} destinasi",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp)
            )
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

        itemsIndexed(filteredStops, key = { _, s -> s.id }) { idx, stop ->
            val nextSameDay = filteredStops.getOrNull(idx + 1)?.takeIf { it.dayNumber == stop.dayNumber }
            // Kartu muncul berurutan saat itinerary pertama kali dibuka.
            Box(modifier = Modifier.staggeredAppear(key = "timeline_${stop.id}", index = idx)) {
                TimelineStopCard(
                    stop = stop,
                    nextStopTravel = nextSameDay,
                    transportMode = itinerary.transportMode,
                    isEditable = isEditable,
                    showDayLabel = itinerary.totalDays > 1 && selectedDay == 0,
                    onClick = { onEditStop(stop) }
                )
            }
        }

        if (isEditable) {
            item(key = "add_stop_btn") {
                OutlinedButton(
                    onClick = onAddPlaceClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah destinasi")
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
        shape = RoundedCornerShape(14.dp),
        color = cabsColors.warningContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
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
    showDayLabel: Boolean,
    onClick: () -> Unit
) {
    val cabsColors = LocalCabsColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = 16.dp)
    ) {
        // Nomor urut + garis penghubung
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(32.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = 14.dp)
                    .size(24.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = stop.order.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
            if (nextStopTravel != null) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                        .background(MaterialTheme.colorScheme.outline)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 12.dp)
        ) {
            val cardContent: @Composable () -> Unit = {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showDayLabel) {
                            Pill(
                                text = "Hari ${stop.dayNumber}",
                                container = MaterialTheme.colorScheme.primaryContainer,
                                content = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = "${stop.startTime}–${stop.endTime}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (stop.category.isNotBlank()) {
                            Pill(
                                text = stop.category,
                                container = MaterialTheme.colorScheme.surfaceVariant,
                                content = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = stop.name,
                            style = MaterialTheme.typography.titleMedium,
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
                                    .padding(top = 2.dp)
                                    .size(18.dp)
                                    .semantics { contentDescription = "Lokasi perkiraan" }
                            )
                        }
                    }

                    if (stop.address.isNotBlank()) {
                        Text(
                            text = stop.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = cabsColors.textMuted
                        )
                    }

                    if (stop.notes.isNotBlank()) {
                        Text(
                            text = stop.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (isEditable) {
                        Text(
                            text = "Ketuk untuk menambah catatan",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cabsColors.textMuted
                        )
                    }

                    if (stop.estimatedCost > 0L) {
                        Text(
                            text = "Perkiraan biaya ${Formatters.rupiah(stop.estimatedCost)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = cabsColors.textMuted
                        )
                    }
                }
            }

            // Kartu bisa diketuk untuk diedit; tidak perlu ikon pensil di setiap kartu.
            if (isEditable) {
                Surface(
                    onClick = onClick,
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) { cardContent() }
            } else {
                Surface(
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) { cardContent() }
            }

            if (nextStopTravel != null && nextStopTravel.travelDurationFromPrevMin > 0) {
                val parts = listOf(
                    Formatters.transportMode(transportMode),
                    Formatters.duration(nextStopTravel.travelDurationFromPrevMin),
                    Formatters.distance(nextStopTravel.travelDistanceFromPrevM.toDouble())
                ).filter { it.isNotBlank() }
                Text(
                    text = parts.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = cabsColors.textMuted,
                    modifier = Modifier.padding(start = 4.dp, top = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun Pill(
    text: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color
) {
    Surface(shape = RoundedCornerShape(50), color = container) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
