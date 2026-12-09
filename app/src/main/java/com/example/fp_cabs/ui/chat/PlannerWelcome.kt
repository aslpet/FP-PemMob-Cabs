package com.example.fp_cabs.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.ui.components.pressScale
import com.example.fp_cabs.ui.components.staggeredAppear
import com.example.fp_cabs.ui.theme.LocalCabsColors

/**
 * Tampilan awal Planner sebelum ada obrolan: logo dan sapaan di tengah, lalu pilihan permintaan
 * siap-ketuk di bawah, dekat kotak tulis (pola aplikasi chat AI).
 */
@Composable
fun PlannerWelcome(
    prompts: List<String>,
    showGpsOption: Boolean,
    isLocating: Boolean,
    onPromptClick: (String) -> Unit,
    onGpsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Logo & sapaan masuk dengan pegas lembut.
    val intro = remember { Animatable(0f) }
    LaunchedEffect(Unit) { intro.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow)) }

    // Tinggi minimal = layar, supaya Spacer berbobot bisa menaruh sapaan di tengah dan pilihan di
    // bawah; kalau layar pendek (keyboard terbuka), isinya tetap bisa digulir.
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .heightIn(min = maxHeight)
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp)
    ) {
        Spacer(Modifier.weight(1f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = intro.value.coerceIn(0f, 1f)
                    translationY = (1f - intro.value) * 24.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CabsLogo(size = 44.dp)
            Text(
                text = "Mau jalan-jalan ke mana?",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.weight(1f))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            var index = 0
            if (showGpsOption) {
                PromptRow(
                    text = if (isLocating) "Mencari lokasimu…" else "Mulai dari lokasiku sekarang",
                    icon = Icons.Rounded.MyLocation,
                    emphasized = true,
                    enabled = !isLocating,
                    loading = isLocating,
                    onClick = onGpsClick,
                    modifier = Modifier.staggeredAppear(key = "welcome_gps", index = index++)
                )
            }
            prompts.forEach { prompt ->
                PromptRow(
                    text = prompt,
                    icon = Icons.Rounded.TravelExplore,
                    enabled = !isLocating,
                    onClick = { onPromptClick(prompt) },
                    modifier = Modifier.staggeredAppear(key = "welcome_$prompt", index = index++)
                )
            }
        }
    }
    }
}

@Composable
private fun PromptRow(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val press = remember { MutableInteractionSource() }
    Surface(
        interactionSource = press,
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        color = if (emphasized) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (emphasized) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
            .pressScale(press)
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (loading) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = LocalCabsColors.current.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
