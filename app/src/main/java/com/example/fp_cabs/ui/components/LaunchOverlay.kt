package com.example.fp_cabs.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Batas menunggu GIF dimuat; lewat dari ini layar pembuka tetap lanjut dengan logo diam. */
private const val GIF_TIMEOUT_MS = 700L
private const val STILL_LOGO_MS = 300L
private const val EXIT_MS = 320

/**
 * Layar pembuka: menyambung splash sistem (logo diam) dengan logo yang berjalan satu putaran, lalu
 * keluar ke kanan. Layar pertama aplikasi sudah dimuat di belakangnya, jadi waktunya terpakai.
 * Kalau animasi sistem dimatikan, logo hanya tampil sekilas tanpa bergerak.
 */
@Composable
fun LaunchOverlay(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val gifReady = remember { CompletableDeferred<Unit>() }
    val exit = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            delay(STILL_LOGO_MS)
        } else {
            val walking = withTimeoutOrNull(GIF_TIMEOUT_MS) { gifReady.await() } != null
            if (walking) delay(WALK_CYCLE_MS)
            exit.animateTo(1f, tween(EXIT_MS, easing = FastOutLinearInEasing))
        }
        onFinished()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - exit.value }
            .background(MaterialTheme.colorScheme.background)
            // Sentuhan tidak boleh tembus ke layar yang masih tertutup.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            }
    ) {
        CabsWalkingLogo(
            playing = !reduceMotion,
            onReady = { gifReady.complete(Unit) },
            modifier = Modifier
                .size(190.dp)
                .graphicsLayer { translationX = exit.value * 120.dp.toPx() }
        )
    }
}
