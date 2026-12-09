package com.example.fp_cabs.ui.preview

import androidx.compose.foundation.shape.CircleShape
import com.example.fp_cabs.ui.components.SkeletonScreen
import com.example.fp_cabs.ui.components.SkeletonBlock
import com.example.fp_cabs.ui.components.pressScale
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.R
import com.example.fp_cabs.model.GeocodedPlace
import com.example.fp_cabs.model.ItineraryStatus
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.model.PreviewUiState
import com.example.fp_cabs.ui.components.ShareTextSheet
import com.example.fp_cabs.ui.components.StartTripConfirmDialog
import com.example.fp_cabs.util.ItineraryTextFormatter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Share
import com.example.fp_cabs.ui.theme.LocalCabsColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreviewItineraryScreen(
    uiState: PreviewUiState,
    onNavigateBack: () -> Unit,
    onSelectTimelineDay: (Int) -> Unit,
    onSelectMapDay: (Int) -> Unit,
    onUpdateTitle: (String) -> Unit,
    onUpdateStop: (String, String, Int, Long, String) -> Unit,
    onMoveStop: (String, Int) -> Unit,
    onDeleteStop: (String) -> Unit,
    onSearchPlaces: (String) -> Unit,
    onClearAutocomplete: () -> Unit,
    onAddPlace: (GeocodedPlace, Int) -> Unit,
    onSaveClick: () -> Unit,
    onStartOrResumeClick: () -> Unit,
    onClearError: () -> Unit,
    /** Buka chat AI dengan itinerary ini sebagai bahan; hasilnya jadi rencana baru. null = sembunyikan. */
    onEditWithAi: (() -> Unit)? = null
) {
    val itinerary = uiState.itinerary
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()

    var editingStop by remember { mutableStateOf<ItineraryStop?>(null) }
    var showAddPlaceSheet by remember { mutableStateOf(false) }
    var showTitleDialog by remember { mutableStateOf(false) }
    var showStartConfirm by remember { mutableStateOf(false) }
    var detailStop by remember { mutableStateOf<ItineraryStop?>(null) }
    var statDetail by remember { mutableStateOf<SummaryStatKind?>(null) }
    var showShare by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            // Figma: top bar — tombol kembali, judul pindah ke ringkasan, menu "lainnya" di kanan.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack, modifier = Modifier.size(40.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = "Kembali",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (itinerary != null && onEditWithAi != null) {
                    EditWithAiButton(onClick = onEditWithAi)
                    Spacer(modifier = Modifier.width(4.dp))
                }
                if (itinerary != null) {
                    IconButton(onClick = { showShare = true }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Bagikan sebagai teks",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (uiState.isEditable && itinerary != null) {
                    var menuOpen by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more),
                                contentDescription = "Lainnya",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Ubah judul") },
                                onClick = {
                                    menuOpen = false
                                    showTitleDialog = true
                                }
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (itinerary != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            // Tanpa ini tombol tertimpa garis navigasi gesture Android (edge-to-edge).
                            .navigationBarsPadding()
                            .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Figma menaruh "Tambah destinasi" di sini; "Simpan" dipertahankan karena
                        // itulah satu-satunya cara menyimpan itinerary tanpa langsung memulainya.
                        if (uiState.isEditable) {
                            val pressSave = remember { MutableInteractionSource() }
                            OutlinedButton(
                                interactionSource = pressSave,
                                onClick = onSaveClick,
                                enabled = !uiState.isSaving && !uiState.isRecalculatingRoute,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, LocalCabsColors.current.outlineStrong),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                modifier = Modifier.pressScale(pressSave)
                                    .weight(1f)
                                    .height(52.dp)
                            ) {
                                Text("Simpan", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        val pressStart = remember { MutableInteractionSource() }
                        Button(
                            interactionSource = pressStart,
                            onClick = {
                                // Memulai mengubah status secara permanen, jadi minta konfirmasi dulu.
                                if (itinerary.status == ItineraryStatus.IN_PROGRESS) onStartOrResumeClick()
                                else showStartConfirm = true
                            },
                            enabled = !uiState.isSaving && !uiState.isRecalculatingRoute,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.pressScale(pressStart)
                                .weight(1f)
                                .height(52.dp)
                        ) {
                            if (uiState.isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text(
                                    if (itinerary.status == ItineraryStatus.IN_PROGRESS)
                                        "Lanjutkan perjalanan"
                                    else
                                        "Mulai perjalanan",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            if (uiState.isLoading) {
                ItinerarySkeleton()
                return@Column
            }

            if (itinerary == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = uiState.errorMessage ?: "Itinerary tidak ditemukan.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                return@Column
            }

            TripSummaryHeader(
                itinerary = itinerary,
                selectedTab = pagerState.currentPage,
                onSelectTab = { scope.launch { pagerState.animateScrollToPage(it) } },
                onStatClick = { statDetail = it }
            )

            if (uiState.isRecalculatingRoute) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (uiState.errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = uiState.errorMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onClearError,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) { Text("Tutup") }
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = pagerState.currentPage == 0,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                if (page == 0) {
                    TimelineTab(
                        itinerary = itinerary,
                        selectedDay = uiState.selectedTimelineDay,
                        isEditable = uiState.isEditable,
                        onSelectDay = onSelectTimelineDay,
                        onOpenStop = { detailStop = it },
                        onAddPlaceClick = {
                            onClearAutocomplete()
                            showAddPlaceSheet = true
                        }
                    )
                } else {
                    MapPreviewTab(
                        itinerary = itinerary,
                        selectedMapDay = uiState.selectedMapDay,
                        onSelectMapDay = onSelectMapDay
                    )
                }
            }
        }
    }

    if (editingStop != null && itinerary != null) {
        val target = editingStop!!
        val sameDayStops = itinerary.stops.filter { it.dayNumber == target.dayNumber }.sortedBy { it.order }
        val idxInDay = sameDayStops.indexOfFirst { it.id == target.id }
        EditStopBottomSheet(
            stop = target,
            canMoveUp = idxInDay > 0,
            canMoveDown = idxInDay in 0 until sameDayStops.lastIndex,
            onDismiss = { editingStop = null },
            onSave = { start, dur, cost, notes ->
                onUpdateStop(target.id, start, dur, cost, notes)
            },
            onMoveUp = { onMoveStop(target.id, -1) },
            onMoveDown = { onMoveStop(target.id, +1) },
            onDelete = { onDeleteStop(target.id) }
        )
    }

    if (showAddPlaceSheet && itinerary != null) {
        AddPlaceBottomSheet(
            totalDays = itinerary.totalDays,
            initialDay = if (uiState.selectedTimelineDay > 0) uiState.selectedTimelineDay else 1,
            results = uiState.autocompleteResults,
            isSearching = uiState.isSearchingPlaces,
            onQueryChange = onSearchPlaces,
            onSelectPlace = onAddPlace,
            onDismiss = { showAddPlaceSheet = false }
        )
    }

    detailStop?.let { stop ->
        if (itinerary != null) {
            StopDetailSheet(
                stop = stop,
                transportMode = itinerary.transportMode,
                isEditable = uiState.isEditable,
                onEdit = {
                    detailStop = null
                    editingStop = stop
                },
                onDismiss = { detailStop = null }
            )
        }
    }

    statDetail?.let { kind ->
        if (itinerary != null) {
            SummaryDetailSheet(itinerary = itinerary, kind = kind, onDismiss = { statDetail = null })
        }
    }

    if (showShare && itinerary != null) {
        val text = remember(itinerary) { ItineraryTextFormatter.plan(itinerary) }
        ShareTextSheet(title = itinerary.title, text = text, onDismiss = { showShare = false })
    }

    if (showStartConfirm && itinerary != null) {
        val firstDay = itinerary.stops.filter { it.dayNumber == 1 }.sortedBy { it.order }
        StartTripConfirmDialog(
            subtitle = listOfNotNull(
                if (itinerary.totalDays > 1) "Hari 1 dari ${itinerary.totalDays}" else "Hari 1",
                "${firstDay.size} tempat",
                firstDay.firstOrNull()?.let { "mulai ${it.startTime.replace(':', '.')}" }
            ).joinToString(" · "),
            tripTitle = itinerary.title,
            onConfirm = {
                showStartConfirm = false
                onStartOrResumeClick()
            },
            onDismiss = { showStartConfirm = false }
        )
    }

    if (showTitleDialog && itinerary != null) {
        var titleDraft by remember(itinerary.title) { mutableStateOf(itinerary.title) }
        AlertDialog(
            onDismissRequest = { showTitleDialog = false },
            title = { Text("Ubah judul") },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateTitle(titleDraft)
                        showTitleDialog = false
                    }
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showTitleDialog = false }) { Text("Batal") }
            }
        )
    }
}

