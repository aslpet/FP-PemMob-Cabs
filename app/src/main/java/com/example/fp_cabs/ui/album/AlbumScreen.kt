package com.example.fp_cabs.ui.album

import com.example.fp_cabs.ui.components.SkeletonScreen
import com.example.fp_cabs.ui.components.SkeletonBlock
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.LocalIndication
import com.example.fp_cabs.ui.components.pressScale
import com.example.fp_cabs.ui.components.SharedKeys
import com.example.fp_cabs.ui.components.sharedContainer
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.fp_cabs.R
import com.example.fp_cabs.ui.components.CabsPrimaryButton
import com.example.fp_cabs.data.local.TripPhotoEntity
import com.example.fp_cabs.model.AlbumUiState
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.model.ItineraryStatus
import com.example.fp_cabs.model.StopStatus
import com.example.fp_cabs.ui.components.RouteThumbnail
import com.example.fp_cabs.ui.components.StartTripConfirmDialog
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.Formatters
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Album bergaya jurnal foto: strip "Rencana" (itinerary tersimpan + tile untuk rencana baru),
 * lalu satu carousel foto besar per perjalanan yang sudah selesai. Empty state hanya tampil
 * kalau belum ada itinerary sama sekali.
 */
@Composable
fun AlbumScreen(
    uiState: AlbumUiState,
    onOpenPreview: (String) -> Unit,
    onStartOrResumeTrip: (String) -> Unit,
    onOpenRecap: (String) -> Unit,
    onDeleteItinerary: (String) -> Unit,
    onGoToPlanner: () -> Unit,
    outerPadding: PaddingValues
) {
    var itineraryToDelete by remember { mutableStateOf<Itinerary?>(null) }
    var itineraryToStart by remember { mutableStateOf<Itinerary?>(null) }
    var selectedPlan by remember { mutableStateOf<Itinerary?>(null) }
    var filter by rememberSaveable { mutableStateOf(AlbumFilter.ALL) }

    val saved = uiState.savedItineraries
    val finished = uiState.finishedItineraries
    val ongoing = saved.filter { it.status == ItineraryStatus.IN_PROGRESS }
    val planned = saved.filter { it.status != ItineraryStatus.IN_PROGRESS }
    val visiblePlans = when (filter) {
        AlbumFilter.ALL -> saved
        AlbumFilter.PLANNED -> planned
        AlbumFilter.ONGOING -> ongoing
        AlbumFilter.FINISHED -> emptyList()
    }
    val showPlans = filter != AlbumFilter.FINISHED
    val showMemories = filter == AlbumFilter.ALL || filter == AlbumFilter.FINISHED

    // Galat dari ViewModel (gagal memuat/menghapus).
    val errorMessage = uiState.errorMessage
    var dismissedError by remember(errorMessage) { mutableStateOf(false) }
    val showError = errorMessage != null && !dismissedError

    // Firestore tidak mengirim apa pun saat gagal; jangan biarkan kerangka tampil selamanya.
    var loadingTimedOut by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(8_000)
        loadingTimedOut = true
    }
    val showSkeleton = uiState.isLoading && !loadingTimedOut && saved.isEmpty() && finished.isEmpty()

    if (showSkeleton) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding)
        ) {
            AlbumHeader(summary = null)
            AlbumSkeleton()
        }
    } else if (saved.isEmpty() && finished.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding)
        ) {
            AlbumHeader(summary = null)
            if (showError) AlbumErrorBanner(message = errorMessage!!, onDismiss = { dismissedError = true })
            EmptyAlbumState(onAction = onGoToPlanner)
        }
    } else {
        val photoTotal = finished.sumOf { it.photoCount }
        val summary = buildList {
            add("${saved.size + finished.size} perjalanan")
            if (photoTotal > 0) add("$photoTotal foto")
        }.joinToString(" · ")

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "header") { AlbumHeader(summary = summary) }

            item(key = "filters") {
                AlbumFilterRow(
                    selected = filter,
                    counts = mapOf(
                        AlbumFilter.ALL to saved.size + finished.size,
                        AlbumFilter.PLANNED to planned.size,
                        AlbumFilter.ONGOING to ongoing.size,
                        AlbumFilter.FINISHED to finished.size
                    ),
                    onSelect = { filter = it }
                )
            }

            if (showError) {
                item(key = "error") {
                    AlbumErrorBanner(message = errorMessage!!, onDismiss = { dismissedError = true })
                }
            }

            if (showPlans) item(key = "plans") {
                SectionLabel(
                    text = if (filter == AlbumFilter.ONGOING) "Sedang berjalan" else "Rencana",
                    modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 10.dp)
                )
                PlanStrip(
                    plans = visiblePlans,
                    // Ketuk membuka popup ringkas: lihat detail, atau geser untuk mulai/lanjutkan.
                    onOpen = { item -> selectedPlan = item },
                    onPreview = { onOpenPreview(it.id) },
                    onStart = { item ->
                        // Melanjutkan tidak perlu konfirmasi; memulai tidak bisa dibatalkan.
                        if (item.status == ItineraryStatus.IN_PROGRESS) onStartOrResumeTrip(item.id)
                        else itineraryToStart = item
                    },
                    onDelete = { itineraryToDelete = it },
                    onNewPlan = onGoToPlanner
                )
            }

            if (!showMemories) {
                // Filter Rencana/Berjalan: kenangan disembunyikan.
            } else if (finished.isEmpty()) {
                item(key = "finished-hint") {
                    Text(
                        text = "Foto dari perjalanan yang sudah selesai akan muncul di sini",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalCabsColors.current.textMuted,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 32.dp)
                    )
                }
            } else {
                items(finished, key = { it.id }) { item ->
                    TripMemorySection(
                        itinerary = item,
                        photos = uiState.previewPhotos[item.id].orEmpty(),
                        onOpenRecap = { onOpenRecap(item.id) },
                        onDelete = { itineraryToDelete = item }
                    )
                }
            }
        }
    }

    selectedPlan?.let { plan ->
        AlbumTripSheet(
            itinerary = plan,
            onViewDetail = {
                selectedPlan = null
                onOpenPreview(plan.id)
            },
            onStartOrResume = {
                selectedPlan = null
                onStartOrResumeTrip(plan.id)
            },
            onDismiss = { selectedPlan = null }
        )
    }

    itineraryToStart?.let { target ->
        StartTripConfirmDialog(
            tripTitle = target.title,
            onConfirm = {
                itineraryToStart = null
                onStartOrResumeTrip(target.id)
            },
            onDismiss = { itineraryToStart = null }
        )
    }

    itineraryToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { itineraryToDelete = null },
            title = { Text("Hapus itinerary ini?") },
            text = { Text("\"${target.title}\" dan foto-fotonya di HP ini akan dihapus permanen.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteItinerary(target.id)
                        itineraryToDelete = null
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { itineraryToDelete = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun AlbumHeader(summary: String?) {
    Column(modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 8.dp)) {
        Text(
            text = "Album",
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (summary != null) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = LocalCabsColors.current.textMuted,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

/** Kerangka Album selama daftar perjalanan dimuat: strip rencana + satu bagian kenangan. */
@Composable
private fun AlbumSkeleton() {
    SkeletonScreen {
        Column {
            SkeletonBlock(
                modifier = Modifier
                    .padding(start = 24.dp, top = 12.dp, bottom = 10.dp)
                    .size(width = 72.dp, height = 20.dp)
            )
            Row(
                modifier = Modifier.padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                repeat(3) {
                    SkeletonBlock(
                        modifier = Modifier.size(PlanTileWidth, PlanTileHeight),
                        shape = if (it == 0) MaterialTheme.shapes.small else RectangleShape
                    )
                }
            }
            Row(
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SkeletonBlock(modifier = Modifier.size(36.dp), shape = CircleShape)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkeletonBlock(modifier = Modifier.size(width = 160.dp, height = 16.dp))
                    SkeletonBlock(modifier = Modifier.size(width = 200.dp, height = 12.dp))
                }
            }
            Row(
                modifier = Modifier.padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(2) {
                    SkeletonBlock(
                        modifier = Modifier.size(MemoryCardWidth, MemoryCardHeight),
                        shape = MaterialTheme.shapes.large
                    )
                }
            }
        }
    }
}

enum class AlbumFilter(val label: String) {
    ALL("Semua"),
    PLANNED("Rencana"),
    ONGOING("Berjalan"),
    FINISHED("Selesai")
}

/** Chip filter Semua/Rencana/Berjalan/Selesai; kategori kosong disembunyikan (kecuali yang dipilih). */
@Composable
private fun AlbumFilterRow(
    selected: AlbumFilter,
    counts: Map<AlbumFilter, Int>,
    onSelect: (AlbumFilter) -> Unit
) {
    val options = AlbumFilter.entries.filter { it == AlbumFilter.ALL || it == selected || (counts[it] ?: 0) > 0 }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
    ) {
        items(options, key = { it.name }) { option ->
            val isSelected = option == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(option) },
                label = {
                    Text(
                        text = "${option.label} ${counts[option] ?: 0}",
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
    )
}

// ---------------------------------------------------------------------------------------------
// Strip rencana
// ---------------------------------------------------------------------------------------------

private val PlanTileWidth = 96.dp
private val PlanTileHeight = 136.dp

@Composable
private fun PlanStrip(
    plans: List<Itinerary>,
    onOpen: (Itinerary) -> Unit,
    onPreview: (Itinerary) -> Unit,
    onStart: (Itinerary) -> Unit,
    onDelete: (Itinerary) -> Unit,
    onNewPlan: () -> Unit
) {
    // Tile-tile menempel jadi satu strip: hanya ujung kiri dan kanan yang membulat.
    val startShape = MaterialTheme.shapes.small.copy(topEnd = ZeroCornerSize, bottomEnd = ZeroCornerSize)
    val endShape = MaterialTheme.shapes.large.copy(topStart = ZeroCornerSize, bottomStart = ZeroCornerSize)

    if (plans.isEmpty()) {
        // Tanpa rencana, satu tile "+" sendirian terlihat janggal: ganti dengan ajakan selebar layar.
        val pressNewPlan = remember { MutableInteractionSource() }
        Surface(
            interactionSource = pressNewPlan,
            onClick = onNewPlan,
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.pressScale(pressNewPlan)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .height(72.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Buat rencana baru",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        return
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items(plans.size, key = { plans[it].id }) { index ->
            val plan = plans[index]
            PlanTile(
                itinerary = plan,
                shape = if (index == 0) startShape else RectangleShape,
                onClick = { onOpen(plan) },
                onPreview = { onPreview(plan) },
                onStart = { onStart(plan) },
                onDelete = { onDelete(plan) }
            )
        }
        item(key = "new-plan") {
            val pressNewPlan = remember { MutableInteractionSource() }
            Surface(
                interactionSource = pressNewPlan,
                onClick = onNewPlan,
                shape = endShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.pressScale(pressNewPlan)
                    .width(72.dp)
                    .height(PlanTileHeight)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Rencana baru",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlanTile(
    itinerary: Itinerary,
    shape: Shape,
    onClick: () -> Unit,
    onPreview: () -> Unit,
    onStart: () -> Unit,
    onDelete: () -> Unit
) {
    val isInProgress = itinerary.status == ItineraryStatus.IN_PROGRESS
    val haptics = LocalHapticFeedback.current
    var menuExpanded by remember { mutableStateOf(false) }
    val label = itinerary.title.ifBlank { itinerary.city.orEmpty() }
    val press = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            // Membesar menjadi layar Itinerary saat dibuka (lihat SharedTransitions.kt). Isi tile
            // diukur ulang, bukan diskalakan, supaya labelnya tidak ikut membesar.
            .sharedContainer(SharedKeys.planContainer(itinerary.id), shape)
            .pressScale(press)
            .width(PlanTileWidth)
            .height(PlanTileHeight)
            .clip(shape)
            .combinedClickable(
                interactionSource = press,
                indication = LocalIndication.current,
                onClickLabel = "Buka $label",
                onLongClickLabel = "Opsi untuk $label",
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuExpanded = true
                }
            )
    ) {
        RouteThumbnail(itinerary = itinerary, modifier = Modifier.fillMaxSize())

        if (isInProgress) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            ) {
                Text(
                    text = "Hari ${itinerary.currentDayNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )

        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            DropdownMenuItem(
                text = { Text("Lihat & ubah") },
                onClick = { menuExpanded = false; onPreview() }
            )
            DropdownMenuItem(
                text = { Text(if (isInProgress) "Lanjutkan perjalanan" else "Mulai perjalanan") },
                onClick = { menuExpanded = false; onStart() }
            )
            DropdownMenuItem(
                text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
                onClick = { menuExpanded = false; onDelete() }
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Perjalanan selesai
// ---------------------------------------------------------------------------------------------

private val MemoryCardWidth = 280.dp
private val MemoryCardHeight = 352.dp
private const val NoSourcePhoto = -1L

@Composable
private fun TripMemorySection(
    itinerary: Itinerary,
    photos: List<TripPhotoEntity>,
    onOpenRecap: () -> Unit,
    onDelete: () -> Unit
) {
    // Kartu yang diketuk menjadi sampul Recap. Header dan kartu "Lihat recap" memakai kartu pertama.
    // Disimpan saveable supaya saat Back dari Recap sampul kembali ke kartu yang sama.
    var sourcePhotoId by rememberSaveable(itinerary.id) { mutableLongStateOf(NoSourcePhoto) }
    val heroKey = SharedKeys.recapHero(itinerary.id)
    val openFromFirst = {
        sourcePhotoId = NoSourcePhoto
        onOpenRecap()
    }

    Column(modifier = Modifier.padding(top = 24.dp)) {
        TripMemoryHeader(itinerary = itinerary, onOpenRecap = openFromFirst, onDelete = onDelete)
        Spacer(modifier = Modifier.height(12.dp))
        val listState = rememberLazyListState()
        LazyRow(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.Start),
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Halaman pertama selalu peta rute, lalu foto-foto perjalanan.
            item(key = "route") {
                RouteThumbnail(
                    itinerary = itinerary,
                    modifier = Modifier
                        // Tanpa foto, peta inilah yang menjadi sampul Recap.
                        .sharedContainer(if (photos.isEmpty()) heroKey else null, MaterialTheme.shapes.large)
                        .width(MemoryCardWidth)
                        .height(MemoryCardHeight)
                        .clip(MaterialTheme.shapes.large)
                        .clickable(onClickLabel = "Buka recap", onClick = openFromFirst)
                )
            }
            if (photos.isNotEmpty()) {
                itemsIndexed(photos, key = { _, photo -> photo.id }) { index, photo ->
                    val isSource = photo.id == sourcePhotoId || (sourcePhotoId == NoSourcePhoto && index == 0)
                    MemoryPhotoCard(
                        photo = photo,
                        sharedKey = if (isSource) heroKey else null,
                        onClick = {
                            sourcePhotoId = photo.id
                            onOpenRecap()
                        }
                    )
                }
            }
            item(key = "recap") {
                val pressRecap = remember { MutableInteractionSource() }
                Surface(
                    interactionSource = pressRecap,
                    onClick = openFromFirst,
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.pressScale(pressRecap)
                        .width(120.dp)
                        .height(MemoryCardHeight)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(MaterialTheme.colorScheme.surface, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_chevron_right),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (itinerary.photoCount > photos.size && photos.isNotEmpty()) {
                                "Lihat semua ${itinerary.photoCount} foto"
                            } else {
                                "Lihat recap"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
        // Titik indikator: peta + tiap foto (kartu "Lihat recap" tidak dihitung).
        val pageCount = 1 + photos.size
        if (pageCount > 1) {
            val current by remember(pageCount) {
                derivedStateOf { listState.firstVisibleItemIndex.coerceAtMost(pageCount - 1) }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .semantics { contentDescription = "Kartu ${current + 1} dari $pageCount" },
            ) {
                Spacer(Modifier.weight(1f))
                repeat(pageCount) { i ->
                    val selected = i == current
                    val width by animateDpAsState(if (selected) 18.dp else 6.dp, label = "memory_dot")
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(width)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary else LocalCabsColors.current.outlineStrong,
                                CircleShape
                            )
                    )
                }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TripMemoryHeader(itinerary: Itinerary, onOpenRecap: () -> Unit, onDelete: () -> Unit) {
    var menuExpanded by remember { mutableStateOf(false) }
    val doneCount = itinerary.stops.count { it.status == StopStatus.DONE }
    val meta = listOf(
        Formatters.dateRange(itinerary.startDate, itinerary.endDate),
        if (itinerary.stops.isNotEmpty()) "$doneCount dari ${itinerary.stops.size} tempat" else "",
        if (itinerary.photoCount > 0) "${itinerary.photoCount} foto" else ""
    ).filter { it.isNotBlank() }.joinToString(" · ")

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Buka recap", onClick = onOpenRecap)
            .padding(start = 24.dp, end = 10.dp)
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = initialsOf(itinerary.city?.takeIf { it.isNotBlank() } ?: itinerary.title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = itinerary.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalCabsColors.current.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = "Opsi untuk ${itinerary.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text("Lihat recap") },
                    onClick = { menuExpanded = false; onOpenRecap() }
                )
                DropdownMenuItem(
                    text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
                    onClick = { menuExpanded = false; onDelete() }
                )
            }
        }
    }
}

/** Foto di atas tetap terbaca di tema terang maupun gelap, jadi teksnya selalu putih. */
private val OnPhoto = Color.White

@Composable
private fun MemoryPhotoCard(photo: TripPhotoEntity, sharedKey: String?, onClick: () -> Unit) {
    val timeStr = remember(photo.takenAt) {
        SimpleDateFormat("EEE, HH.mm", Locale.forLanguageTag("id")).format(Date(photo.takenAt))
    }
    val press = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .sharedContainer(sharedKey, MaterialTheme.shapes.large)
            .pressScale(press, pressedScale = 0.97f)
            .width(MemoryCardWidth)
            .height(MemoryCardHeight)
            .clip(MaterialTheme.shapes.large)
            .clickable(
                interactionSource = press,
                indication = LocalIndication.current,
                onClickLabel = "Buka recap",
                onClick = onClick
            )
    ) {
        AsyncImage(
            model = File(photo.filePath),
            contentDescription = photo.stopName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        ) {
            Text(
                text = "Hari ${photo.dayNumber}",
                style = MaterialTheme.typography.labelSmall,
                color = OnPhoto,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        // Peredup halus di bawah supaya nama tempat terbaca di foto yang terang.
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f))
                    )
                )
                .padding(start = 16.dp, end = 16.dp, top = 32.dp, bottom = 16.dp)
        ) {
            Text(
                text = photo.stopName,
                style = MaterialTheme.typography.titleMedium,
                color = OnPhoto,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = timeStr,
                style = MaterialTheme.typography.bodySmall,
                color = OnPhoto.copy(alpha = 0.85f),
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/** "Yogyakarta" → "YO", "Kota Malang" → "KM". */
private fun initialsOf(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(2)
        else -> "${words[0].first()}${words[1].first()}"
    }.uppercase()
}

// ---------------------------------------------------------------------------------------------
// Empty state & galat
// ---------------------------------------------------------------------------------------------

@Composable
private fun EmptyAlbumState(onAction: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp)
            .padding(bottom = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(40.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "Belum ada perjalanan",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Rencana yang kamu simpan dari Planner akan muncul di sini, lengkap dengan rutenya. Foto perjalanan menyusul setelah trip selesai.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        CabsPrimaryButton(
            text = "Rencanakan perjalanan",
            onClick = onAction,
            modifier = Modifier.width(240.dp)
        )
    }
}

@Composable
private fun AlbumErrorBanner(message: String, onDismiss: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 16.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
