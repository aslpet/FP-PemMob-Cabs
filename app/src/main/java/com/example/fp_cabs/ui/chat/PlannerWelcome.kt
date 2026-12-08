package com.example.fp_cabs.ui.chat

import com.example.fp_cabs.ui.components.pressScale
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.R
import com.example.fp_cabs.ui.theme.LocalCabsColors

/**
 * Tampilan awal Planner sebelum ada obrolan (Figma: 02 · Planner · Welcome): judul,
 * penjelasan singkat, lalu contoh permintaan yang tinggal diketuk.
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
            .padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Mau jalan-jalan ke mana?",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Ceritakan kapan, di mana, dan mau ngapain. Cabs akan menyusun jadwal lengkap dengan rutenya.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Coba mulai dari sini",
            style = MaterialTheme.typography.labelMedium,
            color = LocalCabsColors.current.textMuted,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
        )

        if (showGpsOption) {
            // Tidak ada di frame Figma; memakai gaya kartu yang sama, dengan ikon lokasi
            // supaya terbedakan dari contoh teks.
            PromptCard(
                text = if (isLocating) "Mencari lokasimu…" else "Mulai dari lokasiku sekarang",
                enabled = !isLocating,
                loading = isLocating,
                showLocationIcon = true,
                onClick = onGpsClick
            )
        }
        prompts.forEach { prompt ->
            PromptCard(
                text = prompt,
                enabled = !isLocating,
                onClick = { onPromptClick(prompt) }
            )
        }
    }
}

@Composable
private fun PromptCard(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    loading: Boolean = false,
    showLocationIcon: Boolean = false
) {
    val muted = LocalCabsColors.current.textMuted
    val press = remember { MutableInteractionSource() }
    Surface(
        interactionSource = press,
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.pressScale(press).fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showLocationIcon) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (showLocationIcon) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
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
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = muted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
