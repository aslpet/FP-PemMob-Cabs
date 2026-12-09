package com.example.fp_cabs.ui.trip

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSharpLeft
import androidx.compose.material.icons.rounded.TurnSharpRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Straight
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material.icons.rounded.WrongLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.R
import com.example.fp_cabs.domain.GeoGeometryUtils
import com.example.fp_cabs.domain.TurnGuidance
import com.example.fp_cabs.model.ItineraryStop
import com.example.fp_cabs.model.StopStatus
import com.example.fp_cabs.model.TripUiState
import com.example.fp_cabs.ui.components.CategoryChip
import com.example.fp_cabs.ui.components.CategoryIcon
import com.example.fp_cabs.ui.components.SkeletonBlock
import com.example.fp_cabs.ui.components.SkeletonScreen
import com.example.fp_cabs.ui.components.popIn
import com.example.fp_cabs.ui.components.pressScale
import com.example.fp_cabs.ui.components.rememberPlaceCategory
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.util.Formatters
import java.util.Calendar

// ---------------------------------------------------------------------------------------------
// Atas peta: banner petunjuk arah + dua kotak info (pola Google Maps / Apple Maps).
// ---------------------------------------------------------------------------------------------

/**
 * Banner petunjuk di atas peta: "120 m · Belok kanan" dihitung dari garis rute ([maneuver]).
 * Kalau petunjuk belokan belum bisa dihitung (GPS belum ada, rute belum ada, atau keluar rute),
 * banner menampilkan panah kompas yang menunjuk langsung ke tujuan.
 */
