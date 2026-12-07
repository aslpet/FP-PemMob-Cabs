package com.example.fp_cabs.ui.trip

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.WrongLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.domain.GeoGeometryUtils
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.model.TripUiState
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.Formatters

/**
 * Panel utama Active Trip yang selalu terlihat: jarak & waktu tempuh dalam angka besar, panah arah
 * ke tujuan, satu tombol utama "Sudah sampai", dan aksi sekunder yang dibuat lebih kalem.
 */
@Composable
fun TripGuidancePanel(
    uiState: TripUiState,
    activeStop: ItineraryStop,
    onManualArrived: () -> Unit,
    onSkipStop: () -> Unit,
    onOpenDelayDialog: () -> Unit
) {
    val userLat = uiState.userLat
    val userLng = uiState.userLng
    val hasGps = userLat != null && userLng != null
    val hasTarget = activeStop.lat != 0.0 || activeStop.lng != 0.0
    val schedule = "Jadwal ${activeStop.startTime}–${activeStop.endTime}"

    // Arah tujuan relatif terhadap arah HP: 0° = lurus di depan.
    val relativeBearing = if (hasGps && hasTarget) {
        GeoGeometryUtils.initialBearingDeg(userLat!!, userLng!!, activeStop.lat, activeStop.lng) - uiState.azimuthDeg
    } else {
        null
    }

    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                if (hasGps) {
                    Text(
                        text = Formatters.distance(uiState.distanceToActiveMeters),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "± ${Formatters.duration(uiState.etaMinutes)} lagi · $schedule",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Mencari sinyal GPS…",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = schedule,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            DirectionArrow(relativeDeg = relativeBearing)
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onManualArrived,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Sudah sampai", style = MaterialTheme.typography.labelLarge)
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SecondaryAction(
                text = "Lewati",
                icon = { Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = onSkipStop,
                modifier = Modifier.weight(1f)
            )
            SecondaryAction(
                text = "Saya telat",
                icon = { Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = onOpenDelayDialog,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SecondaryAction(
    text: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
        modifier = modifier
    ) {
        icon()
        Spacer(modifier = Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Panah yang menunjuk ke tujuan. [relativeDeg] = arah tujuan dikurangi arah HP; null kalau GPS
 * atau koordinat tujuan belum ada.
 */
@Composable
private fun DirectionArrow(relativeDeg: Float?) {
    // Sudut dikumpulkan (tidak di-wrap ke 0–360) supaya animasi tidak memutar jauh saat melewati utara.
    var accumulated by remember { mutableFloatStateOf(relativeDeg ?: 0f) }
    LaunchedEffect(relativeDeg) {
        if (relativeDeg != null) {
            val current = ((accumulated % 360f) + 360f) % 360f
            val target = ((relativeDeg % 360f) + 360f) % 360f
            accumulated += GeoGeometryUtils.shortestAngleDelta(current, target)
        }
    }
    val rotation by animateFloatAsState(
        targetValue = accumulated,
        animationSpec = tween(durationMillis = 300),
        label = "direction_arrow"
    )

    val active = relativeDeg != null
    val description = if (relativeDeg == null) {
        "Arah tujuan belum tersedia"
    } else {
        "Tujuan di " + describeRelativeDirection(relativeDeg)
    }

    Surface(
        shape = CircleShape,
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .size(64.dp)
            .semantics { contentDescription = description }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Navigation,
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else LocalCabsColors.current.textMuted,
                modifier = Modifier
                    .size(34.dp)
                    .rotate(if (active) rotation else 0f)
            )
        }
    }
}

private fun describeRelativeDirection(relativeDeg: Float): String {
    val norm = ((relativeDeg % 360f) + 360f) % 360f
    return when {
        norm < 30f || norm >= 330f -> "depan"
        norm < 150f -> "kanan"
        norm < 210f -> "belakang"
        else -> "kiri"
    }
}

/** Tampilan saat itinerary gagal dimuat, supaya layar tidak kosong tanpa penjelasan. */
@Composable
fun TripLoadError(message: String?, onNavigateBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.WrongLocation,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Perjalanan tidak bisa dibuka",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = message ?: "Coba buka lagi dari halaman Perjalanan.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        OutlinedButton(onClick = onNavigateBack) {
            Text("Kembali", style = MaterialTheme.typography.labelLarge)
        }
    }
}
