package com.example.fp_cabs.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Attractions
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Museum
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.domain.PlaceCategory
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.ui.theme.categoryHue
import java.util.Locale

// Ilustrasi kategori tempat: ikon berlatar warna kategori (palet ceria di Palette.kt).
// Dipakai di Rencana, Active Trip, dan Album sebagai "gambar" tiap destinasi.

/** Kategori sebuah destinasi; hasilnya diingat selama kategori & nama tidak berubah. */
@Composable
fun rememberPlaceCategory(stop: ItineraryStop): PlaceCategory =
    remember(stop.category, stop.name) { PlaceCategory.classify(stop.category, stop.name) }

/** Ikon untuk kategori; bandara memakai pesawat, transportasi lain memakai kereta/bus. */
fun PlaceCategory.icon(placeName: String? = null): ImageVector = when (this) {
    PlaceCategory.FOOD -> Icons.Rounded.Restaurant
    PlaceCategory.CAFE -> Icons.Rounded.LocalCafe
    PlaceCategory.NATURE -> Icons.Rounded.Park
    PlaceCategory.CULTURE -> Icons.Rounded.Museum
    PlaceCategory.SHOPPING -> Icons.Rounded.ShoppingBag
    PlaceCategory.ENTERTAINMENT -> Icons.Rounded.Attractions
    PlaceCategory.LODGING -> Icons.Rounded.Hotel
    PlaceCategory.TRANSPORT -> {
        val name = placeName.orEmpty().lowercase(Locale.ROOT)
        if ("bandara" in name || "airport" in name) Icons.Rounded.Flight else Icons.Rounded.DirectionsTransit
    }
    PlaceCategory.ATTRACTION -> Icons.Rounded.Explore
}

/**
 * Kotak ikon kategori (sudut membulat 30%), ukuran bawaan 40 dp.
 * Dekoratif secara bawaan karena nama tempat biasanya sudah tertulis di sebelahnya.
 */
@Composable
fun CategoryIcon(
    category: PlaceCategory,
    modifier: Modifier = Modifier,
    placeName: String? = null,
    size: Dp = 40.dp,
    contentDescription: String? = null
) {
    val hue = categoryHue(category)
    Box(
        modifier = modifier
            .size(size)
            .background(hue.container, RoundedCornerShape(30)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = category.icon(placeName),
            contentDescription = contentDescription,
            tint = hue.accent,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

/** Versi praktis untuk satu destinasi. */
@Composable
fun CategoryIcon(
    stop: ItineraryStop,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    contentDescription: String? = null
) {
    CategoryIcon(
        category = rememberPlaceCategory(stop),
        modifier = modifier,
        placeName = stop.name,
        size = size,
        contentDescription = contentDescription
    )
}

/** Label kategori berbentuk pil: ikon kecil + nama kategori ("Kuliner"). */
@Composable
fun CategoryChip(
    category: PlaceCategory,
    modifier: Modifier = Modifier,
    placeName: String? = null
) {
    val hue = categoryHue(category)
    Row(
        modifier = modifier
            .background(hue.container, CircleShape)
            .padding(start = 8.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = category.icon(placeName),
            contentDescription = null,
            tint = hue.accent,
            modifier = Modifier.size(14.dp)
        )
        Text(text = category.label, style = MaterialTheme.typography.labelMedium, color = hue.accent)
    }
}
