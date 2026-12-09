package com.example.fp_cabs.ui.chat

import com.example.fp_cabs.ui.components.pressScale
import androidx.compose.foundation.interaction.MutableInteractionSource
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.fp_cabs.R
import com.example.fp_cabs.model.ChatMessage
import com.example.fp_cabs.model.ChatUiState
import com.example.fp_cabs.ui.components.staggeredAppear
import com.example.fp_cabs.ui.theme.LocalCabsColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatPlannerScreen(
    uiState: ChatUiState,
    onSendMessage: (String) -> Unit,
    onUseGpsStartPoint: () -> Unit,
    onFinalizeItinerary: () -> Unit,
    onResetChat: () -> Unit,
    onClearError: () -> Unit,
    onRetry: () -> Unit,
    outerPadding: PaddingValues
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }

    // Input suara: memakai pengenal suara bawaan HP (bahasa Indonesia). Hasilnya masuk ke kolom
    // teks dulu supaya bisa dicek/diedit sebelum dikirim. Tidak perlu izin mikrofon di aplikasi ini.
    val speechIntent = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Ceritakan rencana perjalananmu")
        }
    }
    val voiceAvailable = remember { speechIntent.resolveActivity(context.packageManager) != null }
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        if (spoken.isNotEmpty()) {
            val combined = if (inputText.isBlank()) spoken else inputText.trimEnd() + " " + spoken
            inputText = combined.replaceFirstChar { it.uppercase() }
        }
    }
    var showResetDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onUseGpsStartPoint()
        }
    }

    val requestGpsStartPoint: () -> Unit = {
        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFine) {
            onUseGpsStartPoint()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val isBusy = uiState.isAiThinking || uiState.isFinalizing
    val isLocating = uiState.isLocatingStartPoint
    val showFinalizeCard = uiState.isReadyToFinalize() && !uiState.isAiThinking
    val itemCount = uiState.messages.size +
        (if (uiState.isAiThinking) 1 else 0) +
        (if (showFinalizeCard) 1 else 0)

    LaunchedEffect(uiState.messages.size, uiState.isAiThinking, showFinalizeCard) {
        if (itemCount > 0) {
            listState.animateScrollToItem(itemCount - 1)
        }
    }

    val showJumpToLatest by remember { derivedStateOf { listState.canScrollForward } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(outerPadding)
            .consumeWindowInsets(outerPadding)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ChatTopBar(
                uiState = uiState,
                onNewChatClick = {
                    // Chat baru menghapus percakapan, jadi minta konfirmasi kalau sudah ada obrolan.
                    if (uiState.messages.size > 1) showResetDialog = true else onResetChat()
                }
            )

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val aiBubbleMaxWidth = maxWidth * 0.85f
                val userBubbleMaxWidth = maxWidth * 0.76f
                val lastIndex = uiState.messages.lastIndex
                // Belum ada obrolan selain sapaan awal: tampilkan layar sambutan, bukan gelembung chat.
                // ("Ubah dengan AI" juga diawali satu pesan AI, tapi itu ringkasan rencana, bukan sapaan.)
                val isWelcomeOnly = uiState.messages.size == 1 &&
                    uiState.messages[0].id == "msg_welcome" &&
                    !isBusy

                if (isWelcomeOnly) {
                    PlannerWelcome(
                        prompts = uiState.quickReplies,
                        showGpsOption = uiState.isSuggestGpsStartPoint() && uiState.startPointLabel == null,
                        isLocating = isLocating,
                        onPromptClick = onSendMessage,
                        onGpsClick = requestGpsStartPoint
                    )
                } else LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(uiState.messages, key = { _, msg -> msg.id }) { index, msg ->
                        if (msg.role == ChatMessage.Role.USER) {
                            UserMessageBubble(text = msg.text, maxWidth = userBubbleMaxWidth)
                        } else {
                            // Pilihan jawaban hanya tampil di balasan AI terakhir.
                            val isLatest = index == lastIndex && !isBusy && !isLocating
                            val showGpsOption = isLatest &&
                                uiState.isSuggestGpsStartPoint() &&
                                uiState.startPointLabel == null
                            // Kartu pertanyaan hanya untuk balasan AI terakhir yang belum dijawab.
                            val showQuestions = index == lastIndex && msg.questions.isNotEmpty()
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                AiMessageBubble(
                                    messageId = msg.id,
                                    text = msg.text,
                                    maxWidth = aiBubbleMaxWidth,
                                    quickReplies = if (isLatest && !showQuestions) uiState.quickReplies else emptyList(),
                                    showGpsOption = showGpsOption,
                                    onQuickReply = onSendMessage,
                                    onGpsOption = requestGpsStartPoint
                                )
                                if (showQuestions) {
                                    AiQuestionCard(
                                        messageId = msg.id,
                                        questions = msg.questions,
                                        enabled = !isBusy && !isLocating,
                                        onSubmit = onSendMessage,
                                        modifier = Modifier.staggeredAppear(key = "${msg.id}_questions", index = 1)
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.isAiThinking) {
                        item(key = "thinking") { TypingIndicator() }
                    }

                    if (showFinalizeCard) {
                        item(key = "finalize") {
                            FinalizeCard(
                                enabled = !isBusy,
                                onClick = onFinalizeItinerary
                            )
                        }
                    }
                }

                // Dipanggil eksplisit: di dalam Column, overload ColumnScope.AnimatedVisibility ikut terpilih.
                androidx.compose.animation.AnimatedVisibility(
                    visible = showJumpToLatest,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                ) {
                    Surface(
                        onClick = {
                            scope.launch {
                                if (itemCount > 0) listState.animateScrollToItem(itemCount - 1)
                            }
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Ke pesan terbaru",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            uiState.errorMessage?.let { error ->
                ErrorBanner(
                    message = error,
                    onDismiss = onClearError,
                    onRetry = if (uiState.isRetryAvailable) onRetry else null
                )
            }

            ChatInputBar(
                value = inputText,
                onValueChange = { inputText = it },
                sendEnabled = inputText.isNotBlank() && !isBusy && !isLocating,
                onSend = {
                    val toSend = inputText
                    inputText = ""
                    onSendMessage(toSend)
                },
                onVoice = if (voiceAvailable && !isBusy) {
                    { runCatching { voiceLauncher.launch(speechIntent) } }
                } else null
            )
        }

        FinalizeProgressOverlay(
            visible = uiState.isFinalizing,
            stageLabel = uiState.finalizingStageLabel
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Mulai chat baru?") },
            text = { Text("Percakapan saat ini akan dihapus. Itinerary yang sudah disimpan tidak terpengaruh.") },
            confirmButton = {
                TextButton(onClick = {
                    showResetDialog = false
                    onResetChat()
                }) { Text("Mulai baru") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatTopBar(
    uiState: ChatUiState,
    onNewChatClick: () -> Unit
) {
    val cabsColors = LocalCabsColors.current
    val isBusy = uiState.isAiThinking || uiState.isFinalizing || uiState.isLocatingStartPoint
    val status = when {
        uiState.isFinalizing -> uiState.finalizingStageLabel ?: "Menyusun itinerary…"
        uiState.isAiThinking -> "Sedang berpikir…"
        uiState.isLocatingStartPoint -> "Mencari lokasimu…"
        else -> "Siap merencanakan perjalananmu"
    }

    // Figma: planner header — ubin spark AI, judul + status, tombol "+" untuk chat baru.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(cabsColors.aiContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_spark),
                contentDescription = null,
                tint = cabsColors.aiAccent,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Cabs Planner",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = if (isBusy) cabsColors.aiAccent else cabsColors.textMuted,
                maxLines = 1
            )
        }
        FilledIconButton(
            onClick = onNewChatClick,
            enabled = !uiState.isFinalizing,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_plus),
                contentDescription = "Chat baru",
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// Figma: bubble bersudut 18 dengan satu sudut 6 dp ke arah pengirim.
private val UserBubbleShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 6.dp, bottomStart = 18.dp)
private val AiBubbleShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 6.dp)

@Composable
private fun UserMessageBubble(text: String, maxWidth: Dp) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            shape = UserBubbleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.widthIn(max = maxWidth)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

/** Label "✦ Cabs" di atas isi bubble AI. */
@Composable
private fun AiLabel() {
    val aiAccent = LocalCabsColors.current.aiAccent
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            painter = painterResource(R.drawable.ic_spark),
            contentDescription = null,
            tint = aiAccent,
            modifier = Modifier.size(14.dp)
        )
        Text("Cabs", style = MaterialTheme.typography.labelMedium, color = aiAccent)
    }
}

@Composable
private fun AiMessageBubble(
    messageId: String,
    text: String,
    maxWidth: Dp,
    quickReplies: List<String>,
    showGpsOption: Boolean,
    onQuickReply: (String) -> Unit,
    onGpsOption: () -> Unit
) {
    val hasOptions = showGpsOption || quickReplies.isNotEmpty()

    Surface(
        shape = AiBubbleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.widthIn(max = maxWidth)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AiLabel()
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (hasOptions) {
                Spacer(modifier = Modifier.size(2.dp))
                // Pilihan jawaban muncul satu per satu, sekali saja per pesan.
                val offset = if (showGpsOption) 1 else 0
                if (showGpsOption) {
                    SuggestionOption(
                        text = "Gunakan lokasi GPS saya",
                        leadingIcon = Icons.Rounded.LocationOn,
                        emphasized = true,
                        onClick = onGpsOption,
                        modifier = Modifier.staggeredAppear(key = "${messageId}_gps", index = 0)
                    )
                }
                quickReplies.forEachIndexed { i, reply ->
                    SuggestionOption(
                        text = reply,
                        onClick = { onQuickReply(reply) },
                        modifier = Modifier.staggeredAppear(key = "${messageId}_qr_$i", index = i + offset)
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestionOption(
    text: String,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
    emphasized: Boolean = false,
    modifier: Modifier = Modifier
) {
    val borderColor = if (emphasized) {
        MaterialTheme.colorScheme.primary
    } else {
        LocalCabsColors.current.outlineStrong
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .dashedBorder(color = borderColor, cornerRadius = 12.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun TypingIndicator() {
    val transition = rememberInfiniteTransition(label = "typing")
    val dotColor = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = AiBubbleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(3) { index ->
                val alpha by transition.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(500),
                        repeatMode = RepeatMode.Reverse,
                        initialStartOffset = StartOffset(index * 160)
                    ),
                    label = "typingDot$index"
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .graphicsLayer { this.alpha = alpha }
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
    }
}

@Composable
private fun FinalizeCard(enabled: Boolean, onClick: () -> Unit) {
    val cabsColors = LocalCabsColors.current

    // Figma: ready card — kartu warna AI (indigo), karena isinya hasil AI.
    Surface(
        shape = MaterialTheme.shapes.large,
        color = cabsColors.aiContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_spark),
                    contentDescription = null,
                    tint = cabsColors.aiAccent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Rencanamu siap disusun",
                    style = MaterialTheme.typography.titleMedium,
                    color = cabsColors.onAiContainer
                )
            }
            Text(
                text = "Cabs akan mengubah obrolan ini menjadi jadwal lengkap: urutan tempat, jam, dan rute di peta. Kamu masih bisa mengeditnya nanti.",
                style = MaterialTheme.typography.bodyMedium,
                color = cabsColors.onAiContainer
            )
            val press = remember { MutableInteractionSource() }
            Button(
                interactionSource = press,
                onClick = onClick,
                enabled = enabled,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = cabsColors.aiAccent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier.pressScale(press).heightIn(min = 40.dp)
            ) {
                Text("Buat itinerary", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    onDismiss: () -> Unit,
    onRetry: (() -> Unit)?
) {
    val buttonColors = ButtonDefaults.textButtonColors(
        contentColor = MaterialTheme.colorScheme.error
    )

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 2.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
            }
            Row(
                modifier = Modifier.align(Alignment.End),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(onClick = onDismiss, colors = buttonColors) {
                    Text("Tutup")
                }
                if (onRetry != null) {
                    TextButton(onClick = onRetry, colors = buttonColors) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Coba lagi")
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    sendEnabled: Boolean,
    onSend: () -> Unit,
    /** null = HP tidak punya pengenal suara; tombol mikrofon tidak ditampilkan. */
    onVoice: (() -> Unit)? = null
) {
    // Figma: input bar — pill surface 28 dp, teks mulai 18 dp, tombol kirim bulat 44 dp.
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp),
                decorationBox = { inner ->
                    Box(
                        modifier = Modifier.heightIn(min = 44.dp).padding(vertical = 11.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                "Ceritakan rencana perjalananmu…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = LocalCabsColors.current.textMuted,
                                maxLines = 1
                            )
                        }
                        inner()
                    }
                }
            )
            // Kolom kosong: tombol mikrofon. Sudah ada teks: tombol kirim (pola aplikasi chat umumnya).
            val showMic = onVoice != null && value.isBlank()
            AnimatedContent(
                targetState = showMic,
                transitionSpec = {
                    (fadeIn(tween(150)) + scaleIn(tween(150), initialScale = 0.8f)) togetherWith
                        (fadeOut(tween(100)) + scaleOut(tween(100), targetScale = 0.8f))
                },
                label = "send_or_mic"
            ) { mic ->
                if (mic) {
                    FilledIconButton(
                        onClick = { onVoice?.invoke() },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Bicara ke AI",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else {
                    FilledIconButton(
                        onClick = onSend,
                        enabled = sendEnabled,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_send),
                            contentDescription = "Kirim pesan",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Border putus-putus, dipakai untuk pilihan jawaban di dalam bubble AI. */
private fun Modifier.dashedBorder(
    color: Color,
    cornerRadius: Dp,
    strokeWidth: Dp = 1.dp
): Modifier = drawBehind {
    val stroke = Stroke(
        width = strokeWidth.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
    )
    val inset = stroke.width / 2
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(size.width - stroke.width, size.height - stroke.width),
        cornerRadius = CornerRadius(cornerRadius.toPx() - inset),
        style = stroke
    )
}
