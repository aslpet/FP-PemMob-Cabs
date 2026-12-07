package com.example.fp_cabs.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Getaran singkat untuk momen penting di perjalanan. Memakai View.performHapticFeedback,
 * jadi tidak butuh izin VIBRATE dan otomatis mati kalau pengguna mematikan getaran sentuh.
 */
@Stable
class CabsHaptics internal constructor(private val view: View) {

    /** Momen berhasil: tiba di tujuan, hari/trip selesai, foto tersimpan. */
    fun success() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(type)
    }

    /** Ketukan ringan: tombol shutter, memilih opsi. */
    fun tick() {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }
}

@Composable
fun rememberCabsHaptics(): CabsHaptics {
    val view = LocalView.current
    return remember(view) { CabsHaptics(view) }
}
