package com.example.fp_cabs.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.ui.components.DayFilterChips
import com.example.fp_cabs.ui.components.MapLibreMapView
import com.example.fp_cabs.ui.components.MapRouteLine
import java.util.Locale

@Composable
fun MapPreviewTab(
    itinerary: Itinerary,
    selectedMapDay: Int,
    onSelectMapDay: (Int) -> Unit
) {
    val stopsToDisplay = if (selectedMapDay == 0) {
        itinerary.stops
    } else {
        itinerary.stops.filter { it.dayNumber == selectedMapDay }
    }

    val routesToDisplay = if (selectedMapDay == 0) {
        itinerary.dayRoutes.values.map { dr ->
            MapRouteLine(
                dayNumber = dr.dayNumber,
                encodedPolyline = dr.encodedPolyline,
                isActiveSegment = true
            )
        }
    } else {
        val dr = itinerary.dayRoutes[selectedMapDay.toString()]
        if (dr != null) {
            listOf(MapRouteLine(dr.dayNumber, dr.encodedPolyline, true))
        } else {
            emptyList()
        }
    }

    val summaryDistKm = if (selectedMapDay == 0) {
        itinerary.totalDistanceMeters / 1000.0
    } else {
        (itinerary.dayRoutes[selectedMapDay.toString()]?.distanceMeters ?: 0) / 1000.0
    }
    val summaryDurMin = if (selectedMapDay == 0) {
        itinerary.totalDurationSeconds / 60
    } else {
        (itinerary.dayRoutes[selectedMapDay.toString()]?.durationSeconds ?: 0) / 60
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MapLibreMapView(
            stops = stopsToDisplay,
            routes = routesToDisplay,
            followUser = false,
            modifier = Modifier.fillMaxSize()
        )

        if (itinerary.totalDays > 1) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
            ) {
                DayFilterChips(
                    totalDays = itinerary.totalDays,
                    selectedDay = selectedMapDay,
                    onSelectDay = onSelectMapDay,
                    includeAllOption = true
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SummaryMetric(
                    label = "Destinasi",
                    value = "${stopsToDisplay.size} titik"
                )
                SummaryMetric(
                    label = "Total Jarak",
                    value = String.format(Locale.US, "%.1f km", summaryDistKm)
                )
                SummaryMetric(
                    label = "Est. Tempuh",
                    value = "$summaryDurMin mnt"
                )
            }
        }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
