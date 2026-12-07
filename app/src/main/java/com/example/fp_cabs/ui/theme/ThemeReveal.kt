package com.example.fp_cabs.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

/**
 * Pengganti tema dengan efek "gelombang": tampilan lama difoto, tema diganti, lalu tema baru
 * terbuka dalam lingkaran yang membesar dari titik ketukan dengan tepi yang lembut.
 */
@Stable
class ThemeRevealState internal constructor(
    private val scope: CoroutineScope,
    private val onReveal: suspend (center: Offset, applyThemeChange: () -> Unit) -> Unit
) {
    var isAnimating by mutableStateOf(false)
        internal set

    /** [center] dalam koordinat root (misalnya dari boundsInRoot). */
    fun reveal(center: Offset, applyThemeChange: () -> Unit) {
        if (isAnimating) return
        scope.launch { onReveal(center, applyThemeChange) }
    }
}

/** Null kalau tidak ada [ThemeRevealHost] di atasnya; pemanggil cukup mengganti tema langsung. */
val LocalThemeReveal = staticCompositionLocalOf<ThemeRevealState?> { null }

private val RevealEasing = CubicBezierEasing(0.33f, 0f, 0.15f, 1f)
private const val RevealDurationMs = 750

/**
 * Pasang di luar [CabsTheme] (paling atas), supaya foto tampilan lama tetap memakai warna lama
 * selama tema baru sudah aktif di bawahnya.
 */
@Composable
fun ThemeRevealHost(content: @Composable () -> Unit) {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val featherPx = with(LocalDensity.current) { 56.dp.toPx() }

    var snapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    var center by remember { mutableStateOf(Offset.Zero) }
    val radius = remember { Animatable(0f) }

    val state = remember {
        lateinit var self: ThemeRevealState
        self = ThemeRevealState(scope) { tapCenter, applyThemeChange ->
            self.isAnimating = true
            try {
                val bitmap = layer.toImageBitmap()
                center = tapCenter
                radius.snapTo(0f)
                snapshot = bitmap
                // Pastikan foto lama sudah tergambar sebelum tema diganti, supaya tidak berkedip.
                withFrameNanos { }
                applyThemeChange()
                withFrameNanos { }

                val w = bitmap.width.toFloat()
                val h = bitmap.height.toFloat()
                val farthest = maxOf(
                    hypot(tapCenter.x, tapCenter.y),
                    hypot(w - tapCenter.x, tapCenter.y),
                    hypot(tapCenter.x, h - tapCenter.y),
                    hypot(w - tapCenter.x, h - tapCenter.y)
                )
                radius.animateTo(
                    targetValue = farthest + featherPx,
                    animationSpec = tween(RevealDurationMs, easing = RevealEasing)
                )
            } finally {
                snapshot = null
                self.isAnimating = false
            }
        }
        self
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                }
        ) {
            CompositionLocalProvider(LocalThemeReveal provides state) {
                content()
            }
        }

        snapshot?.let { image ->
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    // Offscreen supaya BlendMode.DstOut hanya melubangi foto, bukan layar di bawahnya.
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            ) {
                val r = radius.value
                drawImage(image)
                if (r > 0f) {
                    // Bagian dalam lingkaran dilubangi penuh, tepinya memudar seperti riak air.
                    val solidUntil = max(0f, (r - featherPx) / r)
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to Color.Black,
                            solidUntil to Color.Black,
                            1f to Color.Transparent,
                            center = center,
                            radius = r
                        ),
                        radius = r,
                        center = center,
                        blendMode = BlendMode.DstOut
                    )
                }
            }
        }
    }
}
