package com.example.fp_cabs.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale

// ---- Shared element antar layar ----
// AppNavGraph membungkus NavHost dengan SharedTransitionLayout lalu menyediakan dua scope di
// bawah ini. Di luar graph (mis. DesignPreviewActivity) keduanya null dan modifier tidak berbuat apa-apa.

/** Durasi transisi bersama; sedikit lebih lama dari slide biasa supaya perpindahan bentuknya terbaca. */
const val SHARED_TRANSITION_MS = 380
private const val SHARED_CROSSFADE_MS = SHARED_TRANSITION_MS * 2 / 5

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** Scope animasi milik tujuan navigasi yang sedang digambar (dari lambda `composable {}`). */
val LocalNavAnimatedVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Kunci yang dipakai berpasangan di layar asal dan layar tujuan. */
object SharedKeys {
    /** Tile rencana di Album ↔ seluruh layar Itinerary. */
    fun planContainer(itineraryId: String) = "plan-container/$itineraryId"

    /** Kartu kenangan di Album ↔ sampul di Recap. */
    fun recapHero(itineraryId: String) = "recap-hero/$itineraryId"
}

/**
 * Container transform: batas elemen ini beranimasi ke elemen berkunci sama di layar lain,
 * sementara isinya saling memudar. [scaleContent] = true menskalakan isi yang tetap diukur
 * pada ukuran akhirnya (cocok untuk satu layar penuh); false mengukur ulang isi di setiap frame.
 *
 * Tidak berefek kalau [key] null, kalau dipakai di luar AppNavGraph, atau kalau animasi sistem dimatikan.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedContainer(key: String?, shape: Shape, scaleContent: Boolean = false): Modifier {
    val transitionScope = LocalSharedTransitionScope.current
    val visibilityScope = LocalNavAnimatedVisibilityScope.current
    val reduceMotion = rememberReduceMotion()
    if (key == null || transitionScope == null || visibilityScope == null || reduceMotion) return this

    return with(transitionScope) {
        this@sharedContainer.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibilityScope,
            // Isi lama dan baru saling memudar di awal animasi (tanpa jeda, supaya kontainer tidak
            // pernah kosong); sisanya isi baru yang sudah utuh membesar ke posisi akhirnya.
            enter = fadeIn(tween(SHARED_CROSSFADE_MS)),
            exit = fadeOut(tween(SHARED_CROSSFADE_MS)),
            boundsTransform = SharedBoundsTransform,
            resizeMode = if (scaleContent) {
                SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.Center)
            } else {
                SharedTransitionScope.ResizeMode.RemeasureToBounds
            },
            clipInOverlayDuringTransition = OverlayClip(shape)
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
private val SharedBoundsTransform = BoundsTransform { _, _ ->
    tween(SHARED_TRANSITION_MS, easing = FastOutSlowInEasing)
}
