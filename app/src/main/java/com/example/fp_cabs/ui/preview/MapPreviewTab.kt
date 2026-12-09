package com.example.fp_cabs.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WrongLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.R
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.ui.components.DayFilterChips
import com.example.fp_cabs.ui.components.MapLibreMapView
import com.example.fp_cabs.ui.components.MapRouteLine
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.Formatters

/**
 * Animasi "menggambar" rute di peta Preview. Ganti ke false untuk mematikannya
 * (rute langsung tampil utuh seperti sebelumnya).
 */
private const val ANIMATE_ROUTE_DRAW = true

@Composable
fun MapPreviewTab(
    itinerary: Itinerary,
    selectedMapDay: Int,
    onSelectMapDay: (Int) -> Unit
) {
    val stopsToDisplay = if (selectedMapDay == 0) {
        itinerary.stops
    } else {
        itinerary.stops.filter { it.dayNumber == selectedMapDay }
    }

    val routesToDisplay = if (selectedMapDay == 0) {
        itinerary.dayRoutes.values.map { dr ->
            MapRouteLine(
                dayNumber = dr.dayNumber,
                encodedPolyline = dr.encodedPolyline,
                isActiveSegment = true
            )
        }
    } else {
        val dr = itinerary.dayRoutes[selectedMapDay.toString()]
        if (dr != null) {
            listOf(MapRouteLine(dr.dayNumber, dr.encodedPolyline, true))
        } else {
            emptyList()
        }
    }

    // Stop tanpa koordinat (0,0) tidak digambar di peta; kalau semuanya begitu, peta hanya menampilkan dunia.
    val hasMappableStops = stopsToDisplay.any { it.lat != 0.0 || it.lng != 0.0 }

    // Tinggi chip hari (atas) dan kartu destinasi (bawah), supaya peta membingkai rute di
    // area yang tidak tertutup keduanya.
    val density = LocalDensity.current
    var topOverlayPx by remember { mutableIntStateOf(0) }
    var bottomOverlayPx by remember { mutableIntStateOf(0) }

    Box(modifier = Modifier.fillMaxSize()) {
        MapLibreMapView(
            stops = stopsToDisplay,
            routes = routesToDisplay,
            followUser = false,
            animateRouteDraw = ANIMATE_ROUTE_DRAW,
            contentPadding = with(density) {
                PaddingValues(top = topOverlayPx.toDp(), bottom = bottomOverlayPx.toDp())
            },
            modifier = Modifier.fillMaxSize()
        )

        if (itinerary.totalDays > 1) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .onSizeChanged { topOverlayPx = it.height }
            ) {
                DayFilterChips(
                    totalDays = itinerary.totalDays,
                    selectedDay = selectedMapDay,
                    onSelectDay = onSelectMapDay,
                    includeAllOption = true
                )
            }
        }

        if (!hasMappableStops && stopsToDisplay.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WrongLocation,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "Lokasi belum bisa ditampilkan",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Tempat-tempat di itinerary ini belum ditemukan di peta. Periksa koneksi, lalu buka lagi itinerary ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Figma: kartu satu destinasi di atas peta. Peta belum mendukung ketuk marker, jadi
        // kartu ini yang dipakai untuk menelusuri destinasi satu per satu (ketuk = berikutnya).
        if (stopsToDisplay.isNotEmpty()) {
            var focusIndex by remember(selectedMapDay, stopsToDisplay.size) { mutableIntStateOf(0) }
            val stop = stopsToDisplay[focusIndex.coerceIn(0, stopsToDisplay.lastIndex)]
            val cabsColors = LocalCabsColors.current
            val detail = listOfNotNull(
                stop.startTime.replace(':', '.').takeIf { it.isNotBlank() },
                stop.durationMinutes.takeIf { it > 0 }?.let { Formatters.duration(it) },
                stop.travelDistanceFromPrevM.takeIf { it > 0 }
                    ?.let { Formatters.distance(it.toDouble()) + " dari sebelumnya" }
            ).joinToString(" · ")

            Surface(
                onClick = { focusIndex = (focusIndex + 1) % stopsToDisplay.size },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    // Diukur sebelum padding, jadi jarak 16 dp di bawah kartu ikut terhitung.
                    .onSizeChanged { bottomOverlayPx = it.height }
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stop.order.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stop.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (detail.isNotEmpty()) {
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (stopsToDisplay.size > 1) {
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = "Destinasi berikutnya",
                            tint = cabsColors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
