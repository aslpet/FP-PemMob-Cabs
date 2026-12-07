package com.example.fp_cabs.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.fp_cabs.CabsApp
import com.example.fp_cabs.domain.GeoGeometryUtils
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = LocalIsDarkTheme.current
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
    var lastBoundsKey by remember { mutableStateOf("") }
    var lastRecenterTrigger by remember { mutableStateOf(0) }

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
                updateStopsOnStyle(style, stops)
                updateUserAndConeOnStyle(style, userLat, userLng, azimuthDeg)

                // Camera handling
                if (followUser && userLat != null && userLng != null) {
                    val builder = CameraPosition.Builder()
                        .target(LatLng(userLat, userLng))
                        .zoom(16.0)
                    if (compassRotateMap) {
                        builder.bearing(azimuthDeg.toDouble())
                    } else {
                        builder.bearing(0.0)
                    }
                    map.animateCamera(CameraUpdateFactory.newCameraPosition(builder.build()), 350)
                } else if (cameraRecenterTrigger != lastRecenterTrigger && userLat != null && userLng != null) {
                    lastRecenterTrigger = cameraRecenterTrigger
                    map.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(LatLng(userLat, userLng), 16.0),
                        400
                    )
                } else if (!followUser) {
                    val validStops = stops.filter { it.lat != 0.0 || it.lng != 0.0 }
                    val key = validStops.joinToString("|") { "${it.id}:${it.lat},${it.lng}" }
                    if (validStops.isNotEmpty() && key != lastBoundsKey) {
                        lastBoundsKey = key
                        if (validStops.size == 1) {
                            val s = validStops.first()
                            map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(s.lat, s.lng), 14.5))
                        } else {
                            val boundsBuilder = LatLngBounds.Builder()
                            validStops.forEach { boundsBuilder.include(LatLng(it.lat, it.lng)) }
                            map.moveCamera(CameraUpdateFactory.newLatLngBounds(boundsBuilder.build(), 110))
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (!hasTomTomKey) {
            Surface(
                shape = RoundedCornerShape(12.dp),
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

private fun updateStopsOnStyle(style: Style, stops: List<ItineraryStop>) {
    val source = style.getSourceAs<GeoJsonSource>(SRC_STOPS) ?: return
    val features = mutableListOf<Feature>()
    stops.forEachIndexed { idx, stop ->
        if (stop.lat == 0.0 && stop.lng == 0.0) return@forEachIndexed
        val number = if (stop.order > 0) stop.order else idx + 1
        val iconId = "stop_pin_${stop.status}_$number"
        if (style.getImage(iconId) == null) {
            style.addImage(iconId, createNumberedPinBitmap(number, stop.status))
        }
        val feat = Feature.fromGeometry(Point.fromLngLat(stop.lng, stop.lat))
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
