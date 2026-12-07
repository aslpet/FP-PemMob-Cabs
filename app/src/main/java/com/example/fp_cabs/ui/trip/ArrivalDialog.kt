package com.example.fp_cabs.ui.trip

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.fp_cabs.model.ItineraryStop
import androidx.compose.runtime.LaunchedEffect
import com.example.fp_cabs.ui.components.rememberCabsHaptics
import com.example.fp_cabs.ui.theme.LocalCabsColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pop-up "Arrived at Destination" with STRICTLY READ-ONLY notes.
 * If notes are empty, displays a "Cari tempat ini" button.
 */
@Composable
fun ArrivalDialog(
    stop: ItineraryStop,
    city: String,
    photoCountForStop: Int,
    onTakePhotoClick: () -> Unit,
    onContinueClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cabsColors = LocalCabsColors.current
    val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    val haptics = rememberCabsHaptics()
    // Getar sekali saat tiba, baik terdeteksi GPS maupun ditandai manual.
    LaunchedEffect(stop.id) { haptics.success() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = cabsColors.successContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = cabsColors.success,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Tiba di Destinasi · $timeStr",
                            style = MaterialTheme.typography.labelMedium,
                            color = cabsColors.success
                        )
                    }
                }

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

                // STRICTLY READ-ONLY NOTES AREA
                if (stop.notes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stop.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Belum ada catatan untuk tempat ini.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    val query = "${stop.name} $city".trim()
                                    val searchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                                        putExtra("query", query)
                                    }
                                    try {
                                        context.startActivity(searchIntent)
                                    } catch (_: Exception) {
                                        val webIntent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
                                        )
                                        context.startActivity(webIntent)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cari tempat ini")
                            }
                        }
                    }
                }

                // Camera Row for Album Recap
                OutlinedButton(
                    onClick = onTakePhotoClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (photoCountForStop > 0)
                            "Ambil Foto Recap ($photoCountForStop tersimpan)"
                        else
                            "Ambil Foto untuk Recap"
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = onContinueClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Lanjut ke Destinasi Berikutnya")
                }
            }
        }
    }
}
