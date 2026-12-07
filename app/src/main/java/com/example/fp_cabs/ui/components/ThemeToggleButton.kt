package com.example.fp_cabs.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.ui.theme.LocalIsDarkTheme
import com.example.fp_cabs.ui.theme.LocalThemeReveal

/**
 * Tombol ganti tema: matahari saat tema terang, bulan saat tema gelap. Ketukan memicu animasi
 * gelombang dari tengah tombol ini (lihat ThemeRevealHost).
 *
 * @param onSetDarkTheme dipanggil dengan true untuk tema gelap, false untuk tema terang.
 */
@Composable
fun ThemeToggleButton(onSetDarkTheme: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val isDark = LocalIsDarkTheme.current
    val reveal = LocalThemeReveal.current
    val cabsColors = LocalCabsColors.current
    var centerInRoot by remember { mutableStateOf(Offset.Zero) }

    Surface(
        onClick = {
            val target = !isDark
            if (reveal != null) {
                reveal.reveal(centerInRoot) { onSetDarkTheme(target) }
            } else {
                onSetDarkTheme(target)
            }
        },
        enabled = reveal?.isAnimating != true,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .size(48.dp)
            .onGloballyPositioned { centerInRoot = it.boundsInRoot().center }
    ) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = isDark,
                transitionSpec = {
                    (fadeIn(tween(220, delayMillis = 90)) +
                        scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy), initialScale = 0.4f))
                        .togetherWith(fadeOut(tween(120)) + scaleOut(tween(150), targetScale = 0.4f))
                },
                label = "theme_icon"
            ) { dark ->
                Icon(
                    imageVector = if (dark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                    contentDescription = if (dark) "Ganti ke tema terang" else "Ganti ke tema gelap",
                    tint = if (dark) cabsColors.aiAccent else cabsColors.warning,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