@Composable
fun ManeuverBanner(
    uiState: TripUiState,
    activeStop: ItineraryStop?,
    maneuver: TurnGuidance.Maneuver?,
    modifier: Modifier = Modifier,
    /** Tombol kamera di ujung kanan banner (pengganti tombol mikrofon di Google Maps). */
    onCameraClick: (() -> Unit)? = null
) {
    val hasGps = uiState.userLat != null && uiState.userLng != null
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when {
                activeStop == null -> {
                    BannerIcon(Icons.Rounded.Place, contentDescription = null)
                    BannerText(headline = "Semua tempat hari ini selesai", sub = null)
                }

                maneuver != null -> {
                    val type = maneuver.type
                    AnimatedContent(
                        targetState = type,
                        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                        label = "maneuver_icon"
                    ) { t -> BannerIcon(t.icon(), contentDescription = TurnGuidance.instruction(t)) }
                    val headline = when (type) {
                        TurnGuidance.Type.ARRIVE -> TurnGuidance.instruction(type)
                        TurnGuidance.Type.STRAIGHT -> "${TurnGuidance.instruction(type)} ${Formatters.distance(maneuver.distanceMeters)}"
                        else -> "${Formatters.distance(maneuver.distanceMeters)} lagi, ${TurnGuidance.instruction(type).lowercase()}"
                    }
                    BannerText(headline = headline, sub = "menuju ${activeStop.name}")
                }

                hasGps && (activeStop.lat != 0.0 || activeStop.lng != 0.0) -> {
                    val relative = GeoGeometryUtils.initialBearingDeg(
                        uiState.userLat!!, uiState.userLng!!, activeStop.lat, activeStop.lng
                    ) - uiState.azimuthDeg
                    DirectionArrow(relativeDeg = relative, onBanner = true)
                    BannerText(
                        headline = "Tujuan di ${describeRelativeDirection(relative)}mu",
                        sub = "Ikuti panah ke ${activeStop.name}"
                    )
                }

                else -> {
                    DirectionArrow(relativeDeg = null, onBanner = true)
                    BannerText(headline = "Mencari sinyal GPS…", sub = "menuju ${activeStop.name}")
                }
            }
            if (onCameraClick != null) {
                val press = remember { MutableInteractionSource() }
                Surface(
                    onClick = onCameraClick,
                    interactionSource = press,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onPrimary,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(44.dp)
                        .pressScale(press)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = "Ambil foto", modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun BannerIcon(icon: ImageVector, contentDescription: String?) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f), MaterialTheme.shapes.medium),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(34.dp))
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BannerText(headline: String, sub: String?) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = headline,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() }
        )
        if (sub != null) {
            Text(
                text = sub,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun TurnGuidance.Type.icon(): ImageVector = when (this) {
    TurnGuidance.Type.SLIGHT_LEFT -> Icons.Rounded.TurnSlightLeft
    TurnGuidance.Type.SLIGHT_RIGHT -> Icons.Rounded.TurnSlightRight
    TurnGuidance.Type.LEFT -> Icons.Rounded.TurnLeft
    TurnGuidance.Type.RIGHT -> Icons.Rounded.TurnRight
    TurnGuidance.Type.SHARP_LEFT -> Icons.Rounded.TurnSharpLeft
    TurnGuidance.Type.SHARP_RIGHT -> Icons.Rounded.TurnSharpRight
    TurnGuidance.Type.U_TURN -> Icons.Rounded.UTurnLeft
    TurnGuidance.Type.ARRIVE -> Icons.Rounded.Place
    TurnGuidance.Type.STRAIGHT -> Icons.Rounded.Straight
}

/**
 * Dua keping di bawah banner, seperti "Then ↱" di Google Maps dan setinggi satu sama lain.
 * Kiri: tujuan berikutnya setelah tujuan aktif. Kanan: hari dan urutan tempat ("Hari 1 · 2/3 tempat").
 */
@Composable
fun TripInfoBoxes(
    uiState: TripUiState,
    activeStop: ItineraryStop?,
    modifier: Modifier = Modifier
) {
    val stops = uiState.activeDayStops
    val index = stops.indexOfFirst { it.id == activeStop?.id }
    val doneCount = stops.count { it.status == StopStatus.DONE || it.status == StopStatus.SKIPPED }
    val position = if (index >= 0) index + 1 else doneCount
    val nextStop = if (index >= 0) {
        stops.drop(index + 1).firstOrNull { it.status == StopStatus.UPCOMING }
    } else null
    val itinerary = uiState.itinerary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        InfoChip(modifier = Modifier.weight(1f)) {
            Text("Lalu", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f))
            Icon(
                imageVector = if (nextStop != null) Icons.Rounded.TurnRight else Icons.Rounded.Flag,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            AnimatedContent(
                targetState = when {
                    activeStop == null -> "hari ini selesai"
                    nextStop != null -> nextStop.name
                    else -> "tempat terakhir"
                },
                transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut()) },
                label = "next_stop_chip",
                modifier = Modifier.weight(1f)
            ) { label ->
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        InfoChip {
            val dayText = if (itinerary != null && itinerary.totalDays > 1) "Hari ${itinerary.currentDayNumber} · " else ""
            AnimatedContent(
                targetState = "$dayText$position/${stops.size} tempat",
                transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut()) },
                label = "position_chip"
            ) { label ->
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
    }
}

/** Keping kecil berwarna utama yang lebih gelap, menempel di bawah banner. */
@Composable
private fun InfoChip(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        contentColor = MaterialTheme.colorScheme.primaryContainer,
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxHeight()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )
    }
}

