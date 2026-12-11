package com.example.fp_cabs.ui.navigation

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.fp_cabs.CabsApp
import com.example.fp_cabs.R
import com.example.fp_cabs.ui.album.AlbumScreen
import com.example.fp_cabs.ui.onboarding.OnboardingScreen
import com.example.fp_cabs.ui.album.TripRecapScreen
import com.example.fp_cabs.ui.auth.LoginScreen
import com.example.fp_cabs.ui.auth.RegisterScreen
import com.example.fp_cabs.ui.chat.ChatPlannerScreen
import com.example.fp_cabs.ui.chat.FinalizeProgressOverlay
import com.example.fp_cabs.ui.components.FloatingNavBar
import com.example.fp_cabs.ui.components.FloatingNavItem
import com.example.fp_cabs.ui.components.LocalNavAnimatedVisibilityScope
import com.example.fp_cabs.ui.components.LocalSharedTransitionScope
import com.example.fp_cabs.ui.components.SHARED_TRANSITION_MS
import com.example.fp_cabs.ui.components.SharedKeys
import com.example.fp_cabs.ui.components.dismissKeyboardOnTapOutside
import com.example.fp_cabs.ui.components.sharedContainer
import com.example.fp_cabs.ui.preview.PreviewItineraryScreen
import com.example.fp_cabs.ui.profile.ProfileScreen
import com.example.fp_cabs.ui.profile.SettingsScreen
import com.example.fp_cabs.ui.trip.ActiveTripScreen
import com.example.fp_cabs.ui.trip.CameraCaptureScreen
import com.example.fp_cabs.viewmodel.ActiveTripViewModel
import com.example.fp_cabs.viewmodel.AlbumViewModel
import com.example.fp_cabs.viewmodel.AuthViewModel
import com.example.fp_cabs.viewmodel.ChatPlannerViewModel
import com.example.fp_cabs.viewmodel.PreviewViewModel
import kotlinx.coroutines.launch

// ---- Transisi antar layar ----
// Tab (Planner/Perjalanan/Profil) dan layar auth cukup memudar cepat. Layar detail
// (Preview, Active Trip, Kamera, Recap) masuk dari kanan, sementara layar di belakangnya
// bergeser sedikit (parallax) lalu kembali saat Back.

private const val FADE_MS = 200
private const val SLIDE_MS = 280

private val detailRoutes = setOf(
    Screen.Preview.route,
    Screen.ActiveTrip.route,
    Screen.Camera.route,
    Screen.Recap.route,
    Screen.Settings.route
)

private fun NavBackStackEntry.isDetail(): Boolean = destination.route in detailRoutes

// Album → Itinerary/Recap (dan sebaliknya) memakai shared element: tile atau kartu yang diketuk
// membesar ke layar tujuan. Slide akan menggeser target di tengah animasi, jadi pasangan ini
// cukup memudar dan perpindahan bentuknya diserahkan ke sharedContainer.
private val sharedTargetRoutes = setOf(Screen.Preview.route, Screen.Recap.route)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isSharedPair(isAlbumTabActive: Boolean): Boolean {
    if (!isAlbumTabActive) return false
    val from = initialState.destination.route
    val to = targetState.destination.route
    return (from == Screen.Planner.route && to in sharedTargetRoutes) ||
        (to == Screen.Planner.route && from in sharedTargetRoutes)
}

private fun sharedFadeIn(): EnterTransition = fadeIn(tween(SHARED_TRANSITION_MS))
private fun sharedFadeOut(): ExitTransition = fadeOut(tween(SHARED_TRANSITION_MS))

