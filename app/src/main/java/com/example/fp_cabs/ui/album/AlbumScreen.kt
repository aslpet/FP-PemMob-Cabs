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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp
import kotlin.math.abs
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
    // Perjalanan yang sedang berjalan disorot sendiri di paling atas, jadi tidak diulang di strip.
    val showOngoing = (filter == AlbumFilter.ALL || filter == AlbumFilter.ONGOING) && ongoing.isNotEmpty()
    val visiblePlans = planned
    val showPlans = filter == AlbumFilter.ALL || filter == AlbumFilter.PLANNED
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

            if (showOngoing) {
                items(ongoing, key = { "ongoing-" + it.id }) { item ->
                    OngoingTripCard(
                        itinerary = item,
                        onResume = { onStartOrResumeTrip(item.id) },
                        onPreview = { onOpenPreview(item.id) },
                        onDelete = { itineraryToDelete = item },
                        modifier = Modifier.animateItem()
                    )
                }
            }

            if (showPlans) item(key = "plans") {
                SectionLabel(
                    text = "Rencana",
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

/** Rotasi & geser tiap lembar foto saat tumpukan terbuka penuh (indeks 0 = paling atas). */
private val StackRotations = listOf(-3f, 6f, -9f)
private val StackShiftX = listOf(0.dp, 22.dp, (-20).dp)
private val StackShiftY = listOf(0.dp, (-10).dp, 8.dp)

/**
 * Carousel kenangan: halaman pertama peta rute, halaman kedua album foto berupa tumpukan lembar foto.
 * Tumpukan itu terbuka (lembar-lembarnya menyebar dan miring) mengikuti jari saat carousel digeser.
 */
@Composable
private fun TripMemorySection(
    itinerary: Itinerary,
    photos: List<TripPhotoEntity>,
    onOpenRecap: () -> Unit,
    onDelete: () -> Unit
) {
    val heroKey = SharedKeys.recapHero(itinerary.id)
    val pageCount = if (photos.isEmpty()) 1 else 2
    val pagerState = rememberPagerState(pageCount = { pageCount })
    val photoTotal = maxOf(itinerary.photoCount, photos.size)

    Column(modifier = Modifier.padding(top = 24.dp)) {
        TripMemoryHeader(itinerary = itinerary, onOpenRecap = onOpenRecap, onDelete = onDelete)
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(start = 24.dp, end = if (pageCount > 1) 56.dp else 24.dp),
            pageSpacing = 12.dp,
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .height(MemoryCardHeight)
        ) { page ->
            // 0 saat halaman ini tepat di posisi, 1 saat sudah tergeser satu halaman penuh.
            val distance = {
                abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
            }
            if (page == 0) {
                MemoryMapPage(
                    itinerary = itinerary,
                    sharedKey = if (photos.isEmpty()) heroKey else null,
                    photoTotal = photoTotal,
                    distance = distance,
                    onClick = onOpenRecap
                )
            } else {
                MemoryPhotoStack(
                    photos = photos,
                    photoTotal = photoTotal,
                    heroKey = heroKey,
                    reveal = { 1f - distance() },
                    onClick = onOpenRecap
                )
            }
        }
        if (pageCount > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .semantics { contentDescription = "Halaman ${pagerState.currentPage + 1} dari $pageCount" },
            ) {
                Spacer(Modifier.weight(1f))
                repeat(pageCount) { i ->
                    val selected = i == pagerState.currentPage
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

/** Peta rute; sedikit mengecil dan meredup saat digeser menjauh, petunjuk jumlah foto ikut memudar. */
@Composable
private fun MemoryMapPage(
    itinerary: Itinerary,
    sharedKey: String?,
    photoTotal: Int,
    distance: () -> Float,
    onClick: () -> Unit
) {
    val press = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val d = distance()
                scaleX = lerp(1f, 0.9f, d)
                scaleY = lerp(1f, 0.9f, d)
                alpha = lerp(1f, 0.55f, d)
            }
            .sharedContainer(sharedKey, MaterialTheme.shapes.large)
            .pressScale(press, pressedScale = 0.97f)
            .clip(MaterialTheme.shapes.large)
            .clickable(
                interactionSource = press,
                indication = LocalIndication.current,
                onClickLabel = "Buka recap",
                onClick = onClick
            )
    ) {
        RouteThumbnail(itinerary = itinerary, modifier = Modifier.fillMaxSize())
        if (photoTotal > 0) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .graphicsLayer {
                        val d = distance()
                        alpha = 1f - d
                        translationX = d * 24.dp.toPx()
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "$photoTotal foto",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * Album foto berupa tumpukan lembar foto bertepi (seperti cetakan). [reveal] 0 → tumpukan rapat
 * dan tegak; 1 → lembar-lembarnya menyebar dan miring, dengan label tempat muncul di lembar teratas.
 */
@Composable
private fun MemoryPhotoStack(
    photos: List<TripPhotoEntity>,
    photoTotal: Int,
    heroKey: String,
    reveal: () -> Float,
    onClick: () -> Unit
) {
    val stack = photos.take(3)
    val press = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .pressScale(press, pressedScale = 0.97f)
            .clickable(
                interactionSource = press,
                indication = null,
                onClickLabel = "Buka recap",
                onClick = onClick
            )
    ) {
        // Lembar paling bawah digambar lebih dulu.
        for (i in stack.indices.reversed()) {
            val photo = stack[i]
            val isTop = i == 0
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (isTop) 8.dp else 4.dp,
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .fillMaxHeight(0.86f)
                    .graphicsLayer {
                        // Melambat di ujung supaya lembar "mendarat" saat halaman berhenti.
                        val r = FastOutSlowInEasing.transform(reveal())
                        rotationZ = StackRotations[i] * r
                        translationX = StackShiftX[i].toPx() * r
                        translationY = StackShiftY[i].toPx() * r
                        val rest = if (isTop) 1f else 0.94f
                        scaleX = lerp(0.9f, rest, r)
                        scaleY = lerp(0.9f, rest, r)
                    }
                    .then(if (isTop) Modifier.sharedContainer(heroKey, MaterialTheme.shapes.medium) else Modifier)
            ) {
                Box(
                    modifier = Modifier
                        .padding(6.dp)
                        .clip(MaterialTheme.shapes.small)
                ) {
                    AsyncImage(
                        model = File(photo.filePath),
                        contentDescription = photo.stopName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isTop) {
                        StackTopLabel(photo = photo, photoTotal = photoTotal, reveal = reveal)
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.StackTopLabel(photo: TripPhotoEntity, photoTotal: Int, reveal: () -> Float) {
    val timeStr = remember(photo.takenAt) {
        SimpleDateFormat("EEE, HH.mm", Locale.forLanguageTag("id")).format(Date(photo.takenAt))
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f),
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(10.dp)
            .graphicsLayer { alpha = reveal() }
    ) {
        Text(
            text = "$photoTotal foto",
            style = MaterialTheme.typography.labelSmall,
            color = OnPhoto,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
    Column(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .graphicsLayer {
                val r = reveal()
                alpha = r
                translationY = (1f - r) * 16.dp.toPx()
            }
            .background(
                Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)))
            )
            .padding(start = 14.dp, end = 14.dp, top = 32.dp, bottom = 14.dp)
    ) {
        Text(
            text = photo.stopName,
            style = MaterialTheme.typography.titleMedium,
            color = OnPhoto,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "Hari ${photo.dayNumber} · $timeStr",
            style = MaterialTheme.typography.bodySmall,
            color = OnPhoto.copy(alpha = 0.85f),
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Perjalanan yang sedang berjalan
// ---------------------------------------------------------------------------------------------

/**
 * Sorotan perjalanan yang sedang berjalan, di paling atas Album: kotak lebar bergambar rute dengan
 * judul di atas gradasi (seperti sampul Rangkuman), titik "live" berdenyut, dan progres tempat.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OngoingTripCard(
    itinerary: Itinerary,
    onResume: () -> Unit,
    onPreview: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val total = itinerary.stops.size
    val resolved = itinerary.stops.count { it.status == StopStatus.DONE || it.status == StopStatus.SKIPPED }
    val target = if (total == 0) 0f else resolved.toFloat() / total
    val progress = remember { Animatable(0f) }
    LaunchedEffect(target) {
        progress.animateTo(target, tween(durationMillis = 900, delayMillis = 250, easing = FastOutSlowInEasing))
    }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow)) }

    val pulse = rememberInfiniteTransition(label = "live_pulse")
    val pulseT by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "live_pulse_t"
    )

    val haptics = LocalHapticFeedback.current
    var menuExpanded by remember { mutableStateOf(false) }
    val press = remember { MutableInteractionSource() }
    val primary = MaterialTheme.colorScheme.primary
    val meta = buildList {
        if (itinerary.totalDays > 1) add("Hari ${itinerary.currentDayNumber} dari ${itinerary.totalDays}")
        if (total > 0) add("$resolved/$total tempat selesai")
    }.joinToString(" · ")

    Box(
        modifier = modifier
            .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 4.dp)
            .graphicsLayer {
                val a = appear.value
                alpha = a.coerceIn(0f, 1f)
                translationY = (1f - a) * 24.dp.toPx()
                scaleX = lerp(0.96f, 1f, a)
                scaleY = lerp(0.96f, 1f, a)
            }
            .pressScale(press, pressedScale = 0.98f)
            .fillMaxWidth()
            .height(200.dp)
            .clip(MaterialTheme.shapes.large)
            .combinedClickable(
                interactionSource = press,
                indication = LocalIndication.current,
                onClickLabel = "Lanjutkan perjalanan",
                onLongClickLabel = "Opsi untuk ${itinerary.title}",
                onClick = onResume,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuExpanded = true
                }
            )
    ) {
        RouteThumbnail(itinerary = itinerary, modifier = Modifier.fillMaxSize())

        // Pil "Sedang berjalan" dengan titik yang berdenyut.
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .drawBehind {
                            drawCircle(
                                color = primary.copy(alpha = 0.45f * (1f - pulseT)),
                                radius = size.minDimension / 2f * (1f + pulseT * 1.4f)
                            )
                            drawCircle(color = primary)
                        }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sedang berjalan",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    // Naik cepat di balik judul, supaya label peta tidak mengganggu teksnya.
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.35f to MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f),
                        1f to MaterialTheme.colorScheme.scrim.copy(alpha = 0.82f)
                    )
                )
                .padding(start = 16.dp, end = 12.dp, top = 40.dp, bottom = 14.dp)
        ) {
            Text(
                text = itinerary.title,
                style = MaterialTheme.typography.headlineSmall,
                color = OnPhoto,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = OnPhoto.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(OnPhoto.copy(alpha = 0.3f))
                            .drawBehind {
                                drawRect(color = OnPhoto, size = size.copy(width = size.width * progress.value))
                            }
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.height(36.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 10.dp, end = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Lanjutkan",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }

        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            DropdownMenuItem(text = { Text("Lihat & ubah") }, onClick = { menuExpanded = false; onPreview() })
            DropdownMenuItem(
                text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
                onClick = { menuExpanded = false; onDelete() }
            )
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
