package com.example.fp_cabs.ui.trip

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.R
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.ui.components.CabsDialog
import com.example.fp_cabs.ui.components.CabsOutlinedButton
import com.example.fp_cabs.ui.components.CabsPrimaryButton
import com.example.fp_cabs.ui.components.DialogIconBadge
import com.example.fp_cabs.ui.components.rememberCabsHaptics
import com.example.fp_cabs.ui.theme.LocalCabsColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dialog "Sudah sampai" (Figma: Active Trip · Arrival). Catatan tempat hanya ditampilkan
 * (read-only); kalau kosong, ada tombol untuk mencari tempat ini di web.
 */
@Composable
fun ArrivalDialog(
    stop: ItineraryStop,
    city: String,
    photoCountForStop: Int,
    onTakePhotoClick: () -> Unit,
    onContinueClick: () -> Unit,
    onDismiss: () -> Unit,
    /** Teks tombol lanjut; untuk tempat terakhir: "Selesaikan hari 1" / "Selesaikan perjalanan". */
    continueLabel: String = "Lanjut ke destinasi berikutnya"
) {
    val context = LocalContext.current
    val cabsColors = LocalCabsColors.current
    val arrivedAt = remember(stop.id) { SimpleDateFormat("HH.mm", Locale.getDefault()).format(Date()) }
    val haptics = rememberCabsHaptics()
    // Getar sekali saat tiba, baik terdeteksi GPS maupun ditandai manual.
    LaunchedEffect(stop.id) { haptics.success() }

    CabsDialog(onDismissRequest = onDismiss) {
        DialogIconBadge(
            iconRes = R.drawable.ic_check,
            containerColor = cabsColors.successContainer,
            iconTint = cabsColors.success,
            iconSize = 32.dp
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Sudah sampai · $arrivedAt",
                style = MaterialTheme.typography.labelMedium,
                color = cabsColors.textMuted
            )
            Text(
                text = stop.name,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Catatan", style = MaterialTheme.typography.labelMedium, color = cabsColors.textMuted)
            if (stop.notes.isNotBlank()) {
                Text(
                    text = stop.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                Text(
                    text = "Belum ada catatan untuk tempat ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        val query = "${stop.name} $city".trim()
                        val searchIntent = Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", query)
                        try {
                            context.startActivity(searchIntent)
                        } catch (_: Exception) {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}"))
                            )
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 0.dp)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cari tempat ini", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        Column(
            modifier = Modifier.padding(top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CabsPrimaryButton(
                text = if (photoCountForStop > 0) {
                    "Ambil Foto Lagi ($photoCountForStop tersimpan)"
                } else {
                    "Ambil Foto untuk Recap"
                },
                onClick = onTakePhotoClick
            )
            CabsOutlinedButton(text = continueLabel, onClick = onContinueClick)
        }
    }
}
