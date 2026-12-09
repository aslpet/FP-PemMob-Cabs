package com.example.fp_cabs.ui.trip

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.fp_cabs.R
import com.example.fp_cabs.domain.GeoGeometryUtils
import com.example.fp_cabs.domain.TurnGuidance
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.model.ReplanSuggestion
import com.example.fp_cabs.model.StopStatus
import com.example.fp_cabs.model.TripEvent
import com.example.fp_cabs.model.TripUiState
import com.example.fp_cabs.ui.components.CabsDialog
import com.example.fp_cabs.ui.components.CabsOutlinedButton
import com.example.fp_cabs.ui.components.CabsPrimaryButton
import com.example.fp_cabs.ui.components.LoadingOverlay
import com.example.fp_cabs.ui.components.MapLibreMapView
import com.example.fp_cabs.ui.components.MapRouteLine
import com.example.fp_cabs.ui.components.SkeletonBlock
import com.example.fp_cabs.ui.components.pressScale
import com.example.fp_cabs.ui.components.rememberMapController
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.OneTimeEvent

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
    /** Lewati tempat yang belum giliran (dari "Jadwal hari ini"). */
    onSkipUpcomingStop: (String) -> Unit = {},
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
    var skipConfirmStop by remember { mutableStateOf<ItineraryStop?>(null) }

    // Peta dibuka dengan gambaran seluruh rute hari ini. Tombol GPS baru mengikuti posisi pengguna,
    // tanpa mengubah zoom; zoom diatur sendiri lewat tombol +/− atau cubit.
    var followUser by remember { mutableStateOf(false) }
    var compassRotateMap by remember { mutableStateOf(false) }
    var recenterTrigger by remember { mutableIntStateOf(0) }
    val mapController = rememberMapController()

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

    // Petunjuk belokan dari garis rute aktif. Dihitung ulang hanya saat rute atau posisi berubah,
    // bukan di setiap data kompas.
    val activeRoutePoints = remember(uiState.activeRoutePolyline) {
        GeoGeometryUtils.parsePolylineJson(uiState.activeRoutePolyline)
    }
    val maneuver = remember(activeRoutePoints, uiState.userLat, uiState.userLng) {
        val lat = uiState.userLat
        val lng = uiState.userLng
        if (lat != null && lng != null) TurnGuidance.next(activeRoutePoints, lat, lng) else null
    }
    val remainingMeters = maneuver?.remainingRouteMeters ?: uiState.distanceToActiveMeters

    val density = LocalDensity.current
    var guidanceHeightPx by remember { mutableIntStateOf(0) }
    var topOverlayHeightPx by remember { mutableIntStateOf(0) }
    var containerHeightPx by remember { mutableIntStateOf(0) }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Handle sheet (12 + 4 + 12 dp) + panel (sudah termasuk jarak bawahnya) + area gesture bar.
    val sheetPeekHeight = if (guidanceHeightPx == 0) 240.dp
        else with(density) { guidanceHeightPx.toDp() } + 28.dp + navBarBottom
    val topOverlayHeight = with(density) { topOverlayHeightPx.toDp() }

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        sheetPeekHeight = sheetPeekHeight,
        sheetShape = MaterialTheme.shapes.extraLarge.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize),
        sheetContainerColor = MaterialTheme.colorScheme.surface,
        sheetShadowElevation = 12.dp,
        sheetDragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 12.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .background(cabsColors.outlineStrong, CircleShape)
            )
        },
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
            ) {
                // Bagian ini yang terlihat saat sheet tertutup; tingginya diukur untuk sheetPeekHeight.
                Column(
                    modifier = Modifier
                        .onSizeChanged { guidanceHeightPx = it.height }
                        .padding(bottom = 20.dp)
                ) {
                    if (uiState.isLoading) {
                        GuidancePanelSkeleton()
                    } else if (itinerary != null) {
                        TripGuidancePanel(
                            uiState = uiState,
                            activeStop = activeStop,
                            remainingMeters = remainingMeters,
                            onClose = onNavigateBack,
                            onManualArrived = onManualArrived,
                            onOpenDelayDialog = onOpenDelayDialog
                        )
                    }
                }

                if (!uiState.isLoading) TodaySchedule(
                    stops = uiState.activeDayStops,
                    onSkipStop = { skipConfirmStop = it },
                    onStopClick = { stop ->
                        followUser = false
                        compassRotateMap = false
                        // Pusatkan di area peta yang masih terlihat di atas sheet yang sedang terbuka.
                        val sheetTop = runCatching { scaffoldState.bottomSheetState.requireOffset() }.getOrNull()
                        val bottomPx = if (sheetTop != null && containerHeightPx > 0) {
                            (containerHeightPx - sheetTop).toDouble()
                        } else null
                        mapController.focus(stop.lat, stop.lng, bottomPaddingPx = bottomPx)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 8.dp)
                )

                // Paling bawah sheet: mengakhiri perjalanan lebih awal (dengan konfirmasi).
                if (!uiState.isLoading && itinerary != null) {
                    TextButton(
                        onClick = { showEarlyFinishConfirm = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 24.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Akhiri perjalanan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { containerHeightPx = it.height }
        ) {
            if (uiState.isLoading) {
                // Peta belum bisa digambar tanpa itinerary: tampilkan latar peta yang berkilau.
                SkeletonBlock(modifier = Modifier.fillMaxSize(), shape = RectangleShape)
            } else if (itinerary == null) {
                TripLoadError(message = uiState.errorMessage, onNavigateBack = onNavigateBack)
            } else {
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
                    recenterZoom = null,
                    controller = mapController,
                    // Atas: banner petunjuk + kotak info. Bawah: bagian sheet yang selalu terlihat.
                    contentPadding = PaddingValues(top = topOverlayHeight, bottom = sheetPeekHeight),
                    // Menggeser/mencubit/memutar peta melepas mode ikuti; tombol GPS mengaktifkannya lagi.
                    onUserGesture = {
                        followUser = false
                        compassRotateMap = false
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Atas: banner petunjuk arah + dua kotak (sisa waktu/jarak · urutan tempat).
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .onSizeChanged { topOverlayHeightPx = it.height }
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ManeuverBanner(
                        uiState = uiState,
                        activeStop = activeStop,
                        maneuver = maneuver,
                        onCameraClick = {
                            onOpenCamera(
                                itinerary.id,
                                itinerary.currentDayNumber,
                                activeStop?.id,
                                activeStop?.name ?: itinerary.title,
                                uiState.userLat,
                                uiState.userLng
                            )
                        }
                    )
                    TripInfoBoxes(uiState = uiState, activeStop = activeStop)

                    if (uiState.isRerouting) {
                        Surface(
                            shape = CircleShape,
                            color = cabsColors.warningContainer,
                            border = BorderStroke(1.dp, cabsColors.warning),
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = "Menghitung ulang rute…",
                                style = MaterialTheme.typography.labelMedium,
                                color = cabsColors.warning,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    if (!hasLocationPermission) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Izinkan akses lokasi supaya Cabs bisa memandu perjalananmu.",
                                    style = MaterialTheme.typography.bodySmall,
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

                // Kanan bawah, di atas sheet: zoom, pusatkan GPS, kamera.
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = sheetPeekHeight + 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    ZoomButtons(onZoomIn = mapController::zoomIn, onZoomOut = mapController::zoomOut)
                    MapCircleButton(
                        icon = ImageVector.vectorResource(R.drawable.ic_gps),
                        contentDescription = when {
                            !followUser -> "Ikuti posisiku"
                            compassRotateMap -> "Matikan mode kompas"
                            else -> "Putar peta mengikuti arah HP"
                        },
                        tint = if (followUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        onClick = {
                            if (!followUser) {
                                followUser = true
                                recenterTrigger++
                            } else {
                                compassRotateMap = !compassRotateMap
                            }
                        }
                    )
                }
            }

            LoadingOverlay(
                visible = uiState.isAiReplanning,
                message = "AI sedang menyusun ulang jadwalmu…"
            )
        }
    }

    if (arrivalDialogStop != null && itinerary != null) {
        val stop = arrivalDialogStop!!
        // Tombol lanjut di tempat terakhir menyelesaikan hari (atau seluruh perjalanan).
        val isLastStopOfDay = uiState.activeDayStops.none {
            it.id != stop.id && (it.status == StopStatus.ACTIVE || it.status == StopStatus.UPCOMING)
        }
        val isLastDay = itinerary.currentDayNumber >= itinerary.totalDays
        val stopIndex = uiState.activeDayStops.indexOfFirst { it.id == stop.id }
        val nextStop = uiState.activeDayStops
            .filterIndexed { i, s -> i > stopIndex && s.id != stop.id && s.status == StopStatus.UPCOMING }
            .firstOrNull()
            ?: uiState.activeDayStops.firstOrNull { it.id != stop.id && it.status == StopStatus.UPCOMING }
        ArrivalDialog(
            stop = stop,
            city = itinerary.city,
            photoCountForStop = uiState.activeStopPhotoCount,
            isLastStop = isLastStopOfDay,
            nextStopName = nextStop?.name,
            continueLabel = when {
                !isLastStopOfDay -> "Lanjut"
                isLastDay -> "Selesaikan perjalanan"
                else -> "Selesaikan hari ${itinerary.currentDayNumber}"
            },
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

    skipConfirmStop?.let { stop ->
        val isActive = stop.status == StopStatus.ACTIVE
        val next = uiState.activeDayStops.firstOrNull { it.id != stop.id && it.status == StopStatus.UPCOMING }
        CabsDialog(onDismissRequest = { skipConfirmStop = null }) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Lewati ${stop.name}?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (!isActive) {
                        "Tempat ini ditandai dilewati dan tidak masuk panduan hari ini."
                    } else if (next != null) {
                        "Tempat ini ditandai dilewati, lalu panduan lanjut ke ${next.name}."
                    } else {
                        "Tempat ini ditandai dilewati. Ini tempat terakhir hari ini, jadi hari ini akan selesai."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CabsPrimaryButton(text = "Ya, lewati", onClick = {
                    skipConfirmStop = null
                    if (isActive) onSkipStop() else onSkipUpcomingStop(stop.id)
                })
                CabsOutlinedButton(text = "Batal", onClick = { skipConfirmStop = null })
            }
        }
    }

    if (delayDialogMinutes != null) {
        val delay = delayDialogMinutes!!
        DelayAdjustmentDialog(
            delayMinutes = delay,
            stopName = activeStop?.name,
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
            itinerary = itinerary,
            traveledMeters = uiState.traveledDayMeters,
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
            traveledMeters = uiState.traveledTotalMeters,
            onViewRecap = {
                showTripCompleted = false
                onNavigateRecap(itinerary.id)
            }
        )
    }

    if (showEarlyFinishConfirm) {
        AlertDialog(
            onDismissRequest = { showEarlyFinishConfirm = false },
            title = { Text("Akhiri perjalanan sekarang?") },
            text = { Text("Destinasi yang belum dikunjungi akan ditandai dilewati. Foto yang sudah kamu ambil tetap tersimpan.") },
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

/** Tombol + dan − dalam satu kapsul, seperti di aplikasi peta pada umumnya. */
@Composable
private fun ZoomButtons(onZoomIn: () -> Unit, onZoomOut: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = Modifier.width(44.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ZoomButton(Icons.Rounded.Add, "Perbesar peta", onZoomIn)
            HorizontalDivider(modifier = Modifier.width(24.dp), color = LocalCabsColors.current.outlineStrong.copy(alpha = 0.5f))
            ZoomButton(Icons.Rounded.Remove, "Perkecil peta", onZoomOut)
        }
    }
}

@Composable
private fun ZoomButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent, modifier = Modifier.size(width = 44.dp, height = 48.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
        }
    }
}

/** Tombol bulat 44 dp di atas peta (Figma: elevasi L1). */
@Composable
private fun MapCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val press = remember { MutableInteractionSource() }
    Surface(
        interactionSource = press,
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = Modifier.pressScale(press).size(44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
