package com.example.fp_cabs.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.ui.components.CabsLogo
import com.example.fp_cabs.ui.theme.LocalCabsColors

/**
 * Tampilan awal Planner sebelum ada obrolan: menjelaskan apa yang bisa dilakukan dan memberi
 * contoh permintaan yang tinggal diketuk, menggantikan gelembung sapaan panjang.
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
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        CabsLogo(size = 56.dp)
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "Mau jalan-jalan ke mana?",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Ceritakan kapan, di mana, dan mau ngapain. Cabs akan menyusun jadwal lengkap dengan rutenya.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = "Coba mulai dari sini",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (showGpsOption) {
                PromptCard(
                    text = if (isLocating) "Mencari lokasimu…" else "Mulai dari lokasiku sekarang",
                    icon = Icons.Rounded.MyLocation,
                    iconTint = MaterialTheme.colorScheme.primary,
                    iconBackground = MaterialTheme.colorScheme.primaryContainer,
                    enabled = !isLocating,
                    loading = isLocating,
                    onClick = onGpsClick
                )
            }
            prompts.forEach { prompt ->
                PromptCard(
                    text = prompt,
                    icon = iconForPrompt(prompt),
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    iconBackground = MaterialTheme.colorScheme.surfaceVariant,
                    enabled = !isLocating,
                    onClick = { onPromptClick(prompt) }
                )
            }
        }
    }
}

@Composable
private fun PromptCard(
    text: String,
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = iconBackground,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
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
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Ikon sederhana berdasarkan isi contoh permintaan. */
private fun iconForPrompt(prompt: String): ImageVector {
    val lower = prompt.lowercase()
    return when {
        "kulin" in lower || "makan" in lower -> Icons.Rounded.Restaurant
        "sore" in lower || "malam" in lower -> Icons.Rounded.WbTwilight
        "hari" in lower || "pekan" in lower -> Icons.Rounded.CalendarMonth
        else -> Icons.Rounded.Explore
    }
}
