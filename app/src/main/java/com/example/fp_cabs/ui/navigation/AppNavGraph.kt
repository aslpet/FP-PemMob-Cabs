package com.example.fp_cabs.ui.navigation

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.fp_cabs.CabsApp
import com.example.fp_cabs.ui.album.AlbumScreen
import com.example.fp_cabs.ui.album.TripRecapScreen
import com.example.fp_cabs.ui.auth.LoginScreen
import com.example.fp_cabs.ui.auth.RegisterScreen
import com.example.fp_cabs.ui.chat.ChatPlannerScreen
import com.example.fp_cabs.ui.preview.PreviewItineraryScreen
import com.example.fp_cabs.ui.profile.ProfileScreen
import com.example.fp_cabs.ui.trip.ActiveTripScreen
import com.example.fp_cabs.ui.trip.CameraCaptureScreen
import com.example.fp_cabs.viewmodel.ActiveTripViewModel
import com.example.fp_cabs.viewmodel.AlbumViewModel
import com.example.fp_cabs.viewmodel.AuthViewModel
import com.example.fp_cabs.viewmodel.ChatPlannerViewModel
import com.example.fp_cabs.viewmodel.PreviewViewModel

@Composable
fun AppNavGraph(authViewModel: AuthViewModel) {
    val context = LocalContext.current
    val app = context.applicationContext as CabsApp
    val factory = app.viewModelFactory

    val navController = rememberNavController()
    val authState by authViewModel.uiState.observeAsState()
    val themeMode by authViewModel.themeMode.observeAsState()
    val isLoggedIn = authState?.isLoggedIn == true

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showBottomBar = isLoggedIn && currentRoute in listOf(
        Screen.Planner.route,
        Screen.Album.route,
        Screen.Profile.route
    )

    var cameraLat by remember { mutableDoubleStateOf(0.0) }
    var cameraLng by remember { mutableDoubleStateOf(0.0) }

    LaunchedEffect(isLoggedIn) {
        if (!isLoggedIn && currentRoute != Screen.Login.route && currentRoute != Screen.Register.route) {
            navController.navigate(Screen.Login.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    NavigationBarItem(
                        selected = currentRoute == Screen.Planner.route,
                        onClick = {
                            navController.navigate(Screen.Planner.route) {
                                popUpTo(Screen.Planner.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                        label = { Text("Planner") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Screen.Album.route,
                        onClick = {
                            navController.navigate(Screen.Album.route) {
                                popUpTo(Screen.Planner.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.PhotoLibrary, contentDescription = null) },
                        label = { Text("Album") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Screen.Profile.route,
                        onClick = {
                            navController.navigate(Screen.Profile.route) {
                                popUpTo(Screen.Planner.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.PersonOutline, contentDescription = null) },
                        label = { Text("Profile") }
                    )
                }
            }
        }
    ) { outerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (isLoggedIn) Screen.Planner.route else Screen.Login.route
        ) {
            composable(Screen.Login.route) {
                val currentAuth = authState ?: return@composable
                LaunchedEffect(currentAuth.isLoggedIn) {
                    if (currentAuth.isLoggedIn) {
                        navController.navigate(Screen.Planner.route) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    }
                }
                LoginScreen(
                    uiState = currentAuth,
                    onLoginClick = { email, password -> authViewModel.login(email, password) },
                    onNavigateToRegister = { navController.navigate(Screen.Register.route) },
                    onClearError = { authViewModel.clearError() }
                )
            }

            composable(Screen.Register.route) {
                val currentAuth = authState ?: return@composable
                LaunchedEffect(currentAuth.isLoggedIn) {
                    if (currentAuth.isLoggedIn) {
                        navController.navigate(Screen.Planner.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }
                RegisterScreen(
                    uiState = currentAuth,
                    onRegisterClick = { name, email, pass -> authViewModel.register(name, email, pass) },
                    onNavigateBack = { navController.popBackStack() },
                    onClearError = { authViewModel.clearError() }
                )
            }

            composable(Screen.Planner.route) {
                val chatVm: ChatPlannerViewModel = viewModel(factory = factory)
                val chatState by chatVm.uiState.observeAsState()
                val navPreviewEvent by chatVm.navigateToPreviewEvent.observeAsState()

                LaunchedEffect(navPreviewEvent) {
                    val itineraryId = navPreviewEvent?.getContentIfNotHandled() ?: return@LaunchedEffect
                    navController.navigate(Screen.Preview.createRoute(itineraryId))
                }

                chatState?.let { state ->
                    ChatPlannerScreen(
                        uiState = state,
                        onSendMessage = { chatVm.sendMessage(it) },
                        onUseGpsStartPoint = { chatVm.attachCurrentGpsStartPoint() },
                        onFinalizeItinerary = { chatVm.finalizeItinerary() },
                        onResetChat = { chatVm.resetChat() },
                        onClearError = { chatVm.clearError() },
                        outerPadding = outerPadding
                    )
                }
            }

            composable(Screen.Album.route) {
                val albumVm: AlbumViewModel = viewModel(factory = factory)
                LaunchedEffect(Unit) { albumVm.refreshObservation() }
                val albumState by albumVm.uiState.observeAsState()
                albumState?.let { state ->
                    AlbumScreen(
                        uiState = state,
                        onOpenPreview = { id -> navController.navigate(Screen.Preview.createRoute(id)) },
                        onStartOrResumeTrip = { id -> navController.navigate(Screen.ActiveTrip.createRoute(id)) },
                        onOpenRecap = { id -> navController.navigate(Screen.Recap.createRoute(id)) },
                        onDeleteItinerary = { id -> albumVm.deleteItinerary(id) },
                        onGoToPlanner = {
                            navController.navigate(Screen.Planner.route) {
                                popUpTo(Screen.Planner.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        outerPadding = outerPadding
                    )
                }
            }

            composable(Screen.Profile.route) {
                val currentAuth = authState ?: return@composable
                val currentTheme = themeMode ?: com.example.fp_cabs.data.local.ThemePreferenceManager.ThemeMode.SYSTEM
                ProfileScreen(
                    uiState = currentAuth,
                    themeMode = currentTheme,
                    onThemeModeChange = { authViewModel.setThemeMode(it) },
                    onLogoutClick = { authViewModel.logout() },
                    contentPadding = outerPadding
                )
            }

            composable(
                route = Screen.Preview.route,
                arguments = listOf(navArgument("itineraryId") { type = NavType.StringType })
            ) { backStackEntry ->
                val itineraryId = Uri.decode(backStackEntry.arguments?.getString("itineraryId") ?: "")
                val previewVm: PreviewViewModel = viewModel(factory = factory)
                LaunchedEffect(itineraryId) { previewVm.loadItinerary(itineraryId) }

                val previewState by previewVm.uiState.observeAsState()
                val navAlbumEvent by previewVm.navigateToAlbumEvent.observeAsState()
                val navTripEvent by previewVm.navigateToActiveTripEvent.observeAsState()

                LaunchedEffect(navAlbumEvent) {
                    if (navAlbumEvent?.getContentIfNotHandled() != null) {
                        navController.navigate(Screen.Album.route) {
                            popUpTo(Screen.Planner.route) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                }
                LaunchedEffect(navTripEvent) {
                    val savedId = navTripEvent?.getContentIfNotHandled() ?: return@LaunchedEffect
                    navController.navigate(Screen.ActiveTrip.createRoute(savedId)) {
                        popUpTo(Screen.Planner.route) { inclusive = false }
                    }
                }

                previewState?.let { state ->
                    PreviewItineraryScreen(
                        uiState = state,
                        onNavigateBack = { navController.popBackStack() },
                        onSelectTimelineDay = { previewVm.selectTimelineDay(it) },
                        onSelectMapDay = { previewVm.selectMapDay(it) },
                        onUpdateTitle = { previewVm.updateTitle(it) },
                        onUpdateStop = { id, start, dur, cost, notes ->
                            previewVm.updateStopDetails(id, start, dur, cost, notes)
                        },
                        onMoveStop = { id, dir -> previewVm.moveStop(id, dir) },
                        onDeleteStop = { id -> previewVm.deleteStop(id) },
                        onSearchPlaces = { previewVm.searchPlaces(it) },
                        onClearAutocomplete = { previewVm.clearAutocomplete() },
                        onAddPlace = { place, day -> previewVm.addPlaceAsStop(place, day) },
                        onSaveClick = { previewVm.saveItinerary() },
                        onStartOrResumeClick = { previewVm.startOrResumeTrip() },
                        onClearError = { previewVm.clearError() }
                    )
                }
            }

            composable(
                route = Screen.ActiveTrip.route,
                arguments = listOf(navArgument("itineraryId") { type = NavType.StringType })
            ) { backStackEntry ->
                val itineraryId = Uri.decode(backStackEntry.arguments?.getString("itineraryId") ?: "")
                val tripVm: ActiveTripViewModel = viewModel(factory = factory)
                LaunchedEffect(itineraryId) { tripVm.loadItinerary(itineraryId) }

                val tripState by tripVm.uiState.observeAsState()
                val tripEvent by tripVm.tripEvents.observeAsState()

                tripState?.let { state ->
                    ActiveTripScreen(
                        uiState = state,
                        tripEvent = tripEvent,
                        onStartSensors = { tripVm.startSensors() },
                        onStopSensors = { tripVm.stopSensors() },
                        onNavigateBack = { navController.popBackStack() },
                        onOpenCamera = { id, day, stopId, stopName, lat, lng ->
                            cameraLat = lat ?: 0.0
                            cameraLng = lng ?: 0.0
                            navController.navigate(Screen.Camera.createRoute(id, day, stopId, stopName))
                        },
                        onManualArrived = { tripVm.markArrivedManual() },
                        onConfirmStopDone = { tripVm.confirmStopDoneAndNext() },
                        onSkipStop = { tripVm.skipCurrentStop() },
                        onOpenDelayDialog = { tripVm.openDelayDialogManual() },
                        onShiftSchedule = { tripVm.shiftScheduleAndReroute(it) },
                        onRequestAiReplan = { tripVm.requestAiReplan() },
                        onApplyAiReplan = { tripVm.applyAiReplanSuggestion(it) },
                        onRestAndSave = { tripVm.restAndSaveForNextDay() },
                        onContinueNextDay = { tripVm.continueToNextDay() },
                        onFinishTripEarly = { tripVm.finishTripEarly() },
                        onNavigateAlbumSaved = {
                            navController.navigate(Screen.Album.route) {
                                popUpTo(Screen.Planner.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        onNavigateRecap = { id ->
                            navController.navigate(Screen.Recap.createRoute(id)) {
                                popUpTo(Screen.Album.route) { inclusive = false }
                            }
                        }
                    )
                }
            }

            composable(
                route = Screen.Camera.route,
                arguments = listOf(
                    navArgument("itineraryId") { type = NavType.StringType },
                    navArgument("dayNumber") { type = NavType.IntType },
                    navArgument("stopId") { type = NavType.StringType; defaultValue = "" },
                    navArgument("stopName") { type = NavType.StringType; defaultValue = "" }
                )
            ) { backStackEntry ->
                val itineraryId = Uri.decode(backStackEntry.arguments?.getString("itineraryId") ?: "")
                val dayNumber = backStackEntry.arguments?.getInt("dayNumber") ?: 1
                val stopIdRaw = Uri.decode(backStackEntry.arguments?.getString("stopId") ?: "")
                val stopName = Uri.decode(backStackEntry.arguments?.getString("stopName") ?: "")
                val uid = app.authRepository.currentUserId ?: "local"

                CameraCaptureScreen(
                    cameraManager = app.cameraCaptureManager,
                    uid = uid,
                    itineraryId = itineraryId,
                    dayNumber = dayNumber,
                    stopId = stopIdRaw.ifBlank { null },
                    stopName = stopName,
                    lat = cameraLat,
                    lng = cameraLng,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Screen.Recap.route,
                arguments = listOf(navArgument("itineraryId") { type = NavType.StringType })
            ) { backStackEntry ->
                val itineraryId = Uri.decode(backStackEntry.arguments?.getString("itineraryId") ?: "")
                val albumVm: AlbumViewModel = viewModel(factory = factory)
                LaunchedEffect(itineraryId) { albumVm.loadRecap(itineraryId) }

                val albumState by albumVm.uiState.observeAsState()
                albumState?.let { state ->
                    TripRecapScreen(
                        uiState = state,
                        onSelectRecapDay = { albumVm.selectRecapDay(it) },
                        onDeletePhoto = { albumVm.deleteLocalPhoto(it) },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
