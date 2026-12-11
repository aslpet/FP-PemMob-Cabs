package com.example.fp_cabs.ui.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.model.AiQuestion
import com.example.fp_cabs.ui.theme.LocalCabsColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val OTHER = "Lainnya"

/**
 * Kartu tanya-jawab dari AI: satu pertanyaan per halaman dengan pilihan sekali ketuk, opsi
 * "Lainnya" untuk jawaban bebas, dan tombol lewati. Semua jawaban dikirim sebagai satu pesan
 * ("Budget: Hemat\nKuliner: Pedas, Manis") lewat [onSubmit].
 */
@Composable
fun AiQuestionCard(
    messageId: String,
    questions: List<AiQuestion>,
    enabled: Boolean,
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cabs = LocalCabsColors.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    // Jawaban per pertanyaan. "Lainnya" disimpan sebagai pilihan + teks terpisah.
    val selected = remember(messageId) { mutableStateListOf(*Array(questions.size) { emptySet<String>() }) }
    val otherText = remember(messageId) { mutableStateListOf(*Array(questions.size) { "" }) }
    var index by remember(messageId) { mutableIntStateOf(0) }
    var direction by remember(messageId) { mutableIntStateOf(1) }

    fun answerOf(i: Int): List<String> {
        val q = questions[i]
        val picked = q.options.filter { it in selected[i] }.toMutableList()
        if (OTHER in selected[i] && otherText[i].isNotBlank()) picked += otherText[i].trim()
        return picked
    }

    fun goTo(i: Int) {
        direction = if (i > index) 1 else -1
        index = i
    }

    val isLast = index == questions.lastIndex
    fun submit() = onSubmit(AiQuestion.formatAnswers(questions, questions.indices.map { answerOf(it) }))

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Tab per pertanyaan: yang sudah dijawab diberi centang, bisa diketuk untuk kembali.
            if (questions.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    questions.forEachIndexed { i, q ->
                        val current = i == index
                        val answered = answerOf(i).isNotEmpty()
                        val bg by animateColorAsState(
                            if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer, tween(200), label = "tab_bg"
                        )
                        Row(
                            modifier = Modifier
                                .background(bg, CircleShape)
                                .clickable(enabled = enabled, role = Role.Tab) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    goTo(i)
                                }
                                .semantics { this.selected = current }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val fg = if (current) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                            if (answered) Icon(Icons.Rounded.Check, contentDescription = "Sudah dijawab", tint = fg, modifier = Modifier.size(14.dp))
                            Text(q.header, style = MaterialTheme.typography.labelMedium, color = fg)
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = index,
                transitionSpec = {
                    (slideInHorizontally(tween(220)) { it / 6 * direction } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(180)) { -it / 6 * direction } + fadeOut(tween(150)))
                },
                label = "question_page"
            ) { i ->
                val q = questions[i]
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(q.question, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    if (q.isMultiSelect) {
                        Text("Boleh pilih lebih dari satu", style = MaterialTheme.typography.bodySmall, color = cabs.textMuted)
                    }
                    Spacer(Modifier.size(2.dp))
                    (q.options + OTHER).forEach { option ->
                        val isSelected = option in selected[i]
                        OptionRow(
                            text = option,
                            selected = isSelected,
                            multiSelect = q.isMultiSelect,
                            enabled = enabled,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val now = selected[i]
                                selected[i] = when {
                                    q.isMultiSelect -> if (isSelected) now - option else now + option
                                    isSelected -> emptySet()
                                    else -> setOf(option)
                                }
                                // Pilihan tunggal (bukan "Lainnya") langsung lanjut ke pertanyaan berikutnya.
                                if (!q.isMultiSelect && !isSelected && option != OTHER && i < questions.lastIndex) {
                                    scope.launch {
                                        delay(260)
                                        if (index == i) goTo(i + 1)
                                    }
                                }
                            }
                        )
                        if (option == OTHER) {
                            AnimatedVisibility(
                                visible = isSelected,
                                enter = expandVertically(tween(200)) + fadeIn(tween(200)),
                                exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
                            ) {
                                OtherField(
                                    value = otherText[i],
                                    onValueChange = { otherText[i] = it },
                                    onDone = { if (isLast) submit() else goTo(i + 1) }
                                )
                            }
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${index + 1}/${questions.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = cabs.textMuted
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    enabled = enabled,
                    onClick = {
                        // Lewati = kosongkan jawaban pertanyaan ini.
                        selected[index] = emptySet()
                        if (isLast) submit() else goTo(index + 1)
                    }
                ) { Text("Lewati", style = MaterialTheme.typography.labelLarge, color = cabs.textMuted) }
                Spacer(Modifier.size(4.dp))
                Button(
                    enabled = enabled,
                    onClick = { if (isLast) submit() else goTo(index + 1) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(if (isLast) "Kirim jawaban" else "Lanjut", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun OptionRow(text: String, selected: Boolean, multiSelect: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val cabs = LocalCabsColors.current
    val border by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else cabs.outlineStrong.copy(alpha = 0.6f), tween(150), label = "opt_border")
    val bg by animateColorAsState(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, tween(150), label = "opt_bg")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(bg, MaterialTheme.shapes.small)
            .border(1.dp, border, MaterialTheme.shapes.small)
            .clickable(enabled = enabled, role = if (multiSelect) Role.Checkbox else Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Lingkaran (pilih satu) atau kotak (pilih banyak), terisi saat dipilih.
        val shape = if (multiSelect) MaterialTheme.shapes.extraSmall else CircleShape
        Box(
            modifier = Modifier
                .size(20.dp)
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, shape)
                .border(1.5.dp, if (selected) MaterialTheme.colorScheme.primary else cabs.outlineStrong, shape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun OtherField(value: String, onValueChange: (String) -> Unit, onDone: () -> Unit) {
    val cabs = LocalCabsColors.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .semantics { contentDescription = "Jawaban lainnya" },
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                if (value.isEmpty()) {
                    Text("Tulis jawabanmu…", style = MaterialTheme.typography.bodyMedium, color = cabs.textMuted)
                }
                inner()
            }
        }
    )
}
