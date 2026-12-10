package com.example.fp_cabs.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.location.Location
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.fp_cabs.CabsApp
import com.example.fp_cabs.domain.GeoGeometryUtils
import com.example.fp_cabs.domain.StopClusterer
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.model.StopStatus
import com.example.fp_cabs.ui.theme.LocalIsDarkTheme
import com.example.fp_cabs.ui.theme.MultiDayRouteHex
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlin.math.abs

data class MapRouteLine(
    val dayNumber: Int,
    val encodedPolyline: String,
    val isActiveSegment: Boolean = true
)

private const val SRC_ROUTES = "cabs-routes-src"
private const val LYR_ROUTES_CASING = "cabs-routes-casing"
private const val LYR_ROUTES = "cabs-routes-line"
private const val SRC_STOPS = "cabs-stops-src"
private const val LYR_STOPS = "cabs-stops-layer"
private const val SRC_USER = "cabs-user-src"
private const val LYR_USER_CONE = "cabs-user-cone"
private const val LYR_USER_PUCK = "cabs-user-puck"
private const val IMG_CONE = "cabs-img-cone"
private const val IMG_PUCK = "cabs-img-puck"

/** Lama animasi "menggambar" rute, dan jumlah maksimum pembaruan sumber GeoJSON selama itu. */
private const val ROUTE_DRAW_DURATION_MS = 900L
private const val ROUTE_DRAW_MAX_UPDATES = 36

/** Zoom saat kamera dipusatkan ke pengguna (pertama kali, atau lewat tombol pusatkan). */
private const val FOLLOW_ZOOM = 16.0

/** Selama mengikuti pengguna, kamera baru digerakkan kalau posisi/arah berubah sebesar ini. */
private const val FOLLOW_MIN_MOVE_M = 3f
private const val FOLLOW_MIN_BEARING_DEG = 3.0

/** Jarak tepi saat membingkai semua destinasi, di luar [contentPadding]. */
private val BOUNDS_MARGIN = 40.dp

/** Zoom minimum saat memusatkan peta ke satu tempat lewat [MapController.focus]. */
private const val FOCUS_MIN_ZOOM = 15.0

/**
 * Perintah kamera dari luar peta: tombol zoom dan "tunjukkan tempat ini". Buat dengan
 * [rememberMapController] lalu berikan ke [MapLibreMapView]. Semua perintah dianggap tindakan
 * pengguna, jadi peta tidak membingkai ulang semua destinasi setelahnya.
 */
class MapController internal constructor() {
    internal var map: MapLibreMap? = null
    internal var paddingPx: DoubleArray = DoubleArray(4)
    internal var onManualCamera: () -> Unit = {}

    fun zoomIn() = zoomBy(1.0)

    fun zoomOut() = zoomBy(-1.0)

    private fun zoomBy(delta: Double) {
        val m = map ?: return
        onManualCamera()
        m.animateCamera(CameraUpdateFactory.zoomTo((m.cameraPosition.zoom + delta).coerceIn(2.0, 20.0)), 250)
    }

    /**
     * Memusatkan peta ke titik; zoom dinaikkan ke [FOCUS_MIN_ZOOM] kalau masih terlalu jauh.
     * @param bottomPaddingPx ganti padding bawah, mis. saat bottom sheet sedang terbuka lebih tinggi.
     */
    fun focus(lat: Double, lng: Double, bottomPaddingPx: Double? = null) {
        val m = map ?: return
        if (lat == 0.0 && lng == 0.0) return
        onManualCamera()
        val p = paddingPx
        val position = CameraPosition.Builder()
            .target(LatLng(lat, lng))
            .zoom(maxOf(m.cameraPosition.zoom, FOCUS_MIN_ZOOM))
            .padding(p[0], p[1], p[2], bottomPaddingPx ?: p[3])
            .build()
        m.animateCamera(CameraUpdateFactory.newCameraPosition(position), 500)
    }
}

@Composable
fun rememberMapController(): MapController = remember { MapController() }

/** Status kamera yang tidak perlu memicu recomposition. */
private class CameraTracker {
    var stopsKey = ""
    var fitExtrasKey = ""
    /** Pengguna sudah menggeser/zoom/memusatkan sendiri sejak pembingkaian terakhir. */
    var userMoved = false
    var wasFollowing = false
    var recenterTrigger = 0
    var followLat = Double.NaN
    var followLng = Double.NaN
    var followBearing = Double.NaN
    var followPaddingKey = ""
    var latestStops: List<ItineraryStop> = emptyList()
    var lastClusterKey = ""
}