/** Sisa waktu besar + jarak · jam tiba, seperti baris bawah Google Maps ("17 mnt / 5,3 km · 15.48"). */
@Composable
private fun EtaSummary(uiState: TripUiState, activeStop: ItineraryStop?, remainingMeters: Double, modifier: Modifier = Modifier) {
    val hasGps = uiState.userLat != null && uiState.userLng != null
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (hasGps && activeStop != null) {
            val eta = uiState.etaMinutes.coerceAtLeast(1)
            val arrive = remember(eta) {
                val c = Calendar.getInstance().apply { add(Calendar.MINUTE, eta) }
                "%02d.%02d".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
            }
            AnimatedContent(
                targetState = Formatters.duration(eta),
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "eta"
            ) { text ->
                Text(text, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                text = "${Formatters.distance(remainingMeters)} · tiba $arrive",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        } else {
            Text(
                text = if (activeStop == null) "Hari ini selesai" else "Menunggu GPS…",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InfoBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxHeight()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) { content() }
    }
}

// ---------------------------------------------------------------------------------------------
// Bottom sheet: tujuan aktif + aksi.
// ---------------------------------------------------------------------------------------------

/**
 * Bagian sheet yang selalu terlihat: baris tutup · hari · menu, tujuan aktif, lalu tiga aksi.
 */
@Composable
fun TripGuidancePanel(
    uiState: TripUiState,
    activeStop: ItineraryStop?,
    remainingMeters: Double,
    onClose: () -> Unit,
    onManualArrived: () -> Unit,
    onOpenDelayDialog: () -> Unit
) {
    val cabsColors = LocalCabsColors.current

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup panduan", tint = MaterialTheme.colorScheme.onSurface)
            }
            EtaSummary(uiState = uiState, activeStop = activeStop, remainingMeters = remainingMeters, modifier = Modifier.weight(1f))
            // Penyeimbang lebar tombol tutup supaya ETA tepat di tengah ("Akhiri perjalanan" ada di paling bawah sheet).
            Spacer(modifier = Modifier.size(40.dp))
        }

        if (activeStop == null) {
            Text(
                text = "Semua destinasi hari ini sudah selesai.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            return@Column
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CategoryIcon(stop = activeStop, size = 48.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Menuju · jadwal ${activeStop.startTime.replace(':', '.')}",
                    style = MaterialTheme.typography.bodySmall,
                    color = cabsColors.textMuted
                )
                Text(
                    text = activeStop.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PanelButton(text = "Saya telat", primary = false, onClick = onOpenDelayDialog, modifier = Modifier.weight(1f))
            // Di tempat terakhir hari ini, tombol utama menutup hari/perjalanan (lewat dialog tiba).
            val isLastStop = uiState.activeDayStops.none { it.id != activeStop.id && it.status == StopStatus.UPCOMING }
            PanelButton(
                text = if (isLastStop) "Selesaikan" else "Sudah sampai",
                primary = true,
                onClick = onManualArrived,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PanelButton(text: String, primary: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val padding = PaddingValues(horizontal = 6.dp, vertical = 12.dp)
    val press = remember { MutableInteractionSource() }
    if (primary) {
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

/** Kerangka panel selama perjalanan dimuat (bentuknya sama dengan panel aslinya). */
@Composable
fun GuidancePanelSkeleton() {
    SkeletonScreen {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkeletonBlock(modifier = Modifier.size(32.dp), shape = CircleShape)
                Spacer(Modifier.weight(1f))
                SkeletonBlock(modifier = Modifier.size(width = 72.dp, height = 14.dp))
                Spacer(Modifier.weight(1f))
                SkeletonBlock(modifier = Modifier.size(32.dp), shape = CircleShape)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SkeletonBlock(modifier = Modifier.size(48.dp), shape = MaterialTheme.shapes.medium)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBlock(modifier = Modifier.size(width = 110.dp, height = 12.dp))
                    SkeletonBlock(modifier = Modifier.size(width = 200.dp, height = 20.dp))
                }
            }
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

// ---------------------------------------------------------------------------------------------
// Jadwal hari ini (interaktif).
// ---------------------------------------------------------------------------------------------

/**
 * "Jadwal hari ini": ketuk baris untuk membuka detailnya (jam, durasi, alamat, catatan) sekaligus
 * memusatkan peta ke tempat itu lewat [onStopClick].
 */
@Composable
fun TodaySchedule(
    stops: List<ItineraryStop>,
    modifier: Modifier = Modifier,
    onSkipStop: ((ItineraryStop) -> Unit)? = null,
    onStopClick: (ItineraryStop) -> Unit = {}
) {
    val cabsColors = LocalCabsColors.current
    var expandedId by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Jadwal hari ini",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(bottom = 6.dp)
                .semantics { heading() }
        )
        stops.forEach { stop ->
            val done = stop.status == StopStatus.DONE || stop.status == StopStatus.SKIPPED
            val active = stop.status == StopStatus.ACTIVE
            val expanded = expandedId == stop.id
            val badgeColor by animateColorAsState(
                targetValue = when {
                    done -> cabsColors.success
                    active -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                animationSpec = tween(350),
                label = "schedule_badge"
            )
            val chevron by animateFloatAsState(if (expanded) 180f else 0f, tween(250), label = "chevron")
            val statusText = when (stop.status) {
                StopStatus.DONE -> "selesai"
                StopStatus.SKIPPED -> "dilewati"
                StopStatus.ACTIVE -> "tujuan sekarang"
                else -> "belum"
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (expanded) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else Color.Transparent,
                        MaterialTheme.shapes.medium
                    )
                    .clickable(role = Role.Button, onClickLabel = if (expanded) "Tutup detail" else "Lihat di peta") {
                        expandedId = if (expanded) null else stop.id
                        if (!expanded) onStopClick(stop)
                    }
                    .semantics { stateDescription = statusText }
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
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
                                contentDescription = null,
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
                        maxLines = if (expanded) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(tween(250)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
                ) {
                    StopDetails(
                        stop = stop,
                        onSkip = if (onSkipStop != null && !done) ({ onSkipStop(stop) }) else null,
                        modifier = Modifier.padding(start = 34.dp, top = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StopDetails(stop: ItineraryStop, onSkip: (() -> Unit)?, modifier: Modifier = Modifier) {
    val cabsColors = LocalCabsColors.current
    val category = rememberPlaceCategory(stop)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CategoryChip(category = category, placeName = stop.name)
        val time = buildList {
            // Jam selesai dihitung dari durasi (yang bisa diedit); jam selesai tersimpan hanya cadangan.
            val start = GeoGeometryUtils.parseTimeToMinutes(stop.startTime)
            val savedEnd = if (stop.endTime.isNullOrBlank()) -1 else GeoGeometryUtils.parseTimeToMinutes(stop.endTime)
            val end = when {
                stop.durationMinutes > 0 -> start + stop.durationMinutes
                savedEnd > start -> savedEnd
                else -> -1
            }
            val startText = stop.startTime.replace(':', '.')
            add(if (end > start) "$startText–${GeoGeometryUtils.formatMinutesToTime(end).replace(':', '.')}" else startText)
            if (stop.durationMinutes > 0) add(Formatters.duration(stop.durationMinutes))
            if (stop.estimatedCost > 0) add("±${Formatters.rupiah(stop.estimatedCost)}")
            if (stop.travelDistanceFromPrevM > 0) add("${Formatters.distance(stop.travelDistanceFromPrevM.toDouble())} dari tempat sebelumnya")
        }.joinToString(" · ")
        Text(time, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!stop.address.isNullOrBlank()) {
            Text(stop.address, style = MaterialTheme.typography.bodySmall, color = cabsColors.textMuted)
        }
        if (!stop.notes.isNullOrBlank()) {
            Text(stop.notes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        if (onSkip != null) {
            TextButton(
                onClick = onSkip,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Lewati tempat ini", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Panah arah & lain-lain.
// ---------------------------------------------------------------------------------------------

/**
 * Panah yang menunjuk ke tujuan. [relativeDeg] = arah tujuan dikurangi arah HP; null kalau GPS atau
 * koordinat tujuan belum ada. [onBanner] = digambar di atas banner berwarna primary.
 */
@Composable
private fun DirectionArrow(relativeDeg: Float?, onBanner: Boolean = false) {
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
    val container = when {
        onBanner -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f)
        active -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val tint = when {
        onBanner -> MaterialTheme.colorScheme.onPrimary
        active -> MaterialTheme.colorScheme.onPrimary
        else -> LocalCabsColors.current.textMuted
    }

    Box(
        modifier = Modifier
            .size(52.dp)
            .background(container, if (onBanner) MaterialTheme.shapes.medium else CircleShape)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_nav_arrow),
            contentDescription = null,
            tint = tint.copy(alpha = if (active) 1f else 0.6f),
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
