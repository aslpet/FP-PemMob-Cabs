package com.example.fp_cabs.ui.preview

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.model.GeocodedPlace
import com.example.fp_cabs.model.ItineraryStatus
import com.example.fp_cabs.ui.components.StartTripConfirmDialog
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.model.PreviewUiState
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
    onClearError: () -> Unit
) {
    val itinerary = uiState.itinerary
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()

    var editingStop by remember { mutableStateOf<ItineraryStop?>(null) }
    var showAddPlaceSheet by remember { mutableStateOf(false) }
    var showTitleDialog by remember { mutableStateOf(false) }
    var showStartConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = itinerary?.title ?: "Itinerary",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    if (uiState.isEditable && itinerary != null) {
                        IconButton(onClick = { showTitleDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Ubah judul")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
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
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (uiState.isEditable) {
                            OutlinedButton(
                                onClick = onSaveClick,
                                enabled = !uiState.isSaving && !uiState.isRecalculatingRoute,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Simpan")
                            }
                        }
                        Button(
                            onClick = {
                                // Memulai mengubah status secara permanen, jadi minta konfirmasi dulu.
                                if (itinerary.status == ItineraryStatus.IN_PROGRESS) onStartOrResumeClick()
                                else showStartConfirm = true
                            },
                            enabled = !uiState.isSaving && !uiState.isRecalculatingRoute,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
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
                                        "Mulai perjalanan"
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
                .padding(innerPadding)
        ) {
            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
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

            PrimaryTabRow(selectedTabIndex = pagerState.currentPage) {
                Tab(
                    selected = pagerState.currentPage == 0,
                    onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                    text = { Text("Jadwal") }
                )
                Tab(
                    selected = pagerState.currentPage == 1,
                    onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                    text = { Text("Peta") }
                )
            }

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
                        onEditStop = { editingStop = it },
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

    if (showStartConfirm && itinerary != null) {
        StartTripConfirmDialog(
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
                    shape = RoundedCornerShape(12.dp),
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
