package com.example.fp_cabs.ui.album

import com.example.fp_cabs.ui.components.SkeletonScreen
import com.example.fp_cabs.ui.components.SkeletonBlock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.fp_cabs.R
import com.example.fp_cabs.data.local.TripPhotoEntity
import com.example.fp_cabs.model.AlbumUiState
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.model.StopStatus
import com.example.fp_cabs.ui.components.CompactTimeline
import com.example.fp_cabs.ui.components.DayFilterChips
import com.example.fp_cabs.ui.components.DialogStatTile
import com.example.fp_cabs.ui.components.RouteThumbnail
import com.example.fp_cabs.ui.components.ShareTextSheet
import com.example.fp_cabs.util.ItineraryTextFormatter
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.Formatters
import com.example.fp_cabs.ui.components.sharedContainer
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

/** Figma: 05 · Trip Recap. */
@Composable
fun TripRecapScreen(
    uiState: AlbumUiState,
    /** Kunci shared element sampul; kartu kenangan di Album membesar ke sini. */
    heroSharedKey: String? = null,
    onSelectRecapDay: (Int) -> Unit,
    onDeletePhoto: (TripPhotoEntity) -> Unit,
    onNavigateBack: () -> Unit
) {
    val itinerary = uiState.selectedRecapItinerary
    var viewerInitialIndex by remember { mutableStateOf<Int?>(null) }
    var showShare by remember { mutableStateOf(false) }
    val cabsColors = LocalCabsColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onNavigateBack, modifier = Modifier.size(40.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = "Kembali",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = "Rangkuman perjalanan",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (itinerary != null && !uiState.isLoading) {
                IconButton(onClick = { showShare = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Bagikan rangkuman",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (uiState.isLoading) {
            RecapSkeleton(heroSharedKey)
            return@Column
        }

        if (itinerary == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = uiState.errorMessage ?: "Recap tidak ditemukan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }

        val doneCount = itinerary.stops.count { it.status == StopStatus.DONE }
        val skippedCount = itinerary.stops.count { it.status == StopStatus.SKIPPED }
        val selectedDay = uiState.selectedRecapDay
        val filteredStops = if (selectedDay == 0) itinerary.stops else itinerary.stops.filter { it.dayNumber == selectedDay }
        val filteredPhotos = if (selectedDay == 0) uiState.recapPhotos else uiState.recapPhotos.filter { it.dayNumber == selectedDay }
        val coverPath = uiState.recapPhotos.firstOrNull()?.filePath

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Sampul: foto pertama perjalanan; kalau belum ada foto, gambar rutenya.
            item(key = "hero") {
                RecapHero(itinerary = itinerary, coverPath = coverPath, sharedKey = heroSharedKey)
            }

            item(key = "stats") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DialogStatTile("$doneCount/${itinerary.stops.size}", "Dikunjungi", Modifier.weight(1f))
                        // Jarak yang benar-benar ditempuh (GPS) lebih bermakna; jarak rute jadi cadangan.
                        val traveled = uiState.recapTraveledMeters
                        DialogStatTile(
                            when {
                                traveled > 0 -> Formatters.distance(traveled)
                                itinerary.totalDistanceMeters > 0 -> Formatters.distance(itinerary.totalDistanceMeters.toDouble())
                                else -> "–"
                            },
                            if (traveled > 0) "Ditempuh" else "Jarak rute",
                            Modifier.weight(1f)
                        )
                        DialogStatTile("${itinerary.photoCount}", "Foto", Modifier.weight(1f))
                    }
                    val notes = buildList {
                        if (skippedCount > 0) add("$skippedCount tempat dilewati.")
                        if (uiState.recapTraveledMeters > 0 && itinerary.totalDistanceMeters > 0) {
                            add("Rute yang direncanakan ${Formatters.distance(itinerary.totalDistanceMeters.toDouble())}.")
                        }
                    }
                    if (notes.isNotEmpty()) {
                        Text(
                            text = notes.joinToString(" "),
                            style = MaterialTheme.typography.bodySmall,
                            color = cabsColors.textMuted
                        )
                    }
                }
            }

            if (itinerary.totalDays > 1) {
                item(key = "days") {
                    DayFilterChips(
                        totalDays = itinerary.totalDays,
                        selectedDay = selectedDay,
                        onSelectDay = onSelectRecapDay,
                        includeAllOption = true
                    )
                }
            }

            item(key = "trail") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle("Jejak perjalanan")
                    // Kalau sampul sudah berupa peta rute, peta tidak diulang di sini.
                    if (coverPath != null) {
                        RouteThumbnail(
                            itinerary = itinerary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(170.dp)
                                .clip(MaterialTheme.shapes.large)
                        )
                    }
                    CompactTimeline(stops = filteredStops, showNotesPreview = true)
                }
            }

            item(key = "gallery") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(if (filteredPhotos.isEmpty()) "Galeri foto" else "Galeri foto (${filteredPhotos.size})")
                    if (filteredPhotos.isEmpty()) {
                        val isMultiDeviceMissing = itinerary.photoCount > 0
                        Surface(
                            shape = MaterialTheme.shapes.medium,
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
                    } else {
                        PhotoGrid(photos = filteredPhotos, onOpen = { viewerInitialIndex = it })
                    }
                }
            }
        }

        if (showShare) {
            ShareTextSheet(
                title = "Bagikan rangkuman",
                text = ItineraryTextFormatter.recap(
                    itinerary,
                    maxOf(itinerary.photoCount, uiState.recapPhotos.size),
                    uiState.recapTraveledMeters
                ),
                onDismiss = { showShare = false }
            )
        }

        if (viewerInitialIndex != null && filteredPhotos.isNotEmpty()) {
            PhotoViewerDialog(
                photos = filteredPhotos,
                tripTitle = itinerary.title,
                initialIndex = viewerInitialIndex!!.coerceIn(0, filteredPhotos.lastIndex),
                onDeletePhoto = onDeletePhoto,
                onDismiss = { viewerInitialIndex = null }
            )
        }
    }
}

