package com.example.fp_cabs.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlin.math.hypot

/**
 * Menutup keyboard dan melepas fokus input ketika pengguna mengetuk area layar di luar kolom teks.
 * Menggunakan [PointerEventPass.Final] agar sentuhan pada TextField, tombol, maupun scroll tidak
 * pernah terganggu: hanya ketukan yang tidak dikonsumsi oleh komponen anak yang menutup keyboard.
 */
fun Modifier.dismissKeyboardOnTapOutside(): Modifier = composed {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    pointerInput(Unit) {
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            var wasConsumed = down.isConsumed
            var isTap = true
            val startPos = down.position

            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Final)
                val anyPressed = event.changes.any { it.pressed }
                for (change in event.changes) {
                    if (change.isConsumed) wasConsumed = true
                    val dist = hypot(
                        change.position.x - startPos.x,
                        change.position.y - startPos.y
                    )
                    if (dist > touchSlop) {
                        isTap = false
                    }
                }
                if (!anyPressed) break
            }

            if (isTap && !wasConsumed) {
                focusManager.clearFocus(force = true)
                keyboard?.hide()
            }
        }
    }
}
