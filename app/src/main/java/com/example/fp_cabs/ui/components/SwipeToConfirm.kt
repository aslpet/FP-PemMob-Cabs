package com.example.fp_cabs.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val TrackHeight = 64.dp
private val TrackPadding = 6.dp

/** Lewat dari titik ini (pecahan lintasan) saat dilepas = dikonfirmasi. */
private const val CONFIRM_THRESHOLD = 0.8f

/** Lemparan cepat juga dianggap konfirmasi, asalkan sudah lewat titik ini. */
private const val FLING_THRESHOLD = 0.4f
private const val FLING_VELOCITY = 1800f

/**
 * Tombol "geser untuk konfirmasi": jempol bulat digeser ke kanan sampai ujung.
 * Dipakai untuk aksi yang tidak bisa dibatalkan (mulai perjalanan, lanjut ke hari berikutnya).
 *
 * - Getaran kecil di setiap seperempat lintasan, getaran konfirmasi saat selesai.
 * - Dilepas sebelum [CONFIRM_THRESHOLD]: jempol memantul kembali ke awal.
 * - TalkBack: tombol biasa (ketuk dua kali) dengan label [text], tanpa harus menggeser.
 * - Setelah terkonfirmasi, jempol tetap di ujung dengan tanda centang. Ubah [resetKey] untuk
 *   mengembalikannya (misalnya kalau aksi gagal).
 *
 * @param accent warna jempol & isi lintasan; bawaannya warna utama tema.
 */
