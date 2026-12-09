package com.example.fp_cabs.ui.trip

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.R
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.model.StopStatus
import com.example.fp_cabs.ui.components.CabsDialog
import com.example.fp_cabs.ui.components.CabsPrimaryButton
import com.example.fp_cabs.ui.components.DialogIconBadge
import com.example.fp_cabs.ui.components.DialogStatTile
import com.example.fp_cabs.ui.components.rememberCabsHaptics
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.Formatters

/** Figma: Active Trip · Trip completed. */
@Composable
fun TripCompletedDialog(
    itinerary: Itinerary,
    onViewRecap: () -> Unit,
    /** Jarak yang benar-benar ditempuh sepanjang perjalanan (GPS); 0 = pakai jarak rencana. */
    traveledMeters: Double = 0.0
) {
    val cabsColors = LocalCabsColors.current
    val doneCount = itinerary.stops.count { it.status == StopStatus.DONE }
    val distance = when {
        traveledMeters > 0 -> Formatters.distance(traveledMeters)
        itinerary.totalDistanceMeters > 0 -> Formatters.distance(itinerary.totalDistanceMeters.toDouble())
        else -> "–"
    }

    val haptics = rememberCabsHaptics()
    LaunchedEffect(Unit) { haptics.success() }

    // Ikon "meletup" sekali saat dialog muncul.
    val iconScale = remember { Animatable(0.3f) }
    LaunchedEffect(Unit) {
        iconScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }

    CabsDialog(onDismissRequest = {}, dismissible = false) {
        DialogIconBadge(
            iconRes = R.drawable.ic_flag,
            containerColor = cabsColors.successContainer,
            iconTint = cabsColors.success,
            modifier = Modifier.graphicsLayer {
                scaleX = iconScale.value
                scaleY = iconScale.value
            }
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Perjalanan selesai!",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Semua tempat, catatan, dan fotomu dari \"${itinerary.title}\" tersimpan di Album.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DialogStatTile("$doneCount/${itinerary.stops.size}", "Dikunjungi", Modifier.weight(1f))
            DialogStatTile(distance, if (traveledMeters > 0) "Ditempuh" else "Jarak", Modifier.weight(1f))
            DialogStatTile(itinerary.photoCount.toString(), "Foto", Modifier.weight(1f))
        }
        CabsPrimaryButton(text = "Lihat rangkuman", onClick = onViewRecap)
    }
}
