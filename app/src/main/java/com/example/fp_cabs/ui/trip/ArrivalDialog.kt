package com.example.fp_cabs.ui.trip

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.R
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.ui.components.CabsDialog
import com.example.fp_cabs.ui.components.CategoryChip
import com.example.fp_cabs.ui.components.DialogIconBadge
import com.example.fp_cabs.ui.components.pressScale
import com.example.fp_cabs.ui.components.rememberCabsHaptics
import com.example.fp_cabs.ui.components.rememberPlaceCategory
import com.example.fp_cabs.ui.theme.LocalCabsColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dialog "Sudah sampai": ikon & judul di tengah, catatan tempat (read-only; kalau kosong ada tombol
 * cari di web), lalu dua kartu aksi yang menjelaskan fungsinya sendiri: ambil foto untuk recap, dan
 * lanjut ke tempat berikutnya (namanya ditampilkan). Di tempat terakhir tampilannya berubah: ikon
 * bendera, label "Tempat terakhir", dan kartu aksi menyelesaikan hari/perjalanan.
 */
@Composable
fun ArrivalDialog(
    stop: ItineraryStop,
    city: String,
    photoCountForStop: Int,
    onTakePhotoClick: () -> Unit,
    onContinueClick: () -> Unit,
    onDismiss: () -> Unit,
    /** Teks aksi lanjut; untuk tempat terakhir: "Selesaikan hari 1" / "Selesaikan perjalanan". */
    continueLabel: String = "Lanjut",
    isLastStop: Boolean = false,
    nextStopName: String? = null
) {
    val context = LocalContext.current
    val cabsColors = LocalCabsColors.current
    val arrivedAt = remember(stop.id) { SimpleDateFormat("HH.mm", Locale.getDefault()).format(Date()) }
    val haptics = rememberCabsHaptics()
    // Getar sekali saat tiba, baik terdeteksi GPS maupun ditandai manual.
    LaunchedEffect(stop.id) { haptics.success() }

    // Ikon meletup, lalu kedua kartu aksi naik berurutan.
    val iconScale = remember(stop.id) { Animatable(0.4f) }
    val actions = remember(stop.id) { Animatable(0f) }
    LaunchedEffect(stop.id) {
        iconScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }
    LaunchedEffect(stop.id) {
        actions.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow))
    }

    CabsDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DialogIconBadge(
                iconRes = if (isLastStop) R.drawable.ic_flag else R.drawable.ic_check,
                containerColor = cabsColors.successContainer,
                iconTint = cabsColors.success,
                iconSize = 32.dp,
                modifier = Modifier.graphicsLayer {
                    scaleX = iconScale.value
                    scaleY = iconScale.value
                }
            )
            Text(
                text = if (isLastStop) "Tempat terakhir · tiba $arrivedAt" else "Sudah sampai · $arrivedAt",
                style = MaterialTheme.typography.labelMedium,
                color = if (isLastStop) cabsColors.success else cabsColors.textMuted,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = stop.name,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            CategoryChip(category = rememberPlaceCategory(stop), placeName = stop.name)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium)
                .padding(14.dp),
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(top = 4.dp)
                .graphicsLayer {
                    alpha = actions.value.coerceIn(0f, 1f)
                    translationY = (1f - actions.value) * 16.dp.toPx()
                },
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ActionTile(
                icon = Icons.Rounded.CameraAlt,
                title = if (photoCountForStop > 0) "Foto lagi" else "Ambil foto",
                caption = if (photoCountForStop > 0) "$photoCountForStop foto tersimpan" else "Simpan momen untuk recap",
                filled = false,
                onClick = onTakePhotoClick,
                modifier = Modifier.weight(1f)
            )
            ActionTile(
                icon = if (isLastStop) Icons.Rounded.Flag else Icons.AutoMirrored.Rounded.ArrowForward,
                title = continueLabel,
                caption = when {
                    isLastStop -> "Lihat ringkasan harimu"
                    nextStopName != null -> "ke $nextStopName"
                    else -> "ke tujuan berikutnya"
                },
                filled = true,
                onClick = onContinueClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** Kartu aksi: ikon dalam lingkaran, judul, dan keterangan singkat yang menjelaskan akibatnya. */
@Composable
private fun ActionTile(
    icon: ImageVector,
    title: String,
    caption: String,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val press = remember { MutableInteractionSource() }
    val container = if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer
    val content = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        onClick = onClick,
        interactionSource = press,
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = content,
        modifier = modifier
            .fillMaxHeight()
            .pressScale(press)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = content.copy(alpha = 0.14f),
                contentColor = content,
                modifier = Modifier.size(36.dp)
            ) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = content.copy(alpha = 0.78f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
