package com.example.fp_cabs.debug

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.fp_cabs.CabsApp
import com.example.fp_cabs.R
import com.example.fp_cabs.data.local.TripPhotoEntity
import com.example.fp_cabs.model.AlbumUiState
import com.example.fp_cabs.ui.album.AlbumScreen
import com.example.fp_cabs.ui.album.PhotoViewerDialog
import com.example.fp_cabs.ui.album.TripRecapScreen
import com.example.fp_cabs.data.local.ThemePreferenceManager.ThemeMode
import com.example.fp_cabs.domain.ItineraryScheduler
import com.example.fp_cabs.model.AuthUiState
import com.example.fp_cabs.model.ChatMessage
import com.example.fp_cabs.model.ChatUiState
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.model.PreviewUiState
import com.example.fp_cabs.model.ProfileStats
import com.example.fp_cabs.model.UserProfile
import com.example.fp_cabs.ui.profile.ProfileScreen
import com.example.fp_cabs.model.StopStatus
import com.example.fp_cabs.model.TripEvent
import com.example.fp_cabs.model.TripUiState
import com.example.fp_cabs.ui.trip.ActiveTripScreen
import com.example.fp_cabs.ui.trip.CameraCaptureScreen
import com.example.fp_cabs.util.OneTimeEvent
import java.io.File
import com.example.fp_cabs.ui.preview.AddPlaceBottomSheet
import com.example.fp_cabs.ui.preview.EditStopBottomSheet
import com.example.fp_cabs.ui.preview.PreviewItineraryScreen
import com.example.fp_cabs.ui.auth.LoginScreen
import com.example.fp_cabs.ui.auth.RegisterScreen
import com.example.fp_cabs.ui.chat.ChatPlannerScreen
import com.example.fp_cabs.ui.components.FloatingNavBar
import com.example.fp_cabs.ui.components.FloatingNavItem
import com.example.fp_cabs.ui.onboarding.OnboardingScreen
import com.example.fp_cabs.ui.theme.CabsTheme

/**
 * Khusus build debug: menampilkan satu layar dengan data contoh supaya bisa dibandingkan
 * dengan frame Figma tanpa harus logout atau menyiapkan state tertentu.
 *
 *   adb shell am start -n com.example.fp_cabs/.debug.DesignPreviewActivity --es screen login [--ez dark true]
 */
class DesignPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val screen = intent.getStringExtra("screen") ?: "onboarding"
        val dark = intent.getBooleanExtra("dark", false)
        val auth = AuthUiState(false, false, true, null, null, ProfileStats.EMPTY)
        val photos = SampleData.photos(cacheDir)

        setContent {
            CabsTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
                when (screen) {
                    "login" -> LoginScreen(auth, { _, _ -> }, {}, {})
                    "register" -> RegisterScreen(auth, { _, _, _ -> }, {}, {})
                    "planner" -> WithNavBar("planner") { ChatPreview(it, SampleData.welcomeChat()) }
                    "chat" -> WithNavBar("planner") { ChatPreview(it, SampleData.readyChat(finalizing = false)) }
                    "finalize" -> WithNavBar("planner") { ChatPreview(it, SampleData.readyChat(finalizing = true)) }
                    "questions" -> WithNavBar("planner") { QuestionsPreview(it) }
                    "foundation" -> FoundationPreview()
                    "itinerary" -> ItineraryPreview(editStop = false)
                    "editstop" -> ItineraryPreview(editStop = true)
                    "activetrip" -> ActiveTripPreview(null)
                    "arrival" -> ActiveTripPreview(OneTimeEvent(TripEvent.arrival(SampleData.tripStops()[1])))
                    "delay" -> ActiveTripPreview(OneTimeEvent(TripEvent.delay(25)))
                    "daydone" -> ActiveTripPreview(OneTimeEvent(TripEvent.dayCompleted(1)))
                    "tripdone" -> ActiveTripPreview(OneTimeEvent(TripEvent.tripCompleted("sample")))
                    // Kerangka (skeleton) saat memuat.
                    "albumloading" -> WithNavBar("album") {
                        AlbumPreview(it, AlbumUiState(emptyList(), emptyList(), emptyMap(), true, null, null, emptyList(), 0))
                    }
                    "recaploading" -> RecapPreview(
                        AlbumUiState(emptyList(), emptyList(), emptyMap(), true, null, null, emptyList(), 0),
                        openViewer = false
                    )
                    "itineraryloading" -> PreviewItineraryScreen(
                        uiState = PreviewUiState(null, true, false, false, true, 0, 0, null, false, null),
                        onNavigateBack = {}, onSelectTimelineDay = {}, onSelectMapDay = {}, onUpdateTitle = {},
                        onUpdateStop = { _, _, _, _, _ -> }, onMoveStop = { _, _ -> }, onDeleteStop = {},
                        onSearchPlaces = {}, onClearAutocomplete = {}, onAddPlace = { _, _ -> },
                        onStartOrResumeClick = {}, onClearError = {}, onEditWithAi = {}
                    )
                    "triploading" -> ActiveTripScreen(
                        uiState = TripUiState(null, null, emptyList(), null, null, 0f, "", "", 0.0, 0, 0, false, false, true, null),
                        tripEvent = null,
                        onStartSensors = {}, onStopSensors = {}, onNavigateBack = {},
                        onOpenCamera = { _, _, _, _, _, _ -> }, onManualArrived = {}, onConfirmStopDone = {},
                        onSkipStop = {}, onOpenDelayDialog = {}, onShiftSchedule = {}, onRequestAiReplan = {},
                        onApplyAiReplan = {}, onRestAndSave = {}, onContinueNextDay = {}, onFinishTripEarly = {},
                        onNavigateAlbumSaved = {}, onNavigateRecap = {}
                    )
                    "searchloading" -> AddPlaceBottomSheet(
                        totalDays = 1, initialDay = 1, results = emptyList(), isSearching = true,
                        onQueryChange = {}, onSelectPlace = { _, _ -> }, onDismiss = {}
                    )
                    "profile" -> WithNavBar("profile") {
                        ProfileScreen(
                            uiState = AuthUiState(
                                true, false, true,
                                UserProfile("debug", "Muhammad Khosy", "khosy@example.com", 0L),
                                null, ProfileStats(2, 3, 2, 24)
                            ),
                            onSetDarkTheme = {}, onOpenSettings = {}, onLogoutClick = {}, contentPadding = it
                        )
                    }
                    "album" -> WithNavBar("album") { AlbumPreview(it, SampleData.albumState(photos)) }
                    "albumempty" -> WithNavBar("album") { AlbumPreview(it, SampleData.emptyAlbum()) }
                    "recap" -> RecapPreview(SampleData.albumState(photos), openViewer = false)
                    "viewer" -> RecapPreview(SampleData.albumState(photos), openViewer = true)
                    // Jangan menekan rana di sini: fotonya tersimpan sungguhan ke Room.
                    "camera" -> CameraCaptureScreen(
                        cameraManager = (application as CabsApp).cameraCaptureManager,
                        uid = "debug-preview", itineraryId = "sample", dayNumber = 1, stopId = "s2",
                        stopName = "Lontong balap Pak Gendut", lat = -7.2575, lng = 112.7350,
                        onNavigateBack = {}
                    )
                    // Di layar pratinjau tidak ada Login; "Mulai"/"Lewati" cukup menutup pratinjau.
                    else -> OnboardingScreen(onFinish = { this@DesignPreviewActivity.finish() })
                }
            }
        }
    }
}

@Composable
private fun WithNavBar(active: String, content: @Composable (PaddingValues) -> Unit) {
    val items = listOf(
        FloatingNavItem("planner", "Planner", R.drawable.ic_spark),
        FloatingNavItem("album", "Album", R.drawable.ic_nav_album),
        FloatingNavItem("profile", "Profil", R.drawable.ic_nav_profile)
    )
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { FloatingNavBar(items = items, currentRoute = active, onItemClick = {}) },
        content = content
    )
}

