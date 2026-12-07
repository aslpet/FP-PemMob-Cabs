package com.example.fp_cabs.ui.album

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.fp_cabs.data.local.TripPhotoEntity
import com.example.fp_cabs.model.AlbumUiState
import com.example.fp_cabs.model.StopStatus
import com.example.fp_cabs.ui.components.CompactTimeline
import com.example.fp_cabs.ui.components.DayFilterChips
import com.example.fp_cabs.ui.components.RouteThumbnail
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.Formatters
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripRecapScreen(
    uiState: AlbumUiState,
    onSelectRecapDay: (Int) -> Unit,
    onDeletePhoto: (TripPhotoEntity) -> Unit,
    onNavigateBack: () -> Unit
) {
    val itinerary = uiState.selectedRecapItinerary
    var viewerInitialIndex by remember { mutableStateOf<Int?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = itinerary?.title ?: "Rangkuman perjalanan",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        if (itinerary == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(uiState.errorMessage ?: "Recap tidak ditemukan.")
            }
            return@Scaffold
        }

        val doneCount = itinerary.stops.count { it.status == StopStatus.DONE }
        val skippedCount = itinerary.stops.count { it.status == StopStatus.SKIPPED }
        val distanceKm = Formatters.distance(itinerary.totalDistanceMeters.toDouble())

        val filteredStops = if (uiState.selectedRecapDay == 0) {
            itinerary.stops
        } else {
            itinerary.stops.filter { it.dayNumber == uiState.selectedRecapDay }
        }

        val filteredPhotos = if (uiState.selectedRecapDay == 0) {
            uiState.recapPhotos
        } else {
            uiState.recapPhotos.filter { it.dayNumber == uiState.selectedRecapDay }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sampul: foto pertama perjalanan; kalau belum ada foto, gambar rutenya.
            item {
                val coverPath = uiState.recapPhotos.firstOrNull()?.filePath
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (coverPath != null) 200.dp else 140.dp)
                            .clip(RoundedCornerShape(20.dp))
                    ) {
                        if (coverPath != null) {
                            AsyncImage(
                                model = File(coverPath),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            RouteThumbnail(itinerary = itinerary, modifier = Modifier.fillMaxSize())
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = listOf(
                            itinerary.city.orEmpty(),
                            Formatters.dateRange(itinerary.startDate, itinerary.endDate),
                            if (itinerary.totalDays > 1) "${itinerary.totalDays} hari" else ""
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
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
                            RecapMetric(
                                label = "Dikunjungi",
                                value = "$doneCount dari ${itinerary.stops.size}",
                                modifier = Modifier.weight(1f)
                            )
                            VerticalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.fillMaxHeight())
                            RecapMetric(
                                label = "Jarak rute",
                                value = if (itinerary.totalDistanceMeters > 0) distanceKm else "–",
                                modifier = Modifier.weight(1f)
                            )
                            VerticalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.fillMaxHeight())
                            RecapMetric(
                                label = "Foto",
                                value = "${itinerary.photoCount}",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (skippedCount > 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "$skippedCount tempat dilewati.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalCabsColors.current.textMuted
                        )
                    }
                }
            }

            if (itinerary.totalDays > 1) {
                item {
                    DayFilterChips(
                        totalDays = itinerary.totalDays,
                        selectedDay = uiState.selectedRecapDay,
                        onSelectDay = onSelectRecapDay,
                        includeAllOption = true
                    )
                }
            }

            // Chronological log
            item {
                Text(
                    text = "Jejak perjalanan",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                CompactTimeline(stops = filteredStops, showNotesPreview = true)
            }

            // Photo gallery
            item {
                Text(
                    text = if (filteredPhotos.isEmpty()) "Galeri foto" else "Galeri foto (${filteredPhotos.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (filteredPhotos.isEmpty()) {
                item {
                    val isMultiDeviceMissing = itinerary.photoCount > 0
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isMultiDeviceMissing) {
                                    "${itinerary.photoCount} foto perjalanan ini tersimpan di HP yang dipakai untuk memotretnya."
                                } else {
                                    "Tidak ada foto yang diambil di perjalanan ini."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                val rows = filteredPhotos.chunked(2)
                items(rows.size) { rowIndex ->
                    val rowPhotos = rows[rowIndex]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowPhotos.forEach { photo ->
                            val globalIdx = filteredPhotos.indexOf(photo)
                            PhotoGridCard(
                                photo = photo,
                                onClick = { viewerInitialIndex = globalIdx },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowPhotos.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    if (viewerInitialIndex != null && uiState.recapPhotos.isNotEmpty()) {
        val displayedPhotos = if (uiState.selectedRecapDay == 0) {
            uiState.recapPhotos
        } else {
            uiState.recapPhotos.filter { it.dayNumber == uiState.selectedRecapDay }
        }
        if (displayedPhotos.isNotEmpty()) {
            PhotoViewerDialog(
                photos = displayedPhotos,
                initialIndex = viewerInitialIndex!!.coerceIn(0, displayedPhotos.lastIndex),
                onDeletePhoto = onDeletePhoto,
                onDismiss = { viewerInitialIndex = null }
            )
        }
    }
}

@Composable
private fun RecapMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(horizontal = 12.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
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

@Composable
private fun PhotoGridCard(
    photo: TripPhotoEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeStr = remember(photo.takenAt) {
        SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()).format(Date(photo.takenAt))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.clickable { onClick() }
    ) {
        Column {
            AsyncImage(
                model = File(photo.filePath),
                contentDescription = photo.stopName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            )
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = photo.stopName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Hari ${photo.dayNumber} · $timeStr",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