/**
 * @param contentPadding bagian peta yang tertutup elemen lain (kontrol atas, bottom sheet).
 *   Kamera memusatkan dan membingkai di area yang masih terlihat.
 * @param onUserGesture dipanggil saat pengguna menggeser, mencubit, atau memutar peta.
 *   Layar memakainya untuk mematikan [followUser], supaya kamera tidak ditarik balik.
 * @param recenterZoom zoom saat mode ikuti diaktifkan; null = pertahankan zoom yang sedang dipakai.
 * @param controller untuk tombol zoom dan memusatkan ke satu tempat dari luar peta.
 */
@Composable
fun MapLibreMapView(
    stops: List<ItineraryStop>,
    routes: List<MapRouteLine>,
    userLat: Double? = null,
    userLng: Double? = null,
    azimuthDeg: Float = 0f,
    followUser: Boolean = false,
    compassRotateMap: Boolean = false,
    cameraRecenterTrigger: Int = 0,
    animateRouteDraw: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onUserGesture: () -> Unit = {},
    recenterZoom: Double? = FOLLOW_ZOOM,
    controller: MapController? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val currentOnUserGesture by rememberUpdatedState(onUserGesture)
    // Urutan kiri, atas, kanan, bawah dalam piksel, sesuai API kamera MapLibre.
    val paddingPx = with(density) {
        doubleArrayOf(
            contentPadding.calculateLeftPadding(layoutDirection).toPx().toDouble(),
            contentPadding.calculateTopPadding().toPx().toDouble(),
            contentPadding.calculateRightPadding(layoutDirection).toPx().toDouble(),
            contentPadding.calculateBottomPadding().toPx().toDouble()
        )
    }
    val boundsMarginPx = with(density) { BOUNDS_MARGIN.roundToPx() }
    val clusterThresholdPx = with(density) { 42.dp.toPx() }
    val app = context.applicationContext as CabsApp
    val configState by app.apiConfigManager.configLiveData.observeAsState()
    val tomTomMapKey = configState?.tomTomMapApiKey.orEmpty()
    val styleVersion = configState?.tomTomMapStyleVersion?.ifBlank { "22.*" } ?: "22.*"
    val hasTomTomKey = tomTomMapKey.isNotBlank()

    val styleUrl = remember(isDark, hasTomTomKey, tomTomMapKey, styleVersion) {
        if (hasTomTomKey) {
            val encodedKey = Uri.encode(tomTomMapKey)
            val mapStyle = if (isDark) "2/basic_street-dark" else "2/basic_street-light"
            val poiStyle = if (isDark) "2/poi_dark" else "2/poi_light"
            "https://api.tomtom.com/style/1/style/$styleVersion?key=$encodedKey&map=$mapStyle&poi=$poiStyle"
        } else {
            "https://demotiles.maplibre.org/style.json"
        }
    }

    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
        }
    }
    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }
    var lastLoadedStyleUrl by remember { mutableStateOf("") }
    val camera = remember { CameraTracker() }
    controller?.paddingPx = paddingPx
    controller?.onManualCamera = { camera.userMoved = true }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    // Animasi rute: setiap kali data rute berubah (atau style dimuat ulang), garis digambar
    // bertahap dari awal ke akhir. Efek otomatis dibatalkan saat data baru datang atau layar ditutup.
    val routesKey = remember(routes) {
        routes.joinToString("|") { "${it.dayNumber}:${it.isActiveSegment}:${it.encodedPolyline.hashCode()}" }
    }
    if (animateRouteDraw) {
        LaunchedEffect(routesKey, loadedStyle) {
            val style = loadedStyle ?: return@LaunchedEffect
            val parsed = parseRoutes(routes)
            val reduceMotion = Settings.Global.getFloat(
                context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
            ) == 0f
            if (!reduceMotion && parsed.isNotEmpty()) {
                val frameStep = ROUTE_DRAW_DURATION_MS / ROUTE_DRAW_MAX_UPDATES
                var startNanos = -1L
                var lastDrawMs = -frameStep
                while (true) {
                    val now = withFrameNanos { it }
                    if (startNanos < 0L) startNanos = now
                    val elapsedMs = (now - startNanos) / 1_000_000L
                    if (elapsedMs >= ROUTE_DRAW_DURATION_MS) break
                    if (elapsedMs - lastDrawMs >= frameStep) {
                        lastDrawMs = elapsedMs
                        val t = elapsedMs.toFloat() / ROUTE_DRAW_DURATION_MS
                        // Ease-out: cepat di awal, melambat di ujung.
                        val eased = 1f - (1f - t) * (1f - t)
                        setRoutesOnStyle(style, parsed, eased)
                    }
                }
            }
            setRoutesOnStyle(style, parsed, 1f)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = {
                mapView.getMapAsync { map ->
                    map.uiSettings.isAttributionEnabled = false
                    map.uiSettings.isLogoEnabled = false
                    map.uiSettings.isCompassEnabled = false
                    map.addOnCameraMoveStartedListener { reason ->
                        if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                            camera.userMoved = true
                            currentOnUserGesture()
                        }
                    }
                    map.addOnCameraIdleListener {
                        val s = loadedStyle ?: return@addOnCameraIdleListener
                        if (camera.latestStops.isNotEmpty()) {
                            updateStopsOnStyle(map, s, camera.latestStops, clusterThresholdPx, camera)
                        }
                    }
                    controller?.map = map
                    mapLibreMap = map
                    lastLoadedStyleUrl = styleUrl
                    map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
                        initMapLayers(style)
                        loadedStyle = style
                    }
                }
                mapView
            },
            update = {
                val map = mapLibreMap ?: return@AndroidView
                if (lastLoadedStyleUrl != styleUrl) {
                    lastLoadedStyleUrl = styleUrl
                    loadedStyle = null
                    map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
                        initMapLayers(style)
                        loadedStyle = style
                    }
                    return@AndroidView
                }

                val style = loadedStyle ?: return@AndroidView
                if (!animateRouteDraw) {
                    setRoutesOnStyle(style, parseRoutes(routes), 1f)
                }
                camera.latestStops = stops
                updateUserAndConeOnStyle(style, userLat, userLng, azimuthDeg)

                // ---- Kamera ----
                // Blok update ini terpanggil sangat sering (setiap data kompas), jadi kamera hanya
                // digerakkan kalau memang ada yang berubah. Zoom pilihan pengguna dipertahankan.
                val validStops = stops.filter { it.lat != 0.0 || it.lng != 0.0 }
                val paddingKey = paddingPx.joinToString(",")
                val stopsKey = validStops.joinToString("|") { "${it.id}:${it.lat},${it.lng}" }
                // Rute dan padding bisa datang/berubah setelah pembingkaian pertama (rute aktif dari
                // GPS, tinggi panel terukur). Pembingkaian diulang selama pengguna belum menyentuh peta.
                val fitExtrasKey = routesKey + "#" + paddingKey

                if (followUser && userLat != null && userLng != null) {
                    val recenter = !camera.wasFollowing || cameraRecenterTrigger != camera.recenterTrigger
                    val bearing = if (compassRotateMap) azimuthDeg.toDouble() else 0.0
                    val changed = recenter ||
                        camera.followLat.isNaN() ||
                        distanceMeters(camera.followLat, camera.followLng, userLat, userLng) >= FOLLOW_MIN_MOVE_M ||
                        bearingDelta(camera.followBearing, bearing) >= FOLLOW_MIN_BEARING_DEG ||
                        camera.followPaddingKey != paddingKey
                    if (changed) {
                        camera.followLat = userLat
                        camera.followLng = userLng
                        camera.followBearing = bearing
                        camera.followPaddingKey = paddingKey
                        val position = CameraPosition.Builder()
                            .target(LatLng(userLat, userLng))
                            .zoom(if (recenter && recenterZoom != null) recenterZoom else map.cameraPosition.zoom)
                            .bearing(bearing)
                            .padding(paddingPx[0], paddingPx[1], paddingPx[2], paddingPx[3])
                            .build()
                        map.animateCamera(CameraUpdateFactory.newCameraPosition(position), if (recenter) 400 else 350)
                    }
                    camera.wasFollowing = true
                    camera.recenterTrigger = cameraRecenterTrigger
                    // Tampilan sudah diatur oleh mode ikuti; jangan dibingkai ulang begitu mode ini
                    // dimatikan oleh gestur pengguna.
                    camera.stopsKey = stopsKey
                    camera.fitExtrasKey = fitExtrasKey
                    camera.userMoved = true
                } else {
                    // Mode ikuti mati, atau GPS belum ada: bingkai semua destinasi + rute, tapi hanya
                    // saat datanya berubah, supaya geseran/zoom pengguna tidak ditimpa.
                    camera.wasFollowing = false
                    camera.recenterTrigger = cameraRecenterTrigger
                    camera.followLat = Double.NaN
                    val stopsChanged = stopsKey != camera.stopsKey
                    val extrasChanged = fitExtrasKey != camera.fitExtrasKey
                    if (validStops.isNotEmpty() && (stopsChanged || (extrasChanged && !camera.userMoved))) {
                        camera.stopsKey = stopsKey
                        camera.fitExtrasKey = fitExtrasKey
                        camera.userMoved = false
                        fitStopsAndRoutes(map, validStops, parseRoutes(routes), paddingPx, boundsMarginPx)
                    }
                }
                updateStopsOnStyle(map, style, stops, clusterThresholdPx, camera)
            },
            modifier = Modifier.fillMaxSize()
        )

        if (!hasTomTomKey) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp, start = 16.dp, end = 16.dp)
            ) {
                Text(
                    text = "TOMTOM_MAP_API_KEY belum dikonfigurasi di Firebase — menampilkan peta demo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

private fun initMapLayers(style: Style) {
    style.addSource(GeoJsonSource(SRC_ROUTES))
    style.addLayer(
        LineLayer(LYR_ROUTES_CASING, SRC_ROUTES).withProperties(
            PropertyFactory.lineColor("#FFFFFF"),
            PropertyFactory.lineWidth(7.5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            PropertyFactory.lineOpacity(0.85f)
        )
    )
    style.addLayer(
        LineLayer(LYR_ROUTES, SRC_ROUTES).withProperties(
            PropertyFactory.lineColor(Expression.get("color")),
            PropertyFactory.lineWidth(5.0f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            PropertyFactory.lineOpacity(Expression.get("opacity"))
        )
    )

    style.addSource(GeoJsonSource(SRC_STOPS))
    style.addLayer(
        SymbolLayer(LYR_STOPS, SRC_STOPS).withProperties(
            PropertyFactory.iconImage(Expression.get("iconId")),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true)
        )
    )

    style.addImage(IMG_CONE, createHeadingConeBitmap())
    style.addImage(IMG_PUCK, createUserPuckBitmap())
    style.addSource(GeoJsonSource(SRC_USER))
    style.addLayer(
        SymbolLayer(LYR_USER_CONE, SRC_USER).withProperties(
            PropertyFactory.iconImage(IMG_CONE),
            PropertyFactory.iconRotate(Expression.get("azimuth")),
            PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true)
        )
    )
    style.addLayer(
        SymbolLayer(LYR_USER_PUCK, SRC_USER).withProperties(
            PropertyFactory.iconImage(IMG_PUCK),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true)
        )
    )
}

private class ParsedRoute(val route: MapRouteLine, val points: List<Point>)

private fun parseRoutes(routes: List<MapRouteLine>): List<ParsedRoute> =
    routes.mapNotNull { route ->
        val pts = GeoGeometryUtils.parsePolylineJson(route.encodedPolyline)
        if (pts.size >= 2) ParsedRoute(route, pts.map { Point.fromLngLat(it[1], it[0]) }) else null
    }

/**
 * Membingkai semua destinasi beserta garis rutenya (rute bisa memutar ke luar area destinasi),
 * di dalam area yang tidak tertutup [paddingPx] ditambah [marginPx].
 */
private fun fitStopsAndRoutes(
    map: MapLibreMap,
    stops: List<ItineraryStop>,
    routes: List<ParsedRoute>,
    paddingPx: DoubleArray,
    marginPx: Int
) {
    val points = stops.map { LatLng(it.lat, it.lng) } +
        routes.flatMap { r -> r.points.map { LatLng(it.latitude(), it.longitude()) } }
    val first = points.first()
    val isSinglePoint = points.all { it.latitude == first.latitude && it.longitude == first.longitude }
    if (isSinglePoint) {
        val position = CameraPosition.Builder()
            .target(first)
            .zoom(14.5)
            .bearing(0.0)
            .padding(paddingPx[0], paddingPx[1], paddingPx[2], paddingPx[3])
            .build()
        map.moveCamera(CameraUpdateFactory.newCameraPosition(position))
        return
    }
    val bounds = LatLngBounds.Builder().apply { points.forEach { include(it) } }.build()
    map.moveCamera(
        CameraUpdateFactory.newLatLngBounds(
            bounds,
            paddingPx[0].toInt() + marginPx,
            paddingPx[1].toInt() + marginPx,
            paddingPx[2].toInt() + marginPx,
            paddingPx[3].toInt() + marginPx
        )
    )
}

private fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
    val result = FloatArray(1)
    Location.distanceBetween(lat1, lng1, lat2, lng2, result)
    return result[0]
}

