package com.example.fp_cabs.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Memulai perjalanan: kartu di tengah layar ("Mulai perjalanan") berisi tombol geser. Setelah
 * digeser penuh, warna utama menyebar dari ujung geseran memenuhi kartu, kartu membesar memenuhi
 * layar, lalu hitung mundur 3-2-1 → [onConfirm]. Status SAVED → IN_PROGRESS tidak bisa
 * dikembalikan (dibatasi Firestore rules), jadi geseran mencegah mulai karena ketukan tak sengaja.
 *
 * @param subtitle satu baris info, mis. "Hari 1 · 5 tempat · mulai 08.00"
 */
@Composable
fun StartTripConfirmDialog(
    tripTitle: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    subtitle: String? = null
) {
    val reduceMotion = rememberReduceMotion()
    var confirmed by remember { mutableStateOf(false) }
    var countdown by remember { mutableStateOf(false) }
    val entrance = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    val expand = remember { Animatable(0f) }
    // Titik asal sebaran warna (ujung kanan tombol geser), dalam koordinat kartu.
    var revealOrigin by remember { mutableStateOf(Offset.Zero) }
    var cardOrigin by remember { mutableStateOf(Offset.Zero) }
    // Ukuran kartu sebelum membesar (bukan state: dibaca/ditulis saat layout saja).
    val naturalSize = remember { IntArray(2) }

    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow))
    }
    LaunchedEffect(confirmed) {
        if (!confirmed) return@LaunchedEffect
        if (reduceMotion) {
            reveal.snapTo(1f)
            expand.snapTo(1f)
        } else {
            reveal.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            expand.animateTo(1f, tween(460, easing = FastOutSlowInEasing))
        }
        countdown = true
    }

    Dialog(
        onDismissRequest = { if (!confirmed) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = true
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { if (!confirmed) onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            val fullWidth = constraints.maxWidth
            val fullHeight = constraints.maxHeight
            val surface = MaterialTheme.colorScheme.surface
            val primary = MaterialTheme.colorScheme.primary

            Box(
                modifier = Modifier
                    .layout { measurable, outer ->
                        val e = expand.value
                        if (e == 0f) {
                            val cardWidth = minOf(outer.maxWidth - 48.dp.roundToPx(), 380.dp.roundToPx())
                            val placeable = measurable.measure(
                                Constraints(minWidth = cardWidth, maxWidth = cardWidth, maxHeight = outer.maxHeight)
                            )
                            naturalSize[0] = placeable.width
                            naturalSize[1] = placeable.height
                            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                        } else {
                            val w = lerp(naturalSize[0].toFloat(), fullWidth.toFloat(), e).roundToInt()
                            val h = lerp(naturalSize[1].toFloat(), fullHeight.toFloat(), e).roundToInt()
                            val placeable = measurable.measure(Constraints.fixed(w, h))
                            layout(w, h) { placeable.place(0, 0) }
                        }
                    }
                    .graphicsLayer {
                        val enter = entrance.value
                        scaleX = 0.9f + 0.1f * enter
                        scaleY = 0.9f + 0.1f * enter
                        alpha = enter.coerceIn(0f, 1f)
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(
                            lerp(28.dp, 0.dp, expand.value)
                        )
                        clip = true
                    }
                    .onGloballyPositioned { cardOrigin = it.boundsInRoot().topLeft }
                    .drawBehind {
                        drawRect(surface)
                        if (reveal.value > 0f) {
                            // Sebaran dari ujung geseran sampai menutup seluruh kartu (sisi terjauh).
                            val far = hypot(
                                maxOf(revealOrigin.x, size.width - revealOrigin.x),
                                maxOf(revealOrigin.y, size.height - revealOrigin.y)
                            )
                            if (reveal.value >= 1f) drawRect(primary)
                            else drawCircle(primary, radius = far * reveal.value, center = revealOrigin)
                        }
                    }
                    // Ketukan di dalam kartu tidak menutup dialog.
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {},
                contentAlignment = Alignment.Center
            ) {
                if (reveal.value < 1f) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = (1f - reveal.value * 2.2f).coerceIn(0f, 1f) }
                            .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Mulai perjalanan",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = tripTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle ?: "Cabs memandu pakai GPS. Jadwal tidak bisa diubah setelah mulai.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        SwipeToConfirm(
                            text = "Geser untuk mulai",
                            onConfirm = { confirmed = true },
                            modifier = Modifier
                                .padding(top = 18.dp)
                                .onGloballyPositioned { coords ->
                                    val b = coords.boundsInRoot()
                                    // Ujung kanan tombol geser = posisi jempol setelah selesai.
                                    revealOrigin = Offset(b.right - b.height / 2f, b.center.y) - cardOrigin
                                }
                        )
                        TextButton(onClick = onDismiss, enabled = !confirmed) {
                            Text("Nanti dulu", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                if (countdown) {
                    CountdownContent(onFinished = onConfirm)
                }
            }
        }
    }
}

/** Hitung mundur layar penuh (dipakai juga dari Album): latar warna utama + [CountdownContent]. */
@Composable
internal fun StartCountdown(onFinished: () -> Unit) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            CountdownContent(onFinished = onFinished)
        }
    }
}

/**
 * 3-2-1-"Ayo!": tiap angka masuk dengan pegas di dalam cincin yang terisi selama angka itu tampil,
 * dengan getaran di setiap angka. Angka lama keluar dulu sebelum angka baru masuk (tidak bertumpuk).
 */
@Composable
private fun CountdownContent(onFinished: () -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val finished by rememberUpdatedState(onFinished)
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var step by remember { mutableIntStateOf(3) }
    val ring = remember { Animatable(0f) }
    val appear = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        val stepMs = if (reduceMotion) 350 else 800
        appear.animateTo(1f, tween(if (reduceMotion) 0 else 260))
        for (n in 3 downTo 1) {
            step = n
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            ring.snapTo(0f)
            ring.animateTo(1f, tween(stepMs, easing = LinearEasing))
        }
        step = 0
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        delay(if (reduceMotion) 200L else 520L)
        finished()
    }

    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Column(
        modifier = Modifier.graphicsLayer {
            alpha = appear.value
            translationY = (1f - appear.value) * 24.dp.toPx()
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(168.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 6.dp.toPx()
                val inset = stroke / 2f
                val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                drawCircle(onPrimary.copy(alpha = 0.18f), radius = size.minDimension / 2f - inset, style = Stroke(stroke))
                if (step > 0) {
                    drawArc(
                        color = onPrimary,
                        startAngle = -90f,
                        sweepAngle = 360f * ring.value,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                } else {
                    drawCircle(onPrimary, radius = size.minDimension / 2f - inset, style = Stroke(stroke))
                }
            }
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    (scaleIn(
                        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                        initialScale = 0.5f
                    ) + fadeIn(tween(160, delayMillis = 90))) togetherWith
                        (scaleOut(tween(120), targetScale = 1.3f) + fadeOut(tween(90)))
                },
                label = "countdown"
            ) { n ->
                Text(
                    text = if (n > 0) n.toString() else "Ayo!",
                    style = if (n > 0) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displaySmall,
                    color = onPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
                )
            }
        }
        Text(
            text = "Bersiap memulai perjalanan",
            style = MaterialTheme.typography.bodyLarge,
            color = onPrimary.copy(alpha = 0.85f)
        )
    }
}
