package com.example.fp_cabs.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.fp_cabs.CabsApp
import com.example.fp_cabs.data.repository.PlacePhotoRepository
import com.example.fp_cabs.model.ItineraryStop

/**
 * URL foto sebuah destinasi (Wikipedia, Commons, atau Openverse), atau null kalau belum ada / tidak ditemukan.
 * Hasil yang sudah pernah dicek langsung tersedia tanpa menunggu jaringan.
 */
@Composable
fun rememberPlacePhotoUrl(stop: ItineraryStop): String? {
    val repository = (LocalContext.current.applicationContext as? CabsApp)?.placePhotoRepository
        ?: return null
    val name = stop.name
    val lat = stop.lat
    val lng = stop.lng
    if (name.isBlank()) return null
    val url by produceState(
        initialValue = repository.peek(name, lat, lng)?.takeIf { it.isNotEmpty() },
        name, lat, lng
    ) {
        if (value == null && repository.peek(name, lat, lng) == null) {
            repository.find(name, lat, lng) { found -> value = found }
        }
    }
    return url
}

/** Kredit foto [url] milik [stop] (penulis & lisensi), atau null. Dibaca dari cache repository. */
@Composable
fun rememberPlacePhotoCredit(stop: ItineraryStop, url: String?): String? {
    val repository = (LocalContext.current.applicationContext as? CabsApp)?.placePhotoRepository
        ?: return null
    if (url == null) return null
    return remember(url, stop.name, stop.lat, stop.lng) { repository.peekCredit(stop.name, stop.lat, stop.lng) }
}

/** Foto tempat yang memudar masuk saat selesai dimuat. */
@Composable
fun PlacePhotoImage(url: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(url)
            .addHeader("User-Agent", PlacePhotoRepository.USER_AGENT)
            .crossfade(350)
            .build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}
