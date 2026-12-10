package com.example.fp_cabs.ui.components

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil.decode.DataSource
import coil.imageLoader
import coil.network.HttpException
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Size
import com.example.fp_cabs.CabsApp
import com.example.fp_cabs.domain.GeoGeometryUtils
import com.example.fp_cabs.domain.MapTileViewport
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.ui.theme.LocalIsDarkTheme
import com.example.fp_cabs.ui.theme.MultiDayRouteColors
import kotlin.math.floor
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Satu hari perjalanan: titik destinasi dan garis rute, masing-masing {lng, lat}. */
private class DayShape(val dayNumber: Int, val stops: List<DoubleArray>, val route: List<DoubleArray>)

/** Potongan peta yang sudah termuat; [alpha] naik ke 1 begitu potongannya siap. */
private class TileImage(val tile: MapTileViewport.Tile, val image: ImageBitmap, val alpha: Animatable<Float, AnimationVector1D>)

private val RoutePadding = 28.dp

/** Lebar minimum untuk menampilkan atribusi peta; di tile kecil teksnya tidak terbaca. */
private val AttributionMinWidth = 200.dp

/** Jeda sebelum tile dimuat ulang saat ukurannya masih berubah (mis. animasi kartu membesar). */
private const val RESIZE_SETTLE_MS = 180L

/** Lapisan tipis di atas peta supaya label dan ikonnya tidak bersaing dengan garis rute. */
private const val MAP_VEIL_ALPHA = 0.28f

/**
 * Peta mini perjalanan: potongan peta TomTom (terang/gelap mengikuti tema) dengan garis rute per hari
 * dan titik destinasi di atasnya. Selama peta belum termuat, atau saat offline, latarnya titik-titik.
 * Kalau belum ada destinasi yang punya koordinat, digambar urutan destinasi secara abstrak.
 */