@Composable
private fun QuestionsPreview(padding: PaddingValues) {
    // Jawaban yang dikirim kartu ditambahkan sebagai pesan pengguna, supaya hasilnya terlihat.
    var state by remember { mutableStateOf(SampleData.questionChat()) }
    ChatPlannerScreen(
        uiState = state,
        onSendMessage = { text -> state = SampleData.questionChat(answer = text) },
        onUseGpsStartPoint = {}, onFinalizeItinerary = {}, onResetChat = {}, onClearError = {}, onRetry = {},
        outerPadding = padding
    )
}

@Composable
private fun ChatPreview(padding: PaddingValues, state: ChatUiState) {
    ChatPlannerScreen(
        uiState = state,
        onSendMessage = {},
        onUseGpsStartPoint = {},
        onFinalizeItinerary = {},
        onResetChat = {},
        onClearError = {},
        onRetry = {},
        outerPadding = padding
    )
}

@Composable
private fun ItineraryPreview(editStop: Boolean) {
    val itinerary = SampleData.itinerary()
    PreviewItineraryScreen(
        uiState = PreviewUiState(itinerary, false, false, false, true, 0, 0, null, false, null),
        onNavigateBack = {}, onSelectTimelineDay = {}, onSelectMapDay = {}, onUpdateTitle = {},
        onUpdateStop = { _, _, _, _, _ -> }, onMoveStop = { _, _ -> }, onDeleteStop = {},
        onSearchPlaces = {}, onClearAutocomplete = {}, onAddPlace = { _, _ -> },
        onStartOrResumeClick = {}, onClearError = {}, onEditWithAi = {}
    )
    if (editStop) {
        EditStopBottomSheet(
            stop = itinerary.stops[0], canMoveUp = false, canMoveDown = true,
            onDismiss = {}, onSave = { _, _, _, _ -> }, onMoveUp = {}, onMoveDown = {}, onDelete = {}
        )
    }
}

@Composable
private fun ActiveTripPreview(event: OneTimeEvent<TripEvent>?) {
    val stops = SampleData.tripStops()
    val itinerary = SampleData.itinerary().apply { setStatus("IN_PROGRESS"); setStops(stops) }
    // Rute aktif dengan satu belokan (selatan lalu barat = belok kanan), supaya banner petunjuk terlihat.
    val activeRoute = com.example.fp_cabs.domain.GeoGeometryUtils.encodePolylineJson(
        listOf(
            doubleArrayOf(-7.2530, 112.7372),
            doubleArrayOf(-7.2557, 112.7372),
            doubleArrayOf(-7.2557, 112.7350),
            doubleArrayOf(stops[1].lat, stops[1].lng)
        )
    )
    ActiveTripScreen(
        uiState = TripUiState(
            itinerary, stops[1], stops, -7.2530, 112.7372, 0f, activeRoute, "", 560.0, 6, 0,
            false, false, false, null, 3_240.0, 8_910.0
        ),
        tripEvent = event,
        onStartSensors = {}, onStopSensors = {}, onNavigateBack = {},
        onOpenCamera = { _, _, _, _, _, _ -> }, onManualArrived = {}, onConfirmStopDone = {},
        onSkipStop = {}, onOpenDelayDialog = {}, onShiftSchedule = {}, onRequestAiReplan = {},
        onApplyAiReplan = {}, onRestAndSave = {}, onContinueNextDay = {}, onFinishTripEarly = {},
        onNavigateAlbumSaved = {}, onNavigateRecap = {}
    )
}

@Composable
private fun AlbumPreview(padding: PaddingValues, state: AlbumUiState) {
    AlbumScreen(
        uiState = state, onOpenPreview = {}, onStartOrResumeTrip = {}, onOpenRecap = {},
        onDeleteItinerary = {}, onGoToPlanner = {}, outerPadding = padding
    )
}