/** Selisih sudut terkecil (0–180°); NaN dianggap berbeda jauh. */
private fun bearingDelta(from: Double, to: Double): Double {
    if (from.isNaN()) return 180.0
    val d = abs(from - to) % 360.0
    return if (d > 180.0) 360.0 - d else d
}

/** Menggambar rute; [fraction] < 1 hanya menampilkan bagian awal tiap garis (untuk animasi). */
private fun setRoutesOnStyle(style: Style, routes: List<ParsedRoute>, fraction: Float) {
    val source = style.getSourceAs<GeoJsonSource>(SRC_ROUTES) ?: return
    val features = mutableListOf<Feature>()
    routes.forEach { parsed ->
        val all = parsed.points
        val count = if (fraction >= 1f) all.size else (all.size * fraction).toInt().coerceIn(2, all.size)
        val feat = Feature.fromGeometry(LineString.fromLngLats(if (count == all.size) all else all.subList(0, count)))
        val route = parsed.route
        val hex = MultiDayRouteHex[(route.dayNumber - 1).coerceAtLeast(0) % MultiDayRouteHex.size]
        feat.addStringProperty("color", hex)
        feat.addNumberProperty("opacity", if (route.isActiveSegment) 0.95f else 0.45f)
        features.add(feat)
    }
    source.setGeoJson(FeatureCollection.fromFeatures(features))
}