/** Pil "Ubah dengan AI" (warna AI) di sebelah menu lainnya. */
@Composable
private fun EditWithAiButton(onClick: () -> Unit) {
    val cabs = LocalCabsColors.current
    val press = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = press,
        shape = CircleShape,
        color = cabs.aiContainer,
        modifier = Modifier.pressScale(press)
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = cabs.aiAccent, modifier = Modifier.size(16.dp))
            Text("Ubah dengan AI", style = MaterialTheme.typography.labelLarge, color = cabs.onAiContainer)
        }
    }
}

/** Kerangka itinerary: judul, kartu ringkasan, tab, lalu tiga baris jadwal. */
@Composable
private fun ItinerarySkeleton() {
    SkeletonScreen {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SkeletonBlock(modifier = Modifier.size(width = 220.dp, height = 24.dp))
            SkeletonBlock(modifier = Modifier.size(width = 180.dp, height = 14.dp))
            SkeletonBlock(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp),
                shape = MaterialTheme.shapes.medium
            )
            SkeletonBlock(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = MaterialTheme.shapes.small
            )
            repeat(3) {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SkeletonBlock(modifier = Modifier.size(width = 40.dp, height = 14.dp))
                    SkeletonBlock(modifier = Modifier.size(24.dp), shape = CircleShape)
                    SkeletonBlock(
                        modifier = Modifier
                            .weight(1f)
                            .height(84.dp),
                        shape = MaterialTheme.shapes.medium
                    )
                }
            }
        }
    }
}