@Composable
private fun RecapPreview(state: AlbumUiState, openViewer: Boolean) {
    TripRecapScreen(uiState = state, onSelectRecapDay = {}, onDeletePhoto = {}, onNavigateBack = {})
    if (openViewer) {
        PhotoViewerDialog(
            photos = state.recapPhotos, tripTitle = state.selectedRecapItinerary?.title,
            initialIndex = 1, onDeletePhoto = {}, onDismiss = {}
        )
    }
}

private object SampleData {
    /** JPEG warna polos di cache, supaya kartu foto tidak kosong di pratinjau. */
    fun photos(dir: File): List<TripPhotoEntity> {
        val colors = listOf(0xFF8A5A3B, 0xFFD9A441, 0xFF2F6F62, 0xFFB5523B, 0xFF5B6C8F, 0xFF9C7A54)
        val names = listOf("Rawon Setan", "Lontong balap Pak Gendut", "Pasar Atom", "Rawon Setan", "Pasar Atom", "Lontong balap Pak Gendut")
        return colors.mapIndexed { i, c ->
            val file = File(dir, "preview_$i.jpg")
            if (!file.exists()) {
                val bmp = Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                val top = c.toInt()
                canvas.drawPaint(Paint().apply {
                    shader = LinearGradient(0f, 0f, 600f, 800f, top, android.graphics.Color.BLACK, Shader.TileMode.CLAMP)
                })
                file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            }
            TripPhotoEntity().apply {
                id = i + 1L
                itineraryId = "done"
                dayNumber = 1
                stopName = names[i]
                filePath = file.absolutePath
                takenAt = 1_797_381_120_000L + i * 1_800_000L
            }
        }
    }

    fun finishedTrip() = itinerary().apply {
        setId("done")
        setStatus("FINISHED")
        setPhotoCount(6)
        stops.forEach { it.setStatus(StopStatus.DONE) }
    }

    fun albumState(photos: List<TripPhotoEntity>): AlbumUiState {
        val plan = itinerary().apply { setId("plan") }
        val ongoing = itinerary().apply {
            setId("ongoing")
            setTitle("Jajanan Pasar Surabaya")
            setStatus("IN_PROGRESS")
            setStops(tripStops())
        }
        val trip = finishedTrip()
        return AlbumUiState(listOf(ongoing, plan), listOf(trip), mapOf("done" to photos.take(3)), false, null, trip, photos, 0)
    }

    fun emptyAlbum() = AlbumUiState(emptyList(), emptyList(), emptyMap(), false, null, null, emptyList(), 0)

    /** Hari aktif: tempat pertama selesai, kedua sedang dituju, sisanya belum. */
    fun tripStops(): List<ItineraryStop> = itinerary().stops.mapIndexed { i, stop ->
        stop.apply { setStatus(if (i == 0) StopStatus.DONE else if (i == 1) StopStatus.ACTIVE else StopStatus.UPCOMING) }
    }

    fun itinerary() = Itinerary().apply {
        setId("sample")
        setTitle("Kulineran Surabaya")
        setCity("Surabaya")
        setStartDate("2026-12-13")
        setEndDate("2026-12-13")
        setTotalDays(1)
        setTransportMode("car")
        setTotalEstimatedBudget(285_000)
        setTotalDistanceMeters(18_400)
        setStatus("SAVED")
        setStops(listOf(
            stop("s1", 1, "Rawon Setan", "Jl. Kembang Jepun No.140, Surabaya", "08:00", 60, 70_000, "Sarapan rawon legendaris, datang pagi biar kebagian empal.", 0, -7.2445, 112.7378),
            stop("s2", 2, "Lontong balap Pak Gendut", "Jl. Kranggan, Surabaya", "09:30", 45, 40_000, "Lontong balap dengan lentho, porsinya besar.", 2400, -7.2575, 112.7350),
            stop("s3", 3, "Pasar Atom", "Jl. Bunguran No.45, Surabaya", "11:00", 90, 60_000, "Jajanan pasar dan oleh-oleh khas Surabaya.", 3100, -7.2410, 112.7430)
        ))
    }