private fun quickFadeIn(): EnterTransition = fadeIn(tween(FADE_MS))
private fun quickFadeOut(): ExitTransition = fadeOut(tween(FADE_MS))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.navEnter(isAlbumTabActive: Boolean): EnterTransition =
    if (isSharedPair(isAlbumTabActive)) {
        sharedFadeIn()
    } else if (targetState.isDetail()) {
        slideIntoContainer(
            AnimatedContentTransitionScope.SlideDirection.Start,
            tween(SLIDE_MS, easing = FastOutSlowInEasing)
        ) + fadeIn(tween(SLIDE_MS))
    } else {
        quickFadeIn()
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.navExit(isAlbumTabActive: Boolean): ExitTransition =
    if (isSharedPair(isAlbumTabActive)) {
        sharedFadeOut()
    } else if (targetState.isDetail()) {
        slideOutOfContainer(
            AnimatedContentTransitionScope.SlideDirection.Start,
            tween(SLIDE_MS, easing = FastOutSlowInEasing),
            targetOffset = { it / 4 }
        ) + fadeOut(tween(SLIDE_MS))
    } else {
        quickFadeOut()
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.navPopEnter(isAlbumTabActive: Boolean): EnterTransition =
    if (isSharedPair(isAlbumTabActive)) {
        sharedFadeIn()
    } else if (initialState.isDetail()) {
        slideIntoContainer(
            AnimatedContentTransitionScope.SlideDirection.End,
            tween(SLIDE_MS, easing = FastOutSlowInEasing),
            initialOffset = { it / 4 }
        ) + fadeIn(tween(SLIDE_MS))
    } else {
        quickFadeIn()
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.navPopExit(isAlbumTabActive: Boolean): ExitTransition =
    if (isSharedPair(isAlbumTabActive)) {
        sharedFadeOut()
    } else if (initialState.isDetail()) {
        slideOutOfContainer(
            AnimatedContentTransitionScope.SlideDirection.End,
            tween(SLIDE_MS, easing = FastOutSlowInEasing)
        ) + fadeOut(tween(SLIDE_MS))
    } else {
        quickFadeOut()
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppNavGraph(authViewModel: AuthViewModel) {
    val context = LocalContext.current
    val app = context.applicationContext as CabsApp
    val factory = app.viewModelFactory

    val navController = rememberNavController()
    val authState by authViewModel.uiState.observeAsState()
    val isLoggedIn = authState?.isLoggedIn == true
    // Dibaca sekali saat graph dibuat; hanya menentukan layar awal.
    val onboardingSeen = remember { authViewModel.isOnboardingSeen() }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val mainPagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val navScope = rememberCoroutineScope()
    var isFinalizingItinerary by remember { mutableStateOf(false) }
    var finalizingStageLabel by remember { mutableStateOf<String?>(null) }

    val showBottomBar = isLoggedIn && currentRoute == Screen.Planner.route
    val activeBottomRoute = when (mainPagerState.currentPage) {
        1 -> Screen.Album.route
        2 -> Screen.Profile.route
        else -> Screen.Planner.route
    }

    val isImeVisible = WindowInsets.isImeVisible
    val bottomNavItems = remember {
        listOf(
            FloatingNavItem(Screen.Planner.route, "Planner", R.drawable.ic_spark),
            FloatingNavItem(Screen.Album.route, "Album", R.drawable.ic_nav_album),
            FloatingNavItem(Screen.Profile.route, "Profil", R.drawable.ic_nav_profile)
        )
    }

    var cameraLat by remember { mutableDoubleStateOf(0.0) }
    var cameraLng by remember { mutableDoubleStateOf(0.0) }

    LaunchedEffect(isLoggedIn) {
        // currentRoute masih null di frame pertama; jangan dialihkan supaya onboarding sempat tampil.
        if (!isLoggedIn && currentRoute != null && currentRoute != Screen.Login.route &&
            currentRoute != Screen.Register.route && currentRoute != Screen.Onboarding.route
        ) {
            navController.navigate(Screen.Login.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    // Tahan tombol Back sistem sementara selama proses pembuatan itinerary berjalan.
    BackHandler(enabled = isFinalizingItinerary) {}

    val blurRadius by animateDpAsState(
        targetValue = if (isFinalizingItinerary) 12.dp else 0.dp,
        animationSpec = tween(260),
        label = "finalize_blur"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .dismissKeyboardOnTapOutside()
    ) {
        Scaffold(
            modifier = if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier,
            bottomBar = {
                // Disembunyikan saat keyboard terbuka supaya ruang mengetik di chat lebih lega.
                AnimatedVisibility(
                    visible = showBottomBar && !isImeVisible,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    FloatingNavBar(
                        items = bottomNavItems,
                        currentRoute = activeBottomRoute,
                        onItemClick = { item ->
                            val targetPage = when (item.route) {
                                Screen.Album.route -> 1
                                Screen.Profile.route -> 2
                                else -> 0
                            }
                            navScope.launch { mainPagerState.animateScrollToPage(targetPage) }
                        }
                    )
                }
            }
        ) { outerPadding ->
            // Album ↔ Itinerary/Recap memakai shared element (lihat SharedTransitions.kt).
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                    NavHost(
                        navController = navController,
                        startDestination = when {
                            isLoggedIn -> Screen.Planner.route
                            !onboardingSeen -> Screen.Onboarding.route
                            else -> Screen.Login.route
                        },
                        enterTransition = { navEnter(mainPagerState.currentPage == 1) },
                        exitTransition = { navExit(mainPagerState.currentPage == 1) },
                        popEnterTransition = { navPopEnter(mainPagerState.currentPage == 1) },
                        popExitTransition = { navPopExit(mainPagerState.currentPage == 1) }
                    ) {
                    composable(Screen.Onboarding.route) {
                        OnboardingScreen(
                            onFinish = {
                                authViewModel.markOnboardingSeen()
                                navController.navigate(Screen.Login.route) {
                                    popUpTo(Screen.Onboarding.route) { inclusive = true }
                                }
                            }
                        )
                    }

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

                        val albumVm: AlbumViewModel = viewModel(factory = factory)
                        val albumState by albumVm.uiState.observeAsState()

                        LaunchedEffect(chatState?.isFinalizing, chatState?.finalizingStageLabel) {
                            isFinalizingItinerary = chatState?.isFinalizing == true
                            finalizingStageLabel = chatState?.finalizingStageLabel
                        }
                        DisposableEffect(Unit) {
                            onDispose {
                                isFinalizingItinerary = false
                                finalizingStageLabel = null
                            }
                        }

                        // "Ubah dengan AI" dari layar Rencana atau saat kembali ke tab Planner/Album.
                        LaunchedEffect(currentRoute, mainPagerState.currentPage) {
                            if (currentRoute == Screen.Planner.route && mainPagerState.currentPage == 0) {
                                AiEditHandoff.take()?.let { chatVm.startFromItinerary(it) }
                            } else if (currentRoute == Screen.Planner.route && mainPagerState.currentPage == 1) {
                                albumVm.refreshObservation()
                            }
                        }

                        LaunchedEffect(navPreviewEvent) {
                            val itineraryId = navPreviewEvent?.getContentIfNotHandled() ?: return@LaunchedEffect
                            navController.navigate(Screen.Preview.createRoute(itineraryId))
                        }

                        // Kembali ke tab Planner dulu sebelum keluar aplikasi saat menekan Back di Album/Profil.
                        BackHandler(enabled = !isFinalizingItinerary && mainPagerState.currentPage != 0) {
                            navScope.launch { mainPagerState.animateScrollToPage(0) }
                        }

                        HorizontalPager(
                            state = mainPagerState,
                            userScrollEnabled = !isFinalizingItinerary && !isImeVisible,
                            beyondViewportPageCount = 1,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            when (page) {
                                0 -> {
                                    chatState?.let { state ->
                                        ChatPlannerScreen(
                                            uiState = state,
                                            onSendMessage = { chatVm.sendMessage(it) },
                                            onUseGpsStartPoint = { chatVm.attachCurrentGpsStartPoint() },
                                            onFinalizeItinerary = { chatVm.finalizeItinerary() },
                                            onResetChat = { chatVm.resetChat() },
                                            onClearError = { chatVm.clearError() },
                                            onRetry = { chatVm.retry() },
                                            outerPadding = outerPadding,
                                            showFinalizeOverlay = false
                                        )
                                    }
                                }
                                1 -> {
                                    albumState?.let { state ->
                                        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this@composable) {
                                            AlbumScreen(
                                                uiState = state,
                                                onOpenPreview = { id -> navController.navigate(Screen.Preview.createRoute(id)) },
                                                onStartOrResumeTrip = { id -> navController.navigate(Screen.ActiveTrip.createRoute(id)) },
                                                onOpenRecap = { id -> navController.navigate(Screen.Recap.createRoute(id)) },
                                                onDeleteItinerary = { id ->
                                                    albumVm.deleteItinerary(id)
                                                    Toast.makeText(context, "Rencana dihapus", Toast.LENGTH_SHORT).show()
                                                },
                                                onGoToPlanner = {
                                                    navScope.launch { mainPagerState.animateScrollToPage(0) }
                                                },
                                                outerPadding = outerPadding
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    val currentAuth = authState
                                    if (currentAuth != null) {
                                        ProfileScreen(
                                            uiState = currentAuth,
                                            onSetDarkTheme = { dark ->
                                                authViewModel.setThemeMode(
                                                    if (dark) com.example.fp_cabs.data.local.ThemePreferenceManager.ThemeMode.DARK
                                                    else com.example.fp_cabs.data.local.ThemePreferenceManager.ThemeMode.LIGHT
                                                )
                                            },
                                            onOpenSettings = { navController.navigate(Screen.Settings.route) },
                                            onLogoutClick = { authViewModel.logout() },
                                            contentPadding = outerPadding
                                        )
                                    }
                                }
                            }
                        }
                    }

                    composable(Screen.Settings.route) {
                        SettingsScreen(onNavigateBack = { navController.popBackStack() })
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
                                navScope.launch { mainPagerState.scrollToPage(1) }
                                navController.navigate(Screen.Planner.route) {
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
                            // Seluruh layar menjadi "kontainer" yang membesar dari tile rencana di Album.
                            CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                Box(
                                    modifier = Modifier
                                        .sharedContainer(
                                            key = SharedKeys.planContainer(itineraryId),
                                            shape = MaterialTheme.shapes.large,
                                            scaleContent = true
                                        )
                                        .fillMaxSize()
                                ) {
                                    PreviewItineraryScreen(
                                        uiState = state,
                                        onNavigateBack = {
                                    Toast.makeText(
                                        context,
                                        "Perjalanan tetap berjalan — lanjutkan dari Album",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    navController.popBackStack()
                                },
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
                                        onStartOrResumeClick = { previewVm.startOrResumeTrip() },
                                        onClearError = { previewVm.clearError() },
                                        onEditWithAi = {
                                            state.itinerary?.let { source ->
                                                AiEditHandoff.put(source)
                                                navScope.launch { mainPagerState.scrollToPage(0) }
                                                navController.navigate(Screen.Planner.route) {
                                                    popUpTo(Screen.Planner.route) { inclusive = false }
                                                    launchSingleTop = true
                                                }
                                            }
                                        }
                                    )
                                }
                            }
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
                                onNavigateBack = {
                                    Toast.makeText(
                                        context,
                                        "Perjalanan tetap berjalan — lanjutkan dari Album",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    navController.popBackStack()
                                },
                                onOpenCamera = { id, day, stopId, stopName, lat, lng ->
                                    cameraLat = lat ?: 0.0
                                    cameraLng = lng ?: 0.0
                                    navController.navigate(Screen.Camera.createRoute(id, day, stopId, stopName))
                                },
                                onManualArrived = { tripVm.markArrivedManual() },
                                onConfirmStopDone = { tripVm.confirmStopDoneAndNext() },
                                onSkipStop = { tripVm.skipCurrentStop() },
                                onSkipUpcomingStop = { tripVm.skipStop(it) },
                                onOpenDelayDialog = { tripVm.openDelayDialogManual() },
                                onShiftSchedule = { tripVm.shiftScheduleAndReroute(it) },
                                onRequestAiReplan = { tripVm.requestAiReplan() },
                                onApplyAiReplan = { tripVm.applyAiReplanSuggestion(it) },
                                onRestAndSave = { tripVm.restAndSaveForNextDay() },
                                onContinueNextDay = { tripVm.continueToNextDay() },
                                onFinishTripEarly = { tripVm.finishTripEarly() },
                                onNavigateAlbumSaved = {
                                    navScope.launch { mainPagerState.scrollToPage(1) }
                                    navController.navigate(Screen.Planner.route) {
                                        popUpTo(Screen.Planner.route) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                },
                                onNavigateRecap = { id ->
                                    // Album dulu (menggantikan Active Trip yang sudah selesai), baru Recap,
                                    // supaya Back dari Recap kembali ke Album, bukan ke Active Trip.
                                    navScope.launch { mainPagerState.scrollToPage(1) }
                                    navController.popBackStack(Screen.Planner.route, inclusive = false)
                                    navController.navigate(Screen.Recap.createRoute(id))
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
                            CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                TripRecapScreen(
                                    uiState = state,
                                    heroSharedKey = SharedKeys.recapHero(itineraryId),
                                    onSelectRecapDay = { albumVm.selectRecapDay(it) },
                                    onDeletePhoto = { albumVm.deleteLocalPhoto(it) },
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        // Di luar Scaffold supaya scrim gelap dan efek klik-blokir menutupi FloatingNavBar juga.
        FinalizeProgressOverlay(
            visible = isFinalizingItinerary,
            stageLabel = finalizingStageLabel
        )
    }
}
