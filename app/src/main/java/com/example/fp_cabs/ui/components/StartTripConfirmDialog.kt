package com.example.fp_cabs.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/**
 * Konfirmasi sebelum memulai perjalanan. Status SAVED → IN_PROGRESS tidak bisa dikembalikan
 * (dibatasi Firestore rules), jadi ketukan tidak sengaja harus dicegah.
 */
@Composable
fun StartTripConfirmDialog(
    tripTitle: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mulai perjalanan sekarang?") },
        text = {
            Text(
                text = "Cabs akan mulai memandu \"$tripTitle\" pakai GPS. Setelah dimulai, jadwalnya tidak bisa diubah lagi.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Mulai") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Nanti dulu") }
        }
    )
}