private fun updateStopsOnStyle(
    map: MapLibreMap,
    style: Style,
    stops: List<ItineraryStop>,
    clusterThresholdPx: Float,
    camera: CameraTracker
) {
    val source = style.getSourceAs<GeoJsonSource>(SRC_STOPS) ?: return
    val items = stops.mapIndexedNotNull { idx, stop ->
        if (stop.lat == 0.0 && stop.lng == 0.0) return@mapIndexedNotNull null
        val number = if (stop.order > 0) stop.order else idx + 1
        val screen = runCatching {
            map.projection.toScreenLocation(LatLng(stop.lat, stop.lng))
        }.getOrNull()
        if (screen != null) {
            StopClusterer.Item(number, stop.status, stop.lat, stop.lng, screen.x, screen.y)
        } else {
            StopClusterer.Item(number, stop.status, stop.lat, stop.lng)
        }
    }

    val clusters = StopClusterer.cluster(items, clusterThresholdPx, 50.0)
    val nextKey = clusters.joinToString("|") { "${it.key}@${"%.5f".format(it.lat)},${"%.5f".format(it.lng)}" }
    if (nextKey == camera.lastClusterKey) return
    camera.lastClusterKey = nextKey

    val features = mutableListOf<Feature>()
    clusters.forEach { cluster ->
        val iconId = if (cluster.items.size == 1) {
            val single = cluster.items[0]
            "stop_pin_${single.status}_${single.stopOrder}".also { id ->
                if (style.getImage(id) == null) {
                    style.addImage(id, createNumberedPinBitmap(single.stopOrder, single.status))
                }
            }
        } else {
            "cluster_pin_${cluster.key}".also { id ->
                if (style.getImage(id) == null) {
                    style.addImage(id, createClusterPinBitmap(cluster.items))
                }
            }
        }
        val feat = Feature.fromGeometry(Point.fromLngLat(cluster.lng, cluster.lat))
        feat.addStringProperty("iconId", iconId)
        features.add(feat)
    }
    source.setGeoJson(FeatureCollection.fromFeatures(features))
}

