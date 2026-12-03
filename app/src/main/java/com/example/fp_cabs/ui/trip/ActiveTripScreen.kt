package com.example.fp_cabs.ui.trip

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.fp_cabs.domain.GeoGeometryUtils
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.model.ReplanSuggestion
import com.example.fp_cabs.model.TripEvent
import com.example.fp_cabs.model.TripUiState
import com.example.fp_cabs.ui.components.CompactTimeline
import com.example.fp_cabs.ui.components.LoadingOverlay
import com.example.fp_cabs.ui.components.MapLibreMapView
import com.example.fp_cabs.ui.components.MapRouteLine
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.OneTimeEvent
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveTripScreen(
    uiState: TripUiState,
    tripEvent: OneTimeEvent<TripEvent>?,
    onStartSensors: () -> Unit,
    onStopSensors: () -> Unit,
    onNavigateBack: () -> Unit,
    onOpenCamera: (itineraryId: String, dayNumber: Int, stopId: String?, stopName: String, lat: Double?, lng: Double?) -> Unit,
    onManualArrived: () -> Unit,
    onConfirmStopDone: () -> Unit,
    onSkipStop: () -> Unit,
    onOpenDelayDialog: () -> Unit,
    onShiftSchedule: (Int) -> Unit,
    onRequestAiReplan: () -> Unit,
    onApplyAiReplan: (ReplanSuggestion) -> Unit,
    onRestAndSave: () -> Unit,
    onContinueNextDay: () -> Unit,
    onFinishTripEarly: () -> Unit,
    onNavigateAlbumSaved: () -> Unit,
    onNavigateRecap: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cabsColors = LocalCabsColors.current
    val scaffoldState = rememberBottomSheetScaffoldState()

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) {
            onStartSensors()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    DisposableEffect(lifecycleOwner, hasLocationPermission) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> if (hasLocationPermission) onStartSensors()
                Lifecycle.Event.ON_PAUSE -> onStopSensors()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (hasLocationPermission) {
            onStartSensors()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onStopSensors()
        }
    }

    var arrivalDialogStop by remember { mutableStateOf<ItineraryStop?>(null) }
    var delayDialogMinutes by remember { mutableStateOf<Int?>(null) }
    var aiReplanSuggestion by remember { mutableStateOf<ReplanSuggestion?>(null) }
    var completedDayNumber by remember { mutableStateOf<Int?>(null) }
    var showTripCompleted by remember { mutableStateOf(false) }
    var showEarlyFinishConfirm by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    var followUser by remember { mutableStateOf(true) }
    var compassRotateMap by remember { mutableStateOf(false) }
    var recenterTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(tripEvent) {
        val ev = tripEvent?.getContentIfNotHandled() ?: return@LaunchedEffect
        when (ev.type) {
            TripEvent.Type.SHOW_ARRIVAL_DIALOG -> arrivalDialogStop = ev.stop
            TripEvent.Type.SHOW_DELAY_DIALOG -> delayDialogMinutes = ev.delayMinutes
            TripEvent.Type.SHOW_AI_REPLAN_PREVIEW -> aiReplanSuggestion = ev.replanSuggestion
            TripEvent.Type.SHOW_DAY_COMPLETED_DIALOG -> completedDayNumber = ev.completedDayNumber
            TripEvent.Type.SHOW_TRIP_COMPLETED_DIALOG -> showTripCompleted = true
            TripEvent.Type.NAVIGATE_TO_ALBUM_SAVED -> onNavigateAlbumSaved()
            TripEvent.Type.NAVIGATE_TO_RECAP -> ev.itineraryId?.let(onNavigateRecap)
        }
    }

    val itinerary = uiState.itinerary
    val activeStop = uiState.activeStop

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        sheetPeekHeight = 164.dp,
        sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        sheetContainerColor = MaterialTheme.colorScheme.surface,
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
            ) {
                if (activeStop != null) {
                    Text(
                        text = activeStop.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Jadwal ${activeStop.startTime} – ${activeStop.endTime} · ETA ${uiState.etaMinutes} mnt",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onManualArrived,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1.2f)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sudah Sampai", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onSkipStop,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(0.9f)
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Lewati", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenDelayDialog,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(0.9f)
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Telat", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Timeline Hari Ini",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    CompactTimeline(stops = uiState.activeDayStops)
                }
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (itinerary != null) {
                val routes = listOf(
                    MapRouteLine(
                        dayNumber = itinerary.currentDayNumber,
                        encodedPolyline = uiState.remainingDayRoutePolyline,
                        isActiveSegment = false
                    ),
                    MapRouteLine(
                        dayNumber = itinerary.currentDayNumber,
                        encodedPolyline = uiState.activeRoutePolyline,
                        isActiveSegment = true
                    )
                )

                MapLibreMapView(
                    stops = uiState.activeDayStops,
                    routes = routes,
                    userLat = uiState.userLat,
                    userLng = uiState.userLng,
                    azimuthDeg = uiState.azimuthDeg,
                    followUser = followUser,
                    compassRotateMap = compassRotateMap,
                    cameraRecenterTrigger = recenterTrigger,
                    modifier = Modifier.fillMaxSize()
                )

                // Top Navigation Banner
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onNavigateBack) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                val dayPrefix = if (itinerary.totalDays > 1) "Hari ${itinerary.currentDayNumber} · " else ""
                                Text(
                                    text = "${dayPrefix}Menuju: ${activeStop?.name ?: itinerary.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val distStr = if (uiState.distanceToActiveMeters >= 1000) {
                                    String.format(Locale.US, "%.1f km", uiState.distanceToActiveMeters / 1000.0)
                                } else {
                                    String.format(Locale.US, "%.0f m", uiState.distanceToActiveMeters)
                                }
                                val compassStr = GeoGeometryUtils.formatCardinalDirection(uiState.azimuthDeg)
                                Text(
                                    text = "$distStr · ETA ${uiState.etaMinutes} mnt · $compassStr",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "Menu perjalanan")
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Akhiri Perjalanan", color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            menuExpanded = false
                                            showEarlyFinishConfirm = true
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.isRerouting) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = cabsColors.warningContainer,
                            border = BorderStroke(1.dp, cabsColors.warning),
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = "Menghitung ulang rute...",
                                style = MaterialTheme.typography.labelMedium,
                                color = cabsColors.warning,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    if (!hasLocationPermission) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Izin lokasi GPS dibutuhkan untuk navigasi real-time.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        permissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                ) {
                                    Text("Izinkan")
                                }
                            }
                        }
                    }
                }

                // Floating Right Controls (CameraX & Compass/Recenter)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 184.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    FloatingActionButton(
                        onClick = {
                            onOpenCamera(
                                itinerary.id,
                                itinerary.currentDayNumber,
                                activeStop?.id,
                                activeStop?.name ?: itinerary.title,
                                uiState.userLat,
                                uiState.userLng
                            )
                        },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = "Buka kamera")
                    }

                    SmallFloatingActionButton(
                        onClick = {
                            if (!followUser) {
                                followUser = true
                                recenterTrigger++
                            } else {
                                compassRotateMap = !compassRotateMap
                            }
                        },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = if (compassRotateMap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    ) {
                        Icon(
                            imageVector = if (compassRotateMap) Icons.Rounded.Explore else Icons.Rounded.MyLocation,
                            contentDescription = "Pusatkan peta / kompas"
                        )
                    }
                }
            }

            LoadingOverlay(
                visible = uiState.isAiReplanning,
                message = "Meminta Gemini AI menyusun ulang jadwal..."
            )
        }
    }

    if (arrivalDialogStop != null && itinerary != null) {
        val stop = arrivalDialogStop!!
        ArrivalDialog(
            stop = stop,
            city = itinerary.city,
            photoCountForStop = uiState.activeStopPhotoCount,
            onTakePhotoClick = {
                onOpenCamera(
                    itinerary.id,
                    itinerary.currentDayNumber,
                    stop.id,
                    stop.name,
                    uiState.userLat,
                    uiState.userLng
                )
            },
            onContinueClick = {
                arrivalDialogStop = null
                onConfirmStopDone()
            },
            onDismiss = { arrivalDialogStop = null }
        )
    }

    if (delayDialogMinutes != null) {
        val delay = delayDialogMinutes!!
        DelayAdjustmentDialog(
            delayMinutes = delay,
            onShiftSchedule = {
                delayDialogMinutes = null
                onShiftSchedule(delay)
            },
            onRequestAiReplan = {
                delayDialogMinutes = null
                onRequestAiReplan()
            },
            onSkipStop = {
                delayDialogMinutes = null
                onSkipStop()
            },
            onDismiss = { delayDialogMinutes = null }
        )
    }

    if (aiReplanSuggestion != null) {
        val suggestion = aiReplanSuggestion!!
        AiReplanPreviewDialog(
            suggestion = suggestion,
            onApply = {
                aiReplanSuggestion = null
                onApplyAiReplan(suggestion)
            },
            onDismiss = { aiReplanSuggestion = null }
        )
    }

    if (completedDayNumber != null) {
        DayCompletedDialog(
            completedDayNumber = completedDayNumber!!,
            onRestAndSave = {
                completedDayNumber = null
                onRestAndSave()
            },
            onContinueNextDay = {
                completedDayNumber = null
                onContinueNextDay()
            }
        )
    }

    if (showTripCompleted && itinerary != null) {
        TripCompletedDialog(
            itinerary = itinerary,
            onViewRecap = {
                showTripCompleted = false
                onNavigateRecap(itinerary.id)
            }
        )
    }

    if (showEarlyFinishConfirm) {
        AlertDialog(
            onDismissRequest = { showEarlyFinishConfirm = false },
            title = { Text("Akhiri Perjalanan Sekarang?") },
            text = { Text("Destinasi yang belum dikunjungi akan ditandai dilewati, dan foto yang sudah diambil tetap tersimpan di Album Recap.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEarlyFinishConfirm = false
                        onFinishTripEarly()
                    }
                ) {
                    Text("Akhiri", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEarlyFinishConfirm = false }) { Text("Batal") }
            }
        )
    }
}
