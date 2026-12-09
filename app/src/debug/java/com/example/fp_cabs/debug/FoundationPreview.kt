package com.example.fp_cabs.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.domain.PlaceCategory
import com.example.fp_cabs.ui.components.CategoryChip
import com.example.fp_cabs.ui.components.CategoryIcon
import com.example.fp_cabs.ui.components.SwipeToConfirm
import com.example.fp_cabs.ui.theme.dayHue

/** Pratinjau fondasi revisi: palet hari & kategori, ikon kategori, dan tombol geser. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoundationPreview() {
    var confirmations by remember { mutableIntStateOf(0) }
    var resetKey by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text("Warna hari", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..5).forEach { day ->
                val hue = dayHue(day)
                Text(
                    text = "Hari $day",
                    style = MaterialTheme.typography.labelMedium,
                    color = hue.accent,
                    modifier = Modifier
                        .background(hue.container, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Text("Ikon kategori", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PlaceCategory.entries.forEach { c ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CategoryIcon(c, placeName = if (c == PlaceCategory.TRANSPORT) "Bandara Juanda" else null, size = 48.dp)
                    Text(c.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PlaceCategory.entries.forEach { CategoryChip(it) }
        }

        Text("Geser untuk konfirmasi", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        SwipeToConfirm(
            text = "Geser untuk mulai perjalanan",
            onConfirm = { confirmations++ },
            resetKey = resetKey
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Terkonfirmasi $confirmations kali",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { resetKey++ }) { Text("Reset") }
        }
        SwipeToConfirm(text = "Lanjut ke hari 2", onConfirm = {}, accent = dayHue(2).accent)
        SwipeToConfirm(text = "Tidak aktif", onConfirm = {}, enabled = false)
    }
}
