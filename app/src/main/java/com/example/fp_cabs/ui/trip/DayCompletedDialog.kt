package com.example.fp_cabs.ui.trip

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.R
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.model.StopStatus
import com.example.fp_cabs.ui.components.CabsDialog
import com.example.fp_cabs.ui.components.CabsOutlinedButton
import com.example.fp_cabs.ui.components.DialogIconBadge
import com.example.fp_cabs.ui.components.DialogStatTile
import com.example.fp_cabs.ui.components.SwipeToConfirm
import com.example.fp_cabs.ui.components.rememberCabsHaptics
import com.example.fp_cabs.util.Formatters

/** Figma: Active Trip · Day completed. */
@Composable
fun DayCompletedDialog(
    completedDayNumber: Int,
    itinerary: Itinerary?,
    onRestAndSave: () -> Unit,
    onContinueNextDay: () -> Unit,
    /** Jarak yang benar-benar ditempuh hari ini (GPS); 0 = pakai jarak rencana. */
    traveledMeters: Double = 0.0
) {
    val haptics = rememberCabsHaptics()
    LaunchedEffect(completedDayNumber) { haptics.success() }

    val dayStops = itinerary?.stops.orEmpty().filter { it.dayNumber == completedDayNumber }
    val visited = dayStops.count { it.status == StopStatus.DONE }
    val plannedMeters = dayStops.sumOf { it.travelDistanceFromPrevM }.toDouble()
    val distanceMeters = if (traveledMeters > 0) traveledMeters else plannedMeters
    val nextDay = completedDayNumber + 1

    CabsDialog(onDismissRequest = {}, dismissible = false) {
        DialogIconBadge(
            iconRes = R.drawable.ic_bed,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Hari $completedDayNumber selesai",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Semua destinasi hari ini sudah selesai. Mulai Hari $nextDay sekarang, atau istirahat dulu dan lanjutkan nanti dari Album.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (dayStops.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DialogStatTile("$visited/${dayStops.size}", "Dikunjungi", Modifier.weight(1f))
                DialogStatTile(
                    if (distanceMeters > 0) Formatters.distance(distanceMeters) else "–",
                    if (traveledMeters > 0) "Ditempuh" else "Jarak",
                    Modifier.weight(1f)
                )
                DialogStatTile((itinerary?.photoCount ?: 0).toString(), "Foto", Modifier.weight(1f))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Geser, bukan ketuk: memulai hari baru langsung memandu ke tempat pertama hari itu.
            SwipeToConfirm(text = "Geser untuk mulai Hari $nextDay", onConfirm = onContinueNextDay)
            CabsOutlinedButton(text = "Istirahat dulu, lanjut nanti", onClick = onRestAndSave)
        }
    }
}