/** Grid 3 kolom berjarak 6 dp (Figma: gallery grid). Dibuat manual karena berada di dalam LazyColumn. */
@Composable
private fun PhotoGrid(photos: List<TripPhotoEntity>, onOpen: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        photos.chunked(3).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEachIndexed { col, photo ->
                    AsyncImage(
                        model = File(photo.filePath),
                        contentDescription = "${photo.stopName}, Hari ${photo.dayNumber}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClickLabel = "Buka foto") { onOpen(rowIndex * 3 + col) }
                    )
                }
                repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

/** Kerangka Recap: sampul, tiga kotak angka, lalu peta jejak perjalanan. */
@Composable
private fun RecapSkeleton(heroSharedKey: String?) {
    SkeletonScreen {
        Column(
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Memegang kunci sampul juga, supaya kartu dari Album tetap mendarat di tempatnya
            // meskipun data recap belum selesai dimuat.
            SkeletonBlock(
                modifier = Modifier
                    .sharedContainer(heroSharedKey, MaterialTheme.shapes.large)
                    .fillMaxWidth()
                    .height(200.dp),
                shape = MaterialTheme.shapes.large
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) {
                    SkeletonBlock(
                        modifier = Modifier
                            .weight(1f)
                            .height(70.dp),
                        shape = MaterialTheme.shapes.small
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SkeletonBlock(modifier = Modifier.size(width = 140.dp, height = 18.dp))
                SkeletonBlock(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    shape = MaterialTheme.shapes.large
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground
    )
}

/** Foto sampul 200 dp dengan judul & tanggal di atas peredup (Figma: hero photo). */
@Composable
private fun RecapHero(itinerary: Itinerary, coverPath: String?, sharedKey: String?) {
    Box(
        modifier = Modifier
            .sharedContainer(sharedKey, MaterialTheme.shapes.large)
            .fillMaxWidth()
            .height(200.dp)
            .clip(MaterialTheme.shapes.large)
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
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(120.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to Color.Black.copy(alpha = if (coverPath == null) 0.55f else 0.27f),
                        1f to Color.Black.copy(alpha = if (coverPath == null) 0.8f else 0.6f)
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom)
        ) {
            Text(
                text = itinerary.title,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = recapDateLabel(itinerary),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

/** "Sabtu, 13 Desember 2026" untuk trip sehari; "13–14 Des · 2 hari" untuk trip lebih panjang. */
private fun recapDateLabel(itinerary: Itinerary): String {
    if (itinerary.totalDays <= 1) {
        val parsed = runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(itinerary.startDate.orEmpty())
        }.getOrNull()
        if (parsed != null) {
            return SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag("id")).format(parsed)
        }
    }
    return listOf(
        Formatters.dateRange(itinerary.startDate, itinerary.endDate),
        if (itinerary.totalDays > 1) "${itinerary.totalDays} hari" else ""
    ).filter { it.isNotBlank() }.joinToString(" · ")
}