@Composable
fun SwipeToConfirm(
    text: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    resetKey: Any? = null,
    icon: ImageVector = Icons.Rounded.KeyboardDoubleArrowRight,
    accent: Color = MaterialTheme.colorScheme.primary,
    onAccent: Color = MaterialTheme.colorScheme.onPrimary,
    height: Dp = TrackHeight,
    trackPadding: Dp = TrackPadding,
    shape: Shape = CircleShape,
    thumbShape: Shape = CircleShape,
    releaseText: String? = null,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    borderColor: Color? = null,
    nudgeIcon: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    val currentOnConfirm by rememberUpdatedState(onConfirm)

    val offset = remember { Animatable(0f) }
    var confirmed by remember { mutableStateOf(false) }
    var lastTick by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }

    // Kembalikan ke awal hanya saat resetKey berubah (bukan saat pertama tampil).
    var seenResetKey by remember { mutableStateOf(resetKey) }
    LaunchedEffect(resetKey) {
        if (resetKey != seenResetKey) {
            seenResetKey = resetKey
            confirmed = false
            lastTick = 0
            if (reduceMotion) offset.snapTo(0f) else offset.animateTo(0f, spring(dampingRatio = 0.7f))
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .alpha(if (enabled) 1f else 0.5f)
            .background(trackColor, shape)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, shape) else Modifier)
    ) {
        val thumbSize = height - trackPadding * 2
        val maxOffsetPx = with(density) { (maxWidth - thumbSize - trackPadding * 2).toPx() }.coerceAtLeast(1f)
        val progress = (offset.value / maxOffsetPx).coerceIn(0f, 1f)
        val readyToRelease = !confirmed && dragging && progress >= CONFIRM_THRESHOLD

        var wasReadyToRelease by remember { mutableStateOf(false) }
        LaunchedEffect(readyToRelease) {
            if (readyToRelease && !wasReadyToRelease) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            wasReadyToRelease = readyToRelease
        }

        fun confirm() {
            if (confirmed || !enabled) return
            confirmed = true
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            scope.launch {
                if (reduceMotion) offset.snapTo(maxOffsetPx)
                else offset.animateTo(maxOffsetPx, spring(stiffness = Spring.StiffnessMediumLow))
                currentOnConfirm()
            }
        }

        // Isi lintasan yang ikut memanjang di belakang jempol.
        Box(
            modifier = Modifier
                .padding(trackPadding)
                .width(thumbSize + with(density) { offset.value.toDp() })
                .fillMaxHeight()
                .background(accent.copy(alpha = 0.16f + 0.14f * progress), shape)
        )

        // Label di tengah memudar saat jempol mendekat; ada kilau berjalan sebagai petunjuk geser.
        if (releaseText != null && readyToRelease) {
            Text(
                text = releaseText,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(start = thumbSize + trackPadding * 2, end = trackPadding * 3)
            )
        } else {
            ShimmerLabel(
                text = text,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                highlight = accent,
                animate = enabled && !confirmed && !dragging && !reduceMotion,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(start = thumbSize + trackPadding * 2, end = trackPadding * 3)
                    .alpha((1f - progress * 1.6f).coerceIn(0f, 1f))
            )
        }

        val nudgeDp = if (nudgeIcon && enabled && !confirmed && !dragging && !reduceMotion) {
            val nudgeTransition = rememberInfiniteTransition(label = "swipeNudge")
            val x by nudgeTransition.animateFloat(
                initialValue = 0f,
                targetValue = 3f,
                animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
                label = "swipeNudgeX"
            )
            x.dp
        } else {
            0.dp
        }

        Box(
            modifier = Modifier
                .padding(trackPadding)
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .size(thumbSize)
                .scale(if (dragging) 1.06f else 1f)
                .shadow(if (dragging) 4.dp else 2.dp, thumbShape, clip = false)
                .background(accent, thumbShape)
                .semantics(mergeDescendants = true) {
                    contentDescription = text
                    role = Role.Button
                    stateDescription = if (confirmed) "Sudah dikonfirmasi" else "Geser ke kanan atau ketuk dua kali"
                    if (!enabled || confirmed) disabled()
                    onClick(label = text) { confirm(); true }
                }
                .draggable(
                    enabled = enabled && !confirmed,
                    orientation = Orientation.Horizontal,
                    onDragStarted = { dragging = true },
                    state = rememberDraggableState { delta ->
                        val next = (offset.value + delta).coerceIn(0f, maxOffsetPx)
                        scope.launch { offset.snapTo(next) }
                        val tick = (next / maxOffsetPx * 4).toInt().coerceIn(0, 3)
                        if (tick > lastTick) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        lastTick = tick
                    },
                    onDragStopped = { velocity ->
                        dragging = false
                        val p = offset.value / maxOffsetPx
                        if (p >= CONFIRM_THRESHOLD || (velocity > FLING_VELOCITY && p >= FLING_THRESHOLD)) {
                            confirm()
                        } else {
                            lastTick = 0
                            if (reduceMotion) offset.snapTo(0f)
                            else offset.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = confirmed || readyToRelease,
                transitionSpec = { (scaleIn(initialScale = 0.4f) + fadeIn()) togetherWith fadeOut() },
                label = "swipeThumbIcon"
            ) { done ->
                Icon(
                    imageVector = if (done) Icons.Rounded.Check else icon,
                    contentDescription = null,
                    tint = onAccent,
                    modifier = Modifier
                        .offset(x = if (done) 0.dp else nudgeDp)
                        .size(if (height < 52.dp) 20.dp else 24.dp)
                )
            }
        }
    }
}

/** Teks dengan kilau yang berjalan dari kiri ke kanan, seperti "slide to unlock". */
@Composable
private fun ShimmerLabel(
    text: String,
    color: Color,
    highlight: Color,
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val style = MaterialTheme.typography.labelLarge
    if (!animate) {
        Text(text, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
        return
    }
    val shift by rememberInfiniteTransition(label = "swipeShimmer").animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "swipeShimmerShift"
    )
    val brush = Brush.linearGradient(
        colorStops = arrayOf(
            0f to color,
            (shift - 0.15f).coerceIn(0f, 1f) to color,
            shift.coerceIn(0f, 1f) to highlight,
            (shift + 0.15f).coerceIn(0f, 1f) to color,
            1f to color
        ),
        start = androidx.compose.ui.geometry.Offset(0f, 0f),
        end = androidx.compose.ui.geometry.Offset(600f, 0f)
    )
    Text(
        text = text,
        style = style.merge(TextStyle(brush = brush)),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}