private fun updateUserAndConeOnStyle(
    style: Style,
    userLat: Double?,
    userLng: Double?,
    azimuthDeg: Float
) {
    val source = style.getSourceAs<GeoJsonSource>(SRC_USER) ?: return
    if (userLat == null || userLng == null) {
        source.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        return
    }
    val feat = Feature.fromGeometry(Point.fromLngLat(userLng, userLat))
    feat.addNumberProperty("azimuth", azimuthDeg)
    source.setGeoJson(FeatureCollection.fromFeature(feat))
}

private fun createNumberedPinBitmap(number: Int, status: String): Bitmap {
    val size = 84
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    val radius = 30f

    val fillColor = when (status) {
        StopStatus.ACTIVE -> android.graphics.Color.parseColor("#0D9488")
        StopStatus.DONE -> android.graphics.Color.parseColor("#10B981")
        StopStatus.SKIPPED -> android.graphics.Color.parseColor("#F59E0B")
        else -> android.graphics.Color.parseColor("#52525B")
    }

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, radius + 5f, borderPaint)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, radius, fillPaint)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 28f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(number.toString(), cx, textY, textPaint)
    return bmp
}

private fun stopStatusColor(status: String): Int = when (status) {
    StopStatus.ACTIVE -> android.graphics.Color.parseColor("#0D9488")
    StopStatus.DONE -> android.graphics.Color.parseColor("#10B981")
    StopStatus.SKIPPED -> android.graphics.Color.parseColor("#F59E0B")
    else -> android.graphics.Color.parseColor("#52525B")
}