@Composable
fun RouteThumbnail(itinerary: Itinerary, modifier: Modifier = Modifier) {
    val days = remember(itinerary.id, itinerary.updatedAt) { buildDayShapes(itinerary) }
    val points = remember(days) { days.flatMap { it.stops + it.route } }
    val stopCount = itinerary.stops.size
    val background = MaterialTheme.colorScheme.surfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline
    val dotFill = MaterialTheme.colorScheme.surface

    val density = LocalDensity.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    val viewport = remember(points, size, density) {
        MapTileViewport.fit(
            points,
            size.width.toDouble(),
            size.height.toDouble(),
            with(density) { RoutePadding.toPx() }.toDouble(),
            density.density.toDouble()
        )
    }
    val tiles = rememberMapTiles(viewport)

    Box(modifier = modifier.background(background).onSizeChanged { size = it }) {
        Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
            drawDotGrid(gridColor)
            if (viewport == null) {
                if (points.isEmpty()) drawAbstractRoute(stopCount, MultiDayRouteColors.first(), dotFill)
                return@Canvas
            }

            tiles.forEach { loaded ->
                val left = viewport.tileLeft(loaded.tile)
                val top = viewport.tileTop(loaded.tile)
                val side = viewport.tileSize(loaded.tile)
                // Tepi dibulatkan ke piksel yang sama di kedua tile, supaya tidak ada celah garis.
                val x = floor(left).toInt()
                val y = floor(top).toInt()
                drawImage(
                    image = loaded.image,
                    dstOffset = IntOffset(x, y),
                    dstSize = IntSize(floor(left + side).toInt() - x, floor(top + side).toInt() - y),
                    alpha = loaded.alpha.value,
                    filterQuality = FilterQuality.Medium
                )
            }

            if (tiles.isNotEmpty()) drawRect(background, alpha = MAP_VEIL_ALPHA)

            val paths = days.map { day ->
                val color = MultiDayRouteColors[(day.dayNumber - 1).coerceIn(0, MultiDayRouteColors.lastIndex)]
                val line = day.route.takeIf { it.size >= 2 } ?: day.stops
                val path = Path()
                line.forEachIndexed { i, p ->
                    val x = viewport.xOf(p[0])
                    val y = viewport.yOf(p[1])
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                color to path
            }
            // Garis tepi di bawah semua rute, supaya rute tetap terbaca di atas jalan dan label peta.
            paths.forEach { (_, path) ->
                drawPath(path, dotFill, style = Stroke(6.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            paths.forEach { (color, path) ->
                drawPath(path, color, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            days.forEach { day ->
                val color = MultiDayRouteColors[(day.dayNumber - 1).coerceIn(0, MultiDayRouteColors.lastIndex)]
                day.stops.forEach { p ->
                    val o = Offset(viewport.xOf(p[0]), viewport.yOf(p[1]))
                    drawCircle(color = dotFill, radius = 6.dp.toPx(), center = o)
                    drawCircle(color = color, radius = 5.dp.toPx(), center = o, style = Stroke(width = 2.5.dp.toPx()))
                }
            }
        }

        if (tiles.isNotEmpty() && with(density) { size.width.toDp() } >= AttributionMinWidth) {
            Text(
                text = "© TomTom",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f), CircleShape)
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
    }
}

/**
 * Memuat tile yang menutupi [viewport] lewat Coil (memori dan disk). Tiap potongan dimunculkan halus
 * begitu siap. Kosong selama belum ada yang termuat, atau kalau kunci peta kosong / semua tile gagal.
 */
@Composable
private fun rememberMapTiles(viewport: MapTileViewport?): List<TileImage> {
    val context = LocalContext.current
    val app = context.applicationContext as? CabsApp ?: return emptyList()
    val config by app.apiConfigManager.configLiveData.observeAsState()
    val apiKey = config?.tomTomMapApiKey.orEmpty()
    val style = if (LocalIsDarkTheme.current) "night" else "main"
    val wanted = remember(viewport) { viewport?.tiles().orEmpty() }
    // Daftar baru tiap ganti tema, supaya peta terang tidak tertinggal di mode gelap.
    val loaded = remember(style) { mutableStateListOf<TileImage>() }

    LaunchedEffect(wanted, style, apiKey) {
        if (wanted.isEmpty() || apiKey.isBlank()) return@LaunchedEffect
        if (loaded.isNotEmpty()) delay(RESIZE_SETTLE_MS)
        coroutineScope {
            wanted.filter { tile -> loaded.none { it.tile == tile } }.forEach { tile ->
                launch {
                    val result = loadTile(context, tile, style, apiKey) ?: return@launch
                    // Dari cache memori (mis. kartu digulir kembali ke layar): langsung tampil.
                    val fromMemory = result.dataSource == DataSource.MEMORY_CACHE
                    val alpha = Animatable(if (fromMemory) 1f else 0f)
                    loaded += TileImage(tile, result.drawable.toBitmap().asImageBitmap(), alpha)
                    alpha.animateTo(1f, tween(400))
                }
            }
        }
        // Tile dari ukuran sebelumnya baru dibuang setelah penggantinya tampil.
        if (loaded.any { it.tile in wanted }) loaded.removeAll { it.tile !in wanted }
    }
    return loaded
}

private suspend fun loadTile(
    context: Context,
    tile: MapTileViewport.Tile,
    style: String,
    apiKey: String
): SuccessResult? {
    val path = "basic/$style/${tile.z}/${tile.x}/${tile.y}.png"
    // Kunci cache tanpa API key, supaya cache tetap terpakai kalau kuncinya diganti.
    val cacheKey = "tomtom-512/$path"
    val request = ImageRequest.Builder(context)
        .data("https://api.tomtom.com/map/1/tile/$path?tileSize=512&view=Unified&key=${Uri.encode(apiKey)}")
        .memoryCacheKey(cacheKey)
        .diskCacheKey(cacheKey)
        .size(Size.ORIGINAL)
        .allowHardware(true)
        .build()
    val result = context.imageLoader.execute(request)
    if (result is ErrorResult) {
        // Pesan HttpException hanya berisi kode status; URL (berisi kunci) tidak ikut dicatat.
        Log.w("RouteThumbnail", "Map tile $tile failed: ${result.throwable.javaClass.simpleName} ${(result.throwable as? HttpException)?.response?.code ?: ""}")
    }
    return result as? SuccessResult
}

private fun buildDayShapes(itinerary: Itinerary): List<DayShape> {
    return itinerary.stops
        // Lokasi yang gagal di-geocode diberi koordinat pusat kota, jadi tidak ikut digambar.
        .filter { it.isGeocodeVerified() && (it.lat != 0.0 || it.lng != 0.0) }
        .groupBy { it.dayNumber }
        .toSortedMap()
        .map { (day, stops) ->
            val route = GeoGeometryUtils.parsePolylineJson(itinerary.dayRoutes[day.toString()]?.encodedPolyline)
                .map { doubleArrayOf(it[1], it[0]) }
            DayShape(
                dayNumber = day,
                stops = stops.sortedBy { it.order }.map { doubleArrayOf(it.lng, it.lat) },
                route = route
            )
        }
}

private fun DrawScope.drawDotGrid(color: Color) {
    val step = 14.dp.toPx()
    val radius = 1.dp.toPx()
    var y = step / 2
    while (y < size.height) {
        var x = step / 2
        while (x < size.width) {
            drawCircle(color = color, radius = radius, center = Offset(x, y))
            x += step
        }
        y += step
    }
}

private fun DrawScope.drawAbstractRoute(stopCount: Int, color: Color, dotFill: Color) {
    val count = stopCount.coerceIn(2, 6)
    val pad = 28.dp.toPx()
    val usable = size.width - pad * 2
    val centerY = size.height / 2
    val points = (0 until count).map { i ->
        // Zig-zag kecil supaya terlihat seperti rute, bukan garis lurus.
        val wave = if (i % 2 == 0) -1f else 1f
        Offset(pad + usable * i / (count - 1), centerY + wave * size.height * 0.12f)
    }
    for (i in 0 until points.lastIndex) {
        drawLine(
            color = color,
            start = points[i],
            end = points[i + 1],
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))
        )
    }
    points.forEach { o ->
        drawCircle(color = dotFill, radius = 5.dp.toPx(), center = o)
        drawCircle(color = color, radius = 5.dp.toPx(), center = o, style = Stroke(width = 2.5.dp.toPx()))
    }
}
