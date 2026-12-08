package com.example.fp_cabs.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/** True kalau pengguna mematikan animasi di Opsi developer / Aksesibilitas. */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * Elemen sedikit mengecil saat ditekan (micro-interaction), lalu memantul kembali saat dilepas.
 * [interactionSource] harus sama dengan yang dipakai komponen yang bisa diklik.
 */
@Composable
fun Modifier.pressScale(interactionSource: InteractionSource, pressedScale: Float = 0.96f): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press_scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Elemen "meletup" dari kecil ke ukuran penuh dengan pantulan pegas saat pertama tampil,
 * mis. tanda centang ketika sebuah tempat selesai dikunjungi.
 */
@Composable
fun Modifier.popIn(): Modifier {
    val reduceMotion = rememberReduceMotion()
    val scale = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
    }
    return this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/**
 * Angka gaya Indonesia: titik pemisah ribuan ("285.000"), koma desimal ("18,4").
 * Angka tanpa pemisah ribuan tapi bertitik ("4.5") juga diterima sebagai desimal.
 */
private val NumberPattern = Regex("""\d{1,3}(?:\.\d{3})+(?:,\d+)?|\d+(?:[.,]\d+)?""")

private class NumberPart(val range: IntRange, val value: Double, val decimals: Int, val decimalSep: Char, val grouped: Boolean) {
    fun format(v: Double): String {
        val fixed = String.format(Locale.US, "%.${decimals}f", v)
        val intPart = fixed.substringBefore('.')
        val fracPart = if (decimals > 0) fixed.substringAfter('.') else ""
        val intText = if (grouped) intPart.reversed().chunked(3).joinToString(".").reversed() else intPart
        return if (decimals > 0) "$intText$decimalSep$fracPart" else intText
    }
}

private fun parseFirstNumber(text: String): NumberPart? {
    val match = NumberPattern.find(text) ?: return null
    val raw = match.value
    val grouped = Regex("""^\d{1,3}(?:\.\d{3})+""").containsMatchIn(raw)
    val decimalSep = if (grouped) ',' else raw.firstOrNull { it == ',' || it == '.' } ?: ','
    val normalized = if (grouped) raw.replace(".", "").replace(',', '.') else raw.replace(',', '.')
    val value = normalized.toDoubleOrNull() ?: return null
    val decimals = if (normalized.contains('.')) normalized.substringAfter('.').length else 0
    return NumberPart(match.range, value, decimals, decimalSep, grouped)
}

/**
 * Menghitung naik angka pertama di [text]: dari 0 saat pertama tampil, lalu dari nilai lama ke
 * nilai baru kalau angkanya berubah. Contoh: "18,4 km", "3/5", "Rp285.000". Teks tanpa angka
 * dikembalikan apa adanya, dan hasil akhirnya selalu sama persis dengan [text].
 */
@Composable
fun rememberCountUp(text: String, durationMillis: Int = 700): String {
    val part = remember(text) { parseFirstNumber(text) }
    val reduceMotion = rememberReduceMotion()
    val target = part?.value ?: 0.0
    val animated = remember { Animatable(if (reduceMotion) target.toFloat() else 0f) }
    LaunchedEffect(target) {
        if (reduceMotion) animated.snapTo(target.toFloat())
        else animated.animateTo(target.toFloat(), tween(durationMillis, easing = FastOutSlowInEasing))
    }
    if (part == null || animated.value == target.toFloat()) return text
    return text.replaceRange(part.range, part.format(animated.value.toDouble()))
}
