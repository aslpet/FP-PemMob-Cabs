package com.example.fp_cabs.ui.preview

import androidx.compose.material3.LinearProgressIndicator
import com.example.fp_cabs.ui.components.SkeletonScreen
import com.example.fp_cabs.ui.components.SkeletonBlock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.model.GeocodedPlace
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.ui.components.CabsBottomSheet
import com.example.fp_cabs.ui.components.CabsTextField
import com.example.fp_cabs.ui.components.dismissKeyboardOnTapOutside
import com.example.fp_cabs.ui.theme.LocalCabsColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditStopBottomSheet(
    stop: ItineraryStop,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onDismiss: () -> Unit,
    onSave: (startTime: String, durationMin: Int, cost: Long, notes: String) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    var startTime by remember(stop.id) { mutableStateOf(stop.startTime) }
    var durationStr by remember(stop.id) { mutableStateOf(stop.durationMinutes.toString()) }
    var costStr by remember(stop.id) { mutableStateOf(stop.estimatedCost.toString()) }
    var notes by remember(stop.id) { mutableStateOf(stop.notes) }

    val cabsColors = LocalCabsColors.current
    // Figma: 03 · Itinerary · Edit stop.
    CabsBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .dismissKeyboardOnTapOutside()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stop.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (stop.address.isNotBlank()) {
                        Text(
                            text = stop.address,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                // Tidak ada di frame Figma; tetap disediakan supaya urutan destinasi bisa diubah.
                IconButton(
                    onClick = {
                        onMoveUp()
                        onDismiss()
                    },
                    enabled = canMoveUp
                ) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Pindah ke atas", modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = {
                        onMoveDown()
                        onDismiss()
                    },
                    enabled = canMoveDown
                ) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Pindah ke bawah", modifier = Modifier.size(20.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CabsTextField(
                    value = startTime,
                    onValueChange = { startTime = it },
                    label = "Mulai (HH:mm)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                CabsTextField(
                    value = durationStr,
                    onValueChange = { durationStr = it.filter { ch -> ch.isDigit() } },
                    label = "Durasi (mnt)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            CabsTextField(
                value = costStr,
                onValueChange = { costStr = it.filter { ch -> ch.isDigit() } },
                label = "Estimasi Biaya (Rp)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            CabsTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Catatan (Notes)",
                placeholder = "Kosongkan jika tidak perlu catatan",
                supportingText = "Catatan ini muncul saat kamu tiba di tempat ini. Kalau dikosongkan, akan muncul tombol 'Cari tempat ini'.",
                singleLine = false,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDelete()
                        onDismiss()
                    },
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, cabsColors.outlineStrong),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Text("Hapus", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = {
                        val dur = durationStr.toIntOrNull() ?: stop.durationMinutes
                        val cost = costStr.toLongOrNull() ?: 0L
                        onSave(startTime, dur, cost, notes)
                        onDismiss()
                    },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Text("Simpan", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPlaceBottomSheet(
    totalDays: Int,
    initialDay: Int,
    results: List<GeocodedPlace>,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit,
    onSelectPlace: (GeocodedPlace, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var targetDay by remember { mutableStateOf(initialDay.coerceIn(1, totalDays.coerceAtLeast(1))) }

    CabsBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .dismissKeyboardOnTapOutside()
                .imePadding()
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Tambah destinasi",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (totalDays > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (d in 1..totalDays) {
                        val selected = targetDay == d
                        Surface(
                            onClick = { targetDay = d },
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Hari $d",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            CabsTextField(
                value = query,
                onValueChange = {
                    query = it
                    onQueryChange(it)
                },
                label = "Cari tempat",
                placeholder = "Nama tempat atau alamat",
                trailing = {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = LocalCabsColors.current.textMuted,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(20.dp)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (isSearching && results.isEmpty()) {
                // Kerangka tiga hasil pencarian (nama + alamat) selagi menunggu jawaban.
                SkeletonScreen {
                    Column(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        repeat(3) { i ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SkeletonBlock(
                                    modifier = Modifier
                                        .fillMaxWidth(if (i == 1) 0.45f else 0.6f)
                                        .height(16.dp)
                                )
                                SkeletonBlock(
                                    modifier = Modifier
                                        .fillMaxWidth(if (i == 2) 0.7f else 0.85f)
                                        .height(12.dp)
                                )
                            }
                        }
                    }
                }
            } else if (isSearching) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                results.forEach { place ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectPlace(place, targetDay)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp)
                    ) {
                        Text(
                            text = place.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = place.formattedAddress,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}
