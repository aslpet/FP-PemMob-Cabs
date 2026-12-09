package com.example.fp_cabs.ui.chat

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private const val SPARK_RAYS = 6

/**
 * Tanda "AI sedang bekerja": bintang kecil enam sinar yang berputar pelan, dengan sinar yang
 * memanjang-memendek bergiliran seperti berkelip. Digambar di Canvas (bukan glyph font), dan
 * nilai animasinya hanya dibaca saat menggambar, jadi tidak memicu recomposition.
 */
@Composable
internal fun ThinkingSpark(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val transition = rememberInfiniteTransition(label = "spark")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3_600, easing = LinearEasing)),
        label = "spark_spin"
    )
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1_200, easing = LinearEasing)),
        label = "spark_phase"
    )
    Canvas(modifier = modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        val stroke = radius * 0.28f
        val inner = radius * 0.14f
        rotate(spin) {
            for (i in 0 until SPARK_RAYS) {
                // Gelombang 0..1 yang berjalan mengelilingi sinar-sinarnya.
                val wave = (sin(phase - i * (2 * PI / SPARK_RAYS).toFloat()) + 1f) / 2f
                val length = radius * (0.5f + 0.5f * wave) - stroke / 2f
                rotate(i * 360f / SPARK_RAYS) {
                    drawLine(
                        color = color.copy(alpha = 0.5f + 0.5f * wave),
                        start = Offset(center.x, center.y - inner),
                        end = Offset(center.x, center.y - length),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}