    private fun stop(
        id: String, order: Int, name: String, address: String, start: String, dur: Int,
        cost: Long, notes: String, distFromPrev: Int, lat: Double, lng: Double
    ) = ItineraryStop().apply {
        setId(id)
        setDayNumber(1)
        setOrder(order)
        setName(name)
        setAddress(address)
        setStartTime(start)
        setDurationMinutes(dur)
        setEstimatedCost(cost)
        setNotes(notes)
        setTravelDistanceFromPrevM(distFromPrev)
        setTravelDurationFromPrevMin(if (distFromPrev > 0) 12 else 0)
        setLat(lat)
        setLng(lng)
        setGeocodeVerified(true)
    }

    private fun msg(id: String, role: ChatMessage.Role, text: String) =
        ChatMessage(id, role, text, null, 0L)

    private fun chat(
        messages: List<ChatMessage>,
        quickReplies: List<String> = emptyList(),
        finalizing: Boolean = false,
        ready: Boolean = false,
        suggestGps: Boolean = false
    ) = ChatUiState(
        messages, quickReplies, false, finalizing,
        if (finalizing) ItineraryScheduler.Stage.GEOCODING.label else null,
        suggestGps, ready, null, null, null, null, false, false
    )

    fun welcomeChat() = chat(
        messages = listOf(msg("w", ChatMessage.Role.MODEL, "Halo!")),
        quickReplies = listOf(
            "Besok seharian di Surabaya, mau kulineran",
            "Weekend 2 hari di Yogyakarta, budget 1 juta",
            "Sehari keliling Kota Malang naik motor"
        )
    )

    fun questionChat(answer: String? = null) = chat(
        messages = listOfNotNull(
            msg("u1", ChatMessage.Role.USER, "Besok seharian di Surabaya, mau kulineran"),
            ChatMessage(
                "a1", ChatMessage.Role.MODEL,
                "Siap! Gambaran awalnya: sarapan rawon, siang lontong balap, sore jajan di Pasar Atom. Biar pas, jawab beberapa pertanyaan ini dulu ya.",
                null, 0L,
                listOf(
                    com.example.fp_cabs.model.AiQuestion("Budget", "Budget per orang kira-kira berapa?", listOf("Hemat (< 150 rb)", "Sedang (150–300 rb)", "Bebas"), false),
                    com.example.fp_cabs.model.AiQuestion("Kuliner", "Jenis makanan yang paling kamu suka?", listOf("Pedas", "Manis", "Gurih/berkuah", "Jajanan pasar"), true),
                    com.example.fp_cabs.model.AiQuestion("Transportasi", "Naik apa selama di Surabaya?", listOf("Motor", "Mobil", "Ojek/taksi online"), false)
                )
            ),
            answer?.let { msg("u2", ChatMessage.Role.USER, it) }
        )
    )

    fun readyChat(finalizing: Boolean) = chat(
        messages = listOf(
            msg("u1", ChatMessage.Role.USER, "Besok seharian di Surabaya, mau kulineran"),
            msg("a1", ChatMessage.Role.MODEL, "Siap! Ini 5 tempat legendaris, mulai sarapan jam 08.00. Mau naik mobil atau motor? Budget kira-kira berapa?"),
            msg("u2", ChatMessage.Role.USER, "Naik mobil, budget 300 ribu berdua"),
            msg("a2", ChatMessage.Role.MODEL, "Oke. Rawon Setan untuk sarapan, Lontong balap Pak Gendut, Pasar Atom, Sate Klopo, lalu tutup dengan es krim Zangrandi.")
        ),
        ready = true,
        finalizing = finalizing
    )
}
