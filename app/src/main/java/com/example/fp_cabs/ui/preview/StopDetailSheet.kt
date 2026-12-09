package com.example.fp_cabs.ui.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.domain.GeoGeometryUtils
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.ui.components.CabsBottomSheet
import com.example.fp_cabs.ui.components.CabsPrimaryButton
import com.example.fp_cabs.ui.components.CategoryChip
import com.example.fp_cabs.ui.components.PlacePhotoImage
import com.example.fp_cabs.ui.components.rememberPlacePhotoUrl
import com.example.fp_cabs.ui.components.rememberPlacePhotoCredit
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Brush
import com.example.fp_cabs.ui.components.rememberPlaceCategory
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.Formatters

/**
 * Detail satu destinasi saat kartu jadwal diketuk: semua yang tidak muat di kartu ringkas
 * (jam, durasi, biaya, perjalanan dari tempat sebelumnya, alamat, catatan).
 */
@Composable
fun StopDetailSheet(
    stop: ItineraryStop,
    transportMode: String,
    isEditable: Boolean,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val cabs = LocalCabsColors.current
    val category = rememberPlaceCategory(stop)
    val photoUrl = rememberPlacePhotoUrl(stop)
    val photoCredit = rememberPlacePhotoCredit(stop, photoUrl)
    val sheetColor = MaterialTheme.colorScheme.surface
    CabsBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .animateContentSize(tween(350))
        ) {
            // Kepala: foto tempat sebagai latar yang memudar ke warna sheet; nama & kategori di atasnya.
            Box(modifier = Modifier.fillMaxWidth()) {
                if (photoUrl != null) {
                    Box(modifier = Modifier.matchParentSize()) {
                        PlacePhotoImage(url = photoUrl, modifier = Modifier.fillMaxSize())
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        0f to sheetColor.copy(alpha = 0.55f),
                                        0.2f to sheetColor.copy(alpha = 0.05f),
                                        0.5f to sheetColor.copy(alpha = 0.25f),
                                        0.72f to sheetColor.copy(alpha = 0.88f),
                                        1f to sheetColor
                                    )
                                )
                        )
                        if (photoCredit != null) {
                            Text(
                                text = photoCredit,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(start = 24.dp, end = 16.dp, top = 6.dp)
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = if (photoUrl != null) 150.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stop.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    CategoryChip(category = category, placeName = stop.name)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DetailRow(Icons.Rounded.Schedule, "Jadwal", timeRange(stop))
                DetailRow(
                    Icons.Rounded.Payments,
                    "Perkiraan biaya",
                    if (stop.estimatedCost > 0) Formatters.rupiah(stop.estimatedCost) else "Gratis / belum diisi"
                )
                if (stop.travelDistanceFromPrevM > 0) {
                    val travel = listOf(
                        Formatters.transportMode(transportMode),
                        Formatters.distance(stop.travelDistanceFromPrevM.toDouble()),
                        if (stop.travelDurationFromPrevMin > 0) "±" + Formatters.duration(stop.travelDurationFromPrevMin) else ""
                    ).filter { it.isNotBlank() }.joinToString(" · ")
                    DetailRow(Icons.Rounded.Route, "Dari tempat sebelumnya", travel)
                }
                if (stop.address.isNotBlank()) {
                    DetailRow(Icons.Rounded.Place, "Alamat", stop.address)
                }
                if (!stop.isGeocodeVerified()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = cabs.warning, modifier = Modifier.size(20.dp))
                        Text(
                            "Lokasi ini belum ditemukan di peta, jadi posisinya masih perkiraan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cabs.warning
                        )
                    }
                }
            }

            if (stop.notes.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Catatan", style = MaterialTheme.typography.labelMedium, color = cabs.textMuted)
                        Text(stop.notes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            if (isEditable) {
                CabsPrimaryButton(
                    text = "Ubah jam, biaya, atau catatan",
                    onClick = onEdit,
                    leading = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }
            }
        }
    }
}

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String) {
    val cabs = LocalCabsColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = cabs.textMuted, modifier = Modifier
            .padding(top = 2.dp)
            .size(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = cabs.textMuted)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** "08.00–09.00 · 1 jam"; jam selesai dihitung dari durasi (jam selesai tersimpan bisa usang setelah diedit). */
internal fun timeRange(stop: ItineraryStop): String {
    val start = GeoGeometryUtils.parseTimeToMinutes(stop.startTime)
    val saved = if (stop.endTime.isNullOrBlank()) -1 else GeoGeometryUtils.parseTimeToMinutes(stop.endTime)
    val end = when {
        stop.durationMinutes > 0 -> start + stop.durationMinutes
        saved > start -> saved
        else -> -1
    }
    val startText = stop.startTime.replace(':', '.')
    val range = if (end > start) "$startText–${GeoGeometryUtils.formatMinutesToTime(end).replace(':', '.')}" else startText
    return if (stop.durationMinutes > 0) "$range · ${Formatters.duration(stop.durationMinutes)}" else range
}