private fun createClusterPinBitmap(items: List<StopClusterer.Item>): Bitmap {
    val count = items.size
    val size = when {
        count == 2 -> 124
        count == 3 -> 136
        else -> 144
    }
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    val outerRadius = size / 2f - 8f

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, outerRadius + 5f, borderPaint)

    val containerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#F4F4F5")
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, outerRadius, containerPaint)

    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#0D9488")
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }
    canvas.drawCircle(cx, cy, outerRadius - 1.5f, ringPaint)

    val slots: List<Pair<Float, Float>> = when (count) {
        2 -> listOf(
            Pair(cx - 22f, cy),
            Pair(cx + 22f, cy)
        )
        3 -> listOf(
            Pair(cx, cy - 20f),
            Pair(cx - 21f, cy + 17f),
            Pair(cx + 21f, cy + 17f)
        )
        else -> listOf(
            Pair(cx - 20f, cy - 20f),
            Pair(cx + 20f, cy - 20f),
            Pair(cx - 20f, cy + 20f),
            Pair(cx + 20f, cy + 20f)
        )
    }

    val badgeRadius = when (count) {
        2 -> 20f
        3 -> 19f
        else -> 18f
    }
    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = if (count <= 3) 22f else 20f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }

    val visibleCount = if (count > 4) 3 else count
    for (i in 0 until visibleCount) {
        val (bx, by) = slots[i]
        val entry = items[i]
        badgePaint.color = stopStatusColor(entry.status)
        canvas.drawCircle(bx, by, badgeRadius, badgePaint)
        val ty = by - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(entry.stopOrder.toString(), bx, ty, textPaint)
    }
    if (count > 4) {
        val (bx, by) = slots[3]
        badgePaint.color = android.graphics.Color.parseColor("#3F3F46")
        canvas.drawCircle(bx, by, badgeRadius, badgePaint)
        val ty = by - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText("+${count - 3}", bx, ty, textPaint)
    }
    return bmp
}

private fun createUserPuckBitmap(): Bitmap {
    val size = 56
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f

    val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, 18f, outer)

    val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#0D9488")
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, 12f, inner)
    return bmp
}

private fun createHeadingConeBitmap(): Bitmap {
    val size = 180
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    val radius = 84f

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            cx,
            cy,
            radius,
            intArrayOf(
                android.graphics.Color.argb(110, 13, 148, 136),
                android.graphics.Color.argb(0, 13, 148, 136)
            ),
            floatArrayOf(0.15f, 1.0f),
            Shader.TileMode.CLAMP
        )
        style = Paint.Style.FILL
    }

    // 60-degree cone pointing North (240 to 300 degrees in Android Canvas coordinates where 270 is up)
    val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
    val path = Path().apply {
        moveTo(cx, cy)
        arcTo(rect, 240f, 60f)
        close()
    }
    canvas.drawPath(path, paint)
    return bmp
}
