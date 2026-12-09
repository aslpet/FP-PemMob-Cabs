package com.example.fp_cabs.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/**
 * Memulai perjalanan (pola Strava): bottom sheet ringkas → geser untuk mulai → hitung mundur
 * 3-2-1 layar penuh → [onConfirm]. Status SAVED → IN_PROGRESS tidak bisa dikembalikan (dibatasi
 * Firestore rules), jadi geseran mencegah mulai karena ketukan tidak sengaja.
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
    var counting by remember { mutableStateOf(false) }

    if (!counting) {
        CabsBottomSheet(onDismissRequest = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = tripTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle ?: "Cabs memandu pakai GPS. Jadwal tidak bisa diubah setelah mulai.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SwipeToConfirm(text = "Geser untuk mulai", onConfirm = { counting = true })
            }
        }
    } else {
        StartCountdown(onFinished = onConfirm)
    }
}

/** Hitung mundur layar penuh 3-2-1-"Ayo!", dengan getaran di setiap angka. */
@Composable
internal fun StartCountdown(onFinished: () -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val finished by rememberUpdatedState(onFinished)
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var step by remember { mutableIntStateOf(3) }

    LaunchedEffect(Unit) {
        val stepMs = if (reduceMotion) 350L else 750L
        for (n in 3 downTo 1) {
            step = n
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            delay(stepMs)
        }
        step = 0
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        delay(if (reduceMotion) 200L else 450L)
        finished()
    }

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
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), initialScale = 0.4f) +
                            fadeIn(tween(120))) togetherWith (scaleOut(tween(150), targetScale = 1.6f) + fadeOut(tween(150)))
                    },
                    label = "countdown"
                ) { n ->
                    Text(
                        text = if (n > 0) n.toString() else "Ayo!",
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
                    )
                }
                Text(
                    text = "Bersiap memulai perjalanan",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                )
            }
        }
    }
}
