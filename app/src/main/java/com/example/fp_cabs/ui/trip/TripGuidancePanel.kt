package com.example.fp_cabs.ui.trip

import com.example.fp_cabs.ui.components.SkeletonScreen
import com.example.fp_cabs.ui.components.SkeletonBlock
import com.example.fp_cabs.ui.components.popIn
import androidx.compose.animation.animateColorAsState
import com.example.fp_cabs.ui.components.pressScale
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WrongLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.domain.GeoGeometryUtils
import com.example.fp_cabs.R
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.model.StopStatus
import com.example.fp_cabs.model.TripUiState
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.Formatters

/**
 * Panel utama Active Trip (Figma: 04 · Active Trip, "guidance panel"): panah arah ke tujuan,
 * nama tujuan, jarak & jadwal, bar kemajuan mendekati tujuan, lalu tiga aksi.
 */
@Composable
fun TripGuidancePanel(
    uiState: TripUiState,
    activeStop: ItineraryStop,
    onManualArrived: () -> Unit,
    onSkipStop: () -> Unit,
    onOpenDelayDialog: () -> Unit
) {
    val cabsColors = LocalCabsColors.current
    val userLat = uiState.userLat
    val userLng = uiState.userLng
    val hasGps = userLat != null && userLng != null
    val hasTarget = activeStop.lat != 0.0 || activeStop.lng != 0.0
    val schedule = "jadwal ${activeStop.startTime.replace(':', '.')}"

    // Arah tujuan relatif terhadap arah HP: 0° = lurus di depan.
    val relativeBearing = if (hasGps && hasTarget) {
        GeoGeometryUtils.initialBearingDeg(userLat!!, userLng!!, activeStop.lat, activeStop.lng) - uiState.azimuthDeg
    } else {
        null
    }

    // Kemajuan mendekati tujuan: jarak terjauh yang pernah terbaca untuk tujuan ini dianggap 0%.
    val distance = uiState.distanceToActiveMeters.toFloat()
    var farthest by remember(activeStop.id) { mutableFloatStateOf(0f) }
    if (hasGps && distance > farthest) farthest = distance
    val approach by animateFloatAsState(
        targetValue = if (hasGps && farthest > 0f) (1f - distance / farthest).coerceIn(0.04f, 1f) else 0.04f,
        animationSpec = tween(400),
        label = "approach_progress"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            DirectionArrow(relativeDeg = relativeBearing)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Menuju", style = MaterialTheme.typography.labelMedium, color = cabsColors.textMuted)
                Text(
                    text = activeStop.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (hasGps) {
                        "${Formatters.distance(uiState.distanceToActiveMeters)} · ±${Formatters.duration(uiState.etaMinutes)} · $schedule"
                    } else {
                        "Mencari sinyal GPS… · $schedule"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(approach)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PanelButton(text = "Lewati", primary = false, onClick = onSkipStop, modifier = Modifier.weight(1f))
            PanelButton(text = "Saya telat", primary = false, onClick = onOpenDelayDialog, modifier = Modifier.weight(1f))
            PanelButton(text = "Sudah sampai", primary = true, onClick = onManualArrived, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun PanelButton(text: String, primary: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val padding = PaddingValues(horizontal = 6.dp, vertical = 12.dp)
    if (primary) {
        val press = remember { MutableInteractionSource() }
        Button(
            interactionSource = press,
            onClick = onClick,
            shape = MaterialTheme.shapes.small,
            contentPadding = padding,
            modifier = modifier.pressScale(press)
        ) {
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    } else {
        val press = remember { MutableInteractionSource() }
        OutlinedButton(
            interactionSource = press,
            onClick = onClick,
            shape = MaterialTheme.shapes.small,
            contentPadding = padding,
            border = BorderStroke(1.dp, LocalCabsColors.current.outlineStrong),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            modifier = modifier.pressScale(press)
        ) {
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** Kerangka panel panduan selama perjalanan dimuat (bentuknya sama dengan panel aslinya). */
@Composable
fun GuidancePanelSkeleton() {
    SkeletonScreen {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SkeletonBlock(modifier = Modifier.size(56.dp), shape = CircleShape)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBlock(modifier = Modifier.size(width = 56.dp, height = 12.dp))
                    SkeletonBlock(modifier = Modifier.size(width = 200.dp, height = 20.dp))
                    SkeletonBlock(modifier = Modifier.size(width = 160.dp, height = 14.dp))
                }
            }
            SkeletonBlock(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                shape = CircleShape
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) {
                    SkeletonBlock(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = MaterialTheme.shapes.small
                    )
                }
            }
        }
    }
}

/** Figma: "Jadwal hari ini" — baris jam + nama dengan lencana status (selesai/aktif/belum). */
@Composable
fun TodaySchedule(stops: List<ItineraryStop>, modifier: Modifier = Modifier) {
    val cabsColors = LocalCabsColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Jadwal hari ini", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        stops.forEach { stop ->
            val done = stop.status == StopStatus.DONE || stop.status == StopStatus.SKIPPED
            val active = stop.status == StopStatus.ACTIVE
            val badgeColor by animateColorAsState(
                targetValue = when {
                    done -> cabsColors.success
                    active -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                animationSpec = tween(350),
                label = "schedule_badge"
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .background(badgeColor, CircleShape)
                        .then(
                            if (!done && !active) Modifier.border(1.dp, cabsColors.outlineStrong, CircleShape) else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        done -> Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = if (stop.status == StopStatus.SKIPPED) "Dilewati" else "Selesai",
                            tint = Color.White,
                            modifier = Modifier
                                .size(13.dp)
                                .popIn()
                        )
                        active -> Box(
                            modifier = Modifier
                                .popIn()
                                .size(8.dp)
                                .background(MaterialTheme.colorScheme.onPrimary, CircleShape)
                        )
                    }
                }
                Text(
                    text = stop.startTime.replace(':', '.'),
                    style = MaterialTheme.typography.labelMedium,
                    color = cabsColors.textMuted
                )
                Text(
                    text = stop.name,
                    style = if (active) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                    color = if (done) cabsColors.textMuted else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Panah yang menunjuk ke tujuan, di lingkaran primary 56 dp. [relativeDeg] = arah tujuan dikurangi
 * arah HP; null kalau GPS atau koordinat tujuan belum ada.
 */
@Composable
private fun DirectionArrow(relativeDeg: Float?) {
    // Sudut dikumpulkan (tidak di-wrap ke 0–360) supaya animasi tidak memutar jauh saat melewati utara.
    var accumulated by remember { mutableFloatStateOf(relativeDeg ?: 0f) }
    LaunchedEffect(relativeDeg) {
        if (relativeDeg != null) {
            val current = ((accumulated % 360f) + 360f) % 360f
            val target = ((relativeDeg % 360f) + 360f) % 360f
            accumulated += GeoGeometryUtils.shortestAngleDelta(current, target)
        }
    }
    val rotation by animateFloatAsState(
        targetValue = accumulated,
        animationSpec = tween(durationMillis = 300),
        label = "direction_arrow"
    )

    val active = relativeDeg != null
    val description = if (relativeDeg == null) {
        "Arah tujuan belum tersedia"
    } else {
        "Tujuan di " + describeRelativeDirection(relativeDeg)
    }

    Box(
        modifier = Modifier
            .size(56.dp)
            .background(
                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                CircleShape
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_nav_arrow),
            contentDescription = null,
            tint = if (active) MaterialTheme.colorScheme.onPrimary else LocalCabsColors.current.textMuted,
            modifier = Modifier
                .size(28.dp)
                .rotate(if (active) rotation else 0f)
        )
    }
}

private fun describeRelativeDirection(relativeDeg: Float): String {
    val norm = ((relativeDeg % 360f) + 360f) % 360f
    return when {
        norm < 30f || norm >= 330f -> "depan"
        norm < 150f -> "kanan"
        norm < 210f -> "belakang"
        else -> "kiri"
    }
}

/** Tampilan saat itinerary gagal dimuat, supaya layar tidak kosong tanpa penjelasan. */
@Composable
fun TripLoadError(message: String?, onNavigateBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.WrongLocation,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Perjalanan tidak bisa dibuka",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = message ?: "Coba buka lagi dari halaman Perjalanan.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        OutlinedButton(onClick = onNavigateBack) {
            Text("Kembali", style = MaterialTheme.typography.labelLarge)
        }
    }
}
