package com.example.fp_cabs.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import com.example.fp_cabs.domain.GeoGeometryUtils
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.ui.theme.MultiDayRouteColors
import kotlin.math.cos
import kotlin.math.max

/** Satu hari perjalanan yang sudah diproyeksikan: titik destinasi dan garis rute (lng, lat). */
private class DayShape(val dayNumber: Int, val stops: List<Pair<Double, Double>>, val route: List<Pair<Double, Double>>)

/**
 * Gambar mini rute itinerary (tanpa peta, tanpa foto stok): garis rute per hari dengan warna hari
 * dan titik destinasi. Kalau koordinat belum cukup, digambar urutan destinasi secara abstrak.
 */
@Composable
fun RouteThumbnail(itinerary: Itinerary, modifier: Modifier = Modifier) {
    val days = remember(itinerary.id, itinerary.updatedAt) { buildDayShapes(itinerary) }
    val stopCount = itinerary.stops.size
    val background = MaterialTheme.colorScheme.surfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline
    val dotFill = MaterialTheme.colorScheme.surface

    Canvas(modifier = modifier.background(background)) {
        drawDotGrid(gridColor)

        val points = days.flatMap { it.stops + it.route }
        if (days.sumOf { it.stops.size } < 2 || points.isEmpty()) {
            drawAbstractRoute(stopCount, MultiDayRouteColors.first(), dotFill)
            return@Canvas
        }

        // Proyeksi sederhana: lng dikali cos(lat) supaya bentuknya tidak gepeng.
        val meanLat = points.map { it.second }.average()
        val lngScale = cos(Math.toRadians(meanLat))
        val xs = points.map { it.first * lngScale }
        val ys = points.map { it.second }
        val minX = xs.min(); val maxX = xs.max()
        val minY = ys.min(); val maxY = ys.max()
        val pad = 20.dp.toPx()
        val spanX = max(maxX - minX, 1e-6)
        val spanY = max(maxY - minY, 1e-6)
        val scale = minOf((size.width - pad * 2) / spanX, (size.height - pad * 2) / spanY)
        val offsetX = (size.width - spanX * scale) / 2
        val offsetY = (size.height - spanY * scale) / 2

        fun project(p: Pair<Double, Double>) = Offset(
            x = (offsetX + (p.first * lngScale - minX) * scale).toFloat(),
            // Lintang makin besar = makin ke atas.
            y = (offsetY + (maxY - p.second) * scale).toFloat()
        )

        days.forEach { day ->
            val color = MultiDayRouteColors[(day.dayNumber - 1).coerceIn(0, MultiDayRouteColors.lastIndex)]
            val line = day.route.takeIf { it.size >= 2 } ?: day.stops
            if (line.size >= 2) {
                val path = Path().apply {
                    line.forEachIndexed { i, p ->
                        val o = project(p)
                        if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
                    }
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            day.stops.forEach { p ->
                val o = project(p)
                drawCircle(color = dotFill, radius = 5.dp.toPx(), center = o)
                drawCircle(color = color, radius = 5.dp.toPx(), center = o, style = Stroke(width = 2.5.dp.toPx()))
            }
        }
    }
}

private fun buildDayShapes(itinerary: Itinerary): List<DayShape> {
    return itinerary.stops
        // Lokasi yang gagal di-geocode diberi koordinat pusat kota, jadi tidak ikut digambar.
        .filter { it.isGeocodeVerified() && (it.lat != 0.0 || it.lng != 0.0) }
        .groupBy { it.dayNumber }
        .toSortedMap()
        .map { (day, stops) ->
            val route = GeoGeometryUtils.parsePolylineJson(itinerary.dayRoutes[day.toString()]?.encodedPolyline)
                .map { Pair(it[1], it[0]) }
            DayShape(
                dayNumber = day,
                stops = stops.sortedBy { it.order }.map { Pair(it.lng, it.lat) },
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
