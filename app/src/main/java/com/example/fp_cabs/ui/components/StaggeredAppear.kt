package com.example.fp_cabs.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val STAGGER_MS = 70L
private const val MAX_STAGGERED_INDEX = 8
private const val APPEAR_MS = 260

/**
 * Elemen muncul memudar sambil naik sedikit, berurutan sesuai [index].
 * Hanya diputar sekali per [key] (disimpan dengan rememberSaveable), jadi menggulir kembali
 * ke elemen yang sama tidak mengulang animasi. Dilewati kalau animasi sistem dimatikan.
 */
@Composable
fun Modifier.staggeredAppear(key: String, index: Int): Modifier {
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
    var played by rememberSaveable(key) { mutableStateOf(reduceMotion) }
    val progress = remember(key) { Animatable(if (played) 1f else 0f) }
    val offsetPx = with(LocalDensity.current) { 12.dp.toPx() }

    LaunchedEffect(key) {
        if (!played) {
            delay(index.coerceIn(0, MAX_STAGGERED_INDEX) * STAGGER_MS)
            progress.animateTo(1f, tween(APPEAR_MS, easing = FastOutSlowInEasing))
            played = true
        }
    }

    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * offsetPx
    }
}
