package com.example.fp_cabs.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.fp_cabs.ui.theme.LocalIsDarkTheme

/**
 * Kilau yang bergerak miring dari kiri ke kanan di atas warna surfaceVariant, penanda bahwa
 * isi sedang dimuat. Kalau animasi sistem dimatikan, hanya warna dasar yang digambar.
 */
@Composable
fun Modifier.shimmer(): Modifier {
    // Sedikit lebih gelap dari surfaceVariant supaya kerangka tetap terlihat di atas latar terang.
    val base = lerp(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.outline, 0.6f)
    val highlight = lerp(base, MaterialTheme.colorScheme.surface, if (LocalIsDarkTheme.current) 0.35f else 0.85f)
    if (rememberReduceMotion()) return this.drawBehind { drawRect(base) }

    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer_progress"
    )
    return this.drawBehind {
        val band = size.width.coerceAtLeast(size.height) * 0.6f
        val x = -band + (size.width + band * 2) * progress
        drawRect(base)
        drawRect(
            Brush.linearGradient(
                colors = listOf(base, highlight, base),
                start = Offset(x - band, 0f),
                end = Offset(x, size.height)
            )
        )
    }
}

/** Satu balok kerangka (teks, kartu, foto) berbentuk [shape]. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.extraSmall) {
    Box(modifier = modifier.clip(shape).shimmer())
}

/** Pembungkus kerangka satu layar: dibaca pembaca layar sebagai "Memuat…" sekali saja. */
@Composable
fun SkeletonScreen(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "Memuat…" }) {
        content()
    }
}
