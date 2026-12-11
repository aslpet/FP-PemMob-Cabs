package com.example.fp_cabs.ui.chat

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.fp_cabs.R
import com.example.fp_cabs.model.ChatMessage
import com.example.fp_cabs.model.ChatUiState
import com.example.fp_cabs.ui.components.SwipeToConfirm
import com.example.fp_cabs.ui.components.pressScale
import com.example.fp_cabs.ui.components.staggeredAppear
import com.example.fp_cabs.ui.theme.LocalCabsColors
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.withFrameMillis
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Id sapaan awal dari ChatPlannerViewModel.resetChat(). */
private const val WELCOME_MESSAGE_ID = "msg_welcome"

/**
 * AI Planner bergaya aplikasi chat modern (pola Claude mobile): bilah atas minimal, balasan AI
 * berupa teks polos selebar layar yang muncul kata demi kata, pesan pengguna dalam gelembung
 * netral, dan kotak tulis berbentuk kartu (teks di atas, mikrofon & kirim di bawah).
 * Seluruh layar memakai satu palet (teal).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatPlannerScreen(
    uiState: ChatUiState,
    onSendMessage: (String) -> Unit,
    onUseGpsStartPoint: () -> Unit,
    onFinalizeItinerary: () -> Unit,
    onResetChat: () -> Unit,
    onClearError: () -> Unit,
    onRetry: () -> Unit,
    outerPadding: PaddingValues,
    showFinalizeOverlay: Boolean = true
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val haptics = LocalHapticFeedback.current
    val isImeVisible = WindowInsets.isImeVisible
    var inputText by remember { mutableStateOf("") }
    var autoFollowBottom by remember { mutableStateOf(true) }

    // Menutup keyboard & melepas fokus kolom teks. Dipanggil di setiap aksi yang bukan mengetik,
    // supaya keyboard tidak muncul sendiri (mis. saat "Buat itinerary" membuka layar tunggu).
    val dismissKeyboard: () -> Unit = {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }
    val sendFromOption: (String) -> Unit = { text ->
        autoFollowBottom = true
        dismissKeyboard()
        onSendMessage(text)
    }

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
        dismissKeyboard()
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
    // Belum ada obrolan selain sapaan awal: tampilkan layar sambutan, bukan pesan chat.
    // ("Ubah dengan AI" juga diawali satu pesan AI, tapi itu ringkasan rencana, bukan sapaan.)
    val isWelcomeOnly = uiState.messages.size == 1 &&
        uiState.messages[0].id == WELCOME_MESSAGE_ID &&
        !isBusy
    // Sapaan awal sudah diwakili layar sambutan, jadi tidak diulang di daftar obrolan
    // (tetap ada di percakapan yang dikirim ke AI).
    val visibleMessages = remember(uiState.messages) {
        uiState.messages.withIndex().filter { it.value.id != WELCOME_MESSAGE_ID }
    }
    val itemCount = visibleMessages.size + (if (uiState.isAiThinking) 1 else 0)
    val showSwipeFinalize = uiState.isReadyToFinalize() && !isWelcomeOnly && !isBusy && !isLocating

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            if (isImeVisible) dismissKeyboard()
            if (listState.canScrollForward) {
                autoFollowBottom = false
            }
        } else if (!listState.canScrollForward) {
            autoFollowBottom = true
        }
    }

    LaunchedEffect(uiState.messages.size, uiState.isAiThinking, showSwipeFinalize) {
        if (autoFollowBottom) {
            listState.scrollToBottomSmooth()
        }
    }

    var finalizeResetKey by remember { mutableIntStateOf(0) }
    var wasFinalizing by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isFinalizing, uiState.errorMessage) {
        if ((wasFinalizing && !uiState.isFinalizing) || uiState.errorMessage != null) {
            finalizeResetKey++
        }
        wasFinalizing = uiState.isFinalizing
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
                newChatEnabled = !uiState.isFinalizing,
                onNewChatClick = {
                    dismissKeyboard()
                    // Chat baru menghapus percakapan, jadi minta konfirmasi kalau sudah ada obrolan.
                    if (uiState.messages.size > 1) showResetDialog = true else onResetChat()
                }
            )

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val userBubbleMaxWidth = maxWidth * 0.8f
                val lastIndex = uiState.messages.lastIndex

                // Keyboard terbuka (area chat menyempit): geser daftar sebesar penyempitannya, supaya
                // pesan di bagian bawah ikut naik bersama keyboard alih-alih tertutup.
                val viewportPx = constraints.maxHeight
                var lastViewportPx by remember { mutableIntStateOf(viewportPx) }
                LaunchedEffect(viewportPx) {
                    val shrink = lastViewportPx - viewportPx
                    lastViewportPx = viewportPx
                    if (shrink > 0 && listState.layoutInfo.totalItemsCount > 0) {
                        listState.scrollBy(shrink.toFloat())
                    }
                }
                AnimatedContent(
                    targetState = isWelcomeOnly,
                    transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                    label = "welcome_or_chat"
                ) { welcome ->
                    if (welcome) {
                        PlannerWelcome(
                            prompts = uiState.quickReplies,
                            showGpsOption = uiState.isSuggestGpsStartPoint() && uiState.startPointLabel == null,
                            isLocating = isLocating,
                            onPromptClick = sendFromOption,
                            onGpsClick = requestGpsStartPoint
                        )
                    } else LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        items(visibleMessages, key = { it.value.id }) { (index, msg) ->
                            Box(modifier = Modifier.animateItem(fadeInSpec = tween(260), placementSpec = spring(stiffness = 400f))) {
                                if (msg.role == ChatMessage.Role.USER) {
                                    UserMessage(text = msg.text, maxWidth = userBubbleMaxWidth)
                                } else {
                                    // Pilihan jawaban hanya tampil di balasan AI terakhir.
                                    val isLatest = index == lastIndex && !isBusy && !isLocating
                                    val showGpsOption = isLatest &&
                                        uiState.isSuggestGpsStartPoint() &&
                                        uiState.startPointLabel == null
                                    val showQuestions = index == lastIndex && msg.questions.isNotEmpty()
                                    AiMessage(
                                        message = msg,
                                        isLatest = index == lastIndex,
                                        quickReplies = if (isLatest && !showQuestions) uiState.quickReplies else emptyList(),
                                        showGpsOption = showGpsOption,
                                        showQuestions = showQuestions,
                                        questionsEnabled = !isBusy && !isLocating,
                                        onQuickReply = sendFromOption,
                                        onGpsOption = requestGpsStartPoint,
                                        onStreamProgress = {
                                            if (autoFollowBottom) scope.launch { listState.revealBottom() }
                                        },
                                        onExtrasShown = {
                                            if (autoFollowBottom) scope.launch { listState.followBottom(anchorKey = msg.id) }
                                        }
                                    )
                                }
                            }
                        }

                        if (uiState.isAiThinking) {
                            item(key = "thinking") {
                                // Tanpa animasi keluar: balasan AI langsung menempati posisinya, tidak bertumpuk.
                                ThinkingIndicator(modifier = Modifier.animateItem(fadeInSpec = tween(220), fadeOutSpec = null))
                            }
                        }
                    }
                }

                // Dipanggil eksplisit: di dalam Column, overload ColumnScope.AnimatedVisibility ikut terpilih.
                androidx.compose.animation.AnimatedVisibility(
                    visible = showJumpToLatest && !isWelcomeOnly,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 10.dp)
                ) {
                    Surface(
                        onClick = {
                            autoFollowBottom = true
                            scope.launch {
                                listState.scrollToBottomSmooth()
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

            AnimatedVisibility(
                visible = showSwipeFinalize,
                enter = expandVertically(tween(220)) + fadeIn(tween(220)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(180))
            ) {
                SwipeToConfirm(
                    text = "Buat Itinerary",
                    releaseText = "Lepas untuk buat",
                    onConfirm = {
                        dismissKeyboard()
                        onFinalizeItinerary()
                    },
                    enabled = !isBusy && !isLocating,
                    resetKey = finalizeResetKey,
                    height = 52.dp,
                    trackPadding = 4.dp,
                    shape = RoundedCornerShape(14.dp),
                    thumbShape = RoundedCornerShape(10.dp),
                    trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                    nudgeIcon = true,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            Composer(
                value = inputText,
                onValueChange = { inputText = it },
                sendEnabled = inputText.isNotBlank() && !isBusy && !isLocating,
                onSend = {
                    val toSend = inputText
                    inputText = ""
                    autoFollowBottom = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    dismissKeyboard()
                    onSendMessage(toSend)
                },
                onVoice = if (voiceAvailable && !isBusy) {
                    {
                        dismissKeyboard()
                        runCatching { voiceLauncher.launch(speechIntent) }
                    }
                } else null
            )
        }

        if (showFinalizeOverlay) {
            FinalizeProgressOverlay(
                visible = uiState.isFinalizing,
                stageLabel = uiState.finalizingStageLabel
            )
        }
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

/** Gulir halus ke bagian paling bawah daftar chat (termasuk bagian akhir pesan AI yang panjang). */
private suspend fun LazyListState.scrollToBottomSmooth() {
    val total = layoutInfo.totalItemsCount
    if (total <= 0) return
    animateScrollToItem(total - 1)
    revealBottom()
}

/** Gulir secukupnya supaya bagian bawah item terakhir terlihat (tanpa melompat ke atas item). */
private suspend fun LazyListState.revealBottom() {
    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull() ?: return
    if (last.index != info.totalItemsCount - 1) {
        if (info.totalItemsCount > 0) animateScrollToItem(info.totalItemsCount - 1)
        return
    }
    val overflow = last.offset + last.size - (info.viewportEndOffset - info.afterContentPadding)
    if (overflow > 0) animateScrollBy(overflow.toFloat(), tween(220, easing = FastOutSlowInEasing))
}

/**
 * Selama pilihan/kartu pertanyaan sebuah balasan sedang terbuka, gulir mengikuti pertambahan tinggi
 * daftar agar opsi jawaban di bawah tetap terlihat.
 */
private suspend fun LazyListState.followBottom(anchorKey: Any, durationMs: Long = 450) {
    val start = withFrameMillis { it }
    while (true) {
        val now = withFrameMillis { it }
        if (canScrollForward) {
            val info = layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()
            if (last != null) {
                val overflow = last.offset + last.size - (info.viewportEndOffset - info.afterContentPadding)
                if (overflow > 0) {
                    scrollBy(overflow.toFloat())
                } else {
                    scrollBy(48f)
                }
            }
        }
        if (now - start >= durationMs) return
    }
}

/** Bilah atas minimal: logo Cabs di kiri, tombol chat baru di kanan. */
@Composable
private fun ChatTopBar(newChatEnabled: Boolean, onNewChatClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CabsLogo(size = 28.dp, modifier = Modifier.semantics { contentDescription = "Cabs" })
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onNewChatClick, enabled = newChatEnabled) {
            Icon(
                imageVector = Icons.Rounded.AddComment,
                contentDescription = "Chat baru",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** Logo Cabs (vector hitam), diwarnai teal supaya satu palet dengan layar. */
@Composable
internal fun CabsLogo(size: Dp, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    Image(
        painter = painterResource(R.drawable.ic_cabs_logo),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier.size(size)
    )
}

@Composable
private fun UserMessage(text: String, maxWidth: Dp) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = maxWidth)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}

/**
 * Balasan AI: teks polos selebar layar. Balasan yang baru datang dimunculkan kata demi kata
 * (tinggi teks sudah final sejak awal, jadi daftar tidak bergoyang); pilihan jawaban dan kartu
 * pertanyaan menyusul setelah teks selesai.
 */
@Composable
private fun AiMessage(
    message: ChatMessage,
    isLatest: Boolean,
    quickReplies: List<String>,
    showGpsOption: Boolean,
    showQuestions: Boolean,
    questionsEnabled: Boolean,
    onQuickReply: (String) -> Unit,
    onGpsOption: () -> Unit,
    onStreamProgress: () -> Unit,
    onExtrasShown: () -> Unit
) {
    // Hanya balasan terbaru yang baru saja tiba yang diketik ulang; riwayat langsung tampil.
    val animate = remember(message.id) {
        isLatest && System.currentTimeMillis() - message.timestamp < 5_000
    }
    var revealed by remember(message.id) { mutableStateOf(!animate) }
    val hasExtras = showGpsOption || quickReplies.isNotEmpty() || showQuestions
    val extrasVisible = revealed && hasExtras
    // Saat pilihan balasan yang baru tiba mulai terbuka, gulir mengikutinya.
    LaunchedEffect(extrasVisible) {
        if (extrasVisible && animate) onExtrasShown()
    }

    var thinkingExpanded by remember(message.id) { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (message.thinking.isNotBlank()) {
            ThinkingToggleBlock(
                thinking = message.thinking,
                expanded = thinkingExpanded,
                onToggle = { thinkingExpanded = !thinkingExpanded }
            )
        }
        StreamingText(
            text = message.text,
            animate = animate,
            onRevealProgress = { if (isLatest) onStreamProgress() },
            onDone = {
                revealed = true
                if (isLatest) onStreamProgress()
            }
        )
        AnimatedVisibility(
            visible = extrasVisible,
            enter = fadeIn(tween(240)) + expandVertically(tween(260, easing = FastOutSlowInEasing))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val offset = if (showGpsOption) 1 else 0
                if (showGpsOption) {
                    SuggestionOption(
                        text = "Gunakan lokasi GPS saya",
                        leadingIcon = Icons.Rounded.MyLocation,
                        emphasized = true,
                        onClick = onGpsOption,
                        modifier = Modifier.staggeredAppear(key = "${message.id}_gps", index = 0)
                    )
                }
                quickReplies.forEachIndexed { i, reply ->
                    SuggestionOption(
                        text = reply,
                        onClick = { onQuickReply(reply) },
                        modifier = Modifier.staggeredAppear(key = "${message.id}_qr_$i", index = i + offset)
                    )
                }
                if (showQuestions) {
                    AiQuestionCard(
                        messageId = message.id,
                        questions = message.questions,
                        enabled = questionsEnabled,
                        onSubmit = onQuickReply,
                        modifier = Modifier.staggeredAppear(key = "${message.id}_questions", index = 0)
                    )
                }
            }
        }
    }
}

@Composable
private fun ThinkingToggleBlock(
    thinking: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val muted = LocalCabsColors.current.textMuted
    val chevronRotation by animateFloatAsState(if (expanded) 180f else 0f, tween(200), label = "thinking_chevron")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .clickable(onClickLabel = if (expanded) "Tutup alur berpikir" else "Lihat alur berpikir", onClick = onToggle)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_spark),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Alur berpikir",
                style = MaterialTheme.typography.labelMedium,
                color = muted
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = muted,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { rotationZ = chevronRotation }
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(200)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                val blocks = remember(thinking) { parseAiMarkdownBlocks(thinking) }
                AiMarkdownBlockList(
                    blocks = blocks,
                    shownChars = Int.MAX_VALUE,
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    baseStyle = MaterialTheme.typography.bodySmall,
                    listItemSpacing = 4.dp,
                    sectionSpacing = 6.dp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }
    }
}

private sealed class AiBlock(val content: AnnotatedString) {
    class Heading(content: AnnotatedString) : AiBlock(content)
    class Bullet(content: AnnotatedString, val sub: Boolean) : AiBlock(content)
    class Numbered(val prefix: String, content: AnnotatedString) : AiBlock(content)
    class Paragraph(content: AnnotatedString) : AiBlock(content)
}

private val numberedListRegex = Regex("^(\\d+\\.)\\s+(.*)$")
private val standaloneBoldRegex = Regex("^\\*\\*([^*]+)\\*\\*$")

private fun parseAiMarkdownBlocks(raw: String): List<AiBlock> {
    val normalized = raw
        .replace("\\r\\n", "\n")
        .replace("\r\n", "\n")
        .replace("\\n", "\n")
        .trim()
    if (normalized.isEmpty()) return emptyList()

    val blocks = mutableListOf<AiBlock>()
    val paragraphBuffer = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraphBuffer.isEmpty()) return
        val joined = paragraphBuffer.joinToString("\n").trim()
        paragraphBuffer.clear()
        if (joined.isNotEmpty()) {
            blocks += AiBlock.Paragraph(buildInlineMarkdown(joined))
        }
    }

    for (rawLine in normalized.split("\n")) {
        val lineEndTrimmed = rawLine.trimEnd()
        val trimmed = lineEndTrimmed.trimStart()
        if (trimmed.isEmpty()) {
            flushParagraph()
            continue
        }
        if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
            flushParagraph()
            continue
        }
        val indentLen = lineEndTrimmed.length - trimmed.length
        val isHashHeading = trimmed.startsWith("#")
        val boldMatch = if (!isHashHeading) standaloneBoldRegex.matchEntire(trimmed) else null
        val numberedMatch = if (!isHashHeading && boldMatch == null) numberedListRegex.matchEntire(trimmed) else null

        when {
            isHashHeading -> {
                flushParagraph()
                val headingText = trimmed.dropWhile { it == '#' }.trimStart()
                blocks += AiBlock.Heading(buildInlineMarkdown(headingText))
            }
            boldMatch != null -> {
                flushParagraph()
                blocks += AiBlock.Heading(buildInlineMarkdown(boldMatch.groupValues[1].trim()))
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                flushParagraph()
                blocks += AiBlock.Bullet(
                    content = buildInlineMarkdown(trimmed.substring(2).trimStart()),
                    sub = indentLen >= 2
                )
            }
            numberedMatch != null -> {
                flushParagraph()
                blocks += AiBlock.Numbered(
                    prefix = numberedMatch.groupValues[1],
                    content = buildInlineMarkdown(numberedMatch.groupValues[2].trimStart())
                )
            }
            else -> {
                paragraphBuffer += trimmed
            }
        }
    }
    flushParagraph()
    return blocks
}

private fun buildInlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    val len = text.length
    while (i < len) {
        if (i + 1 < len && text[i] == '*' && text[i + 1] == '*') {
            val end = text.indexOf("**", i + 2)
            if (end > i + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                    append(text.substring(i + 2, end))
                }
                i = end + 2
                continue
            }
        }
        if (text[i] == '*') {
            val end = text.indexOf('*', i + 1)
            if (end > i + 1) {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(text.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
        }
        if (text[i] == '`') {
            val end = text.indexOf('`', i + 1)
            if (end > i + 1) {
                append(text.substring(i + 1, end))
                i = end + 1
                continue
            }
        }
        append(text[i])
        i++
    }
}

@Composable
private fun AiMarkdownBlockList(
    blocks: List<AiBlock>,
    shownChars: Int,
    textColor: Color,
    baseStyle: TextStyle,
    listItemSpacing: Dp = 6.dp,
    sectionSpacing: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val fadeLen = 24
    val offsets = remember(blocks) {
        var cursor = 0
        blocks.map { b ->
            val start = cursor
            cursor += b.content.length
            start
        }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        blocks.forEachIndexed { index, block ->
            if (index > 0) {
                val prev = blocks[index - 1]
                val bothList = (prev is AiBlock.Bullet || prev is AiBlock.Numbered) &&
                    (block is AiBlock.Bullet || block is AiBlock.Numbered)
                val gap = when {
                    block is AiBlock.Heading -> sectionSpacing + 2.dp
                    bothList -> listItemSpacing
                    else -> sectionSpacing
                }
                Spacer(modifier = Modifier.size(gap))
            }
            val blockStart = offsets[index]
            val localShown = (shownChars - blockStart).coerceIn(0, block.content.length)
            val markerAlpha = if (localShown > 0) 1f else 0f
            val styled = remember(block.content, localShown, textColor) {
                buildAnnotatedString {
                    append(block.content)
                    val len = block.content.length
                    val solidEnd = if (localShown >= len) len else (localShown - fadeLen).coerceAtLeast(0)
                    if (solidEnd > 0) addStyle(SpanStyle(color = textColor), 0, solidEnd)
                    if (localShown > solidEnd) addStyle(SpanStyle(color = textColor.copy(alpha = 0.45f)), solidEnd, localShown)
                    if (localShown < len) addStyle(SpanStyle(color = Color.Transparent), localShown, len)
                }
            }
            when (block) {
                is AiBlock.Heading -> {
                    Text(
                        text = styled,
                        style = baseStyle.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is AiBlock.Bullet -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = if (block.sub) 14.dp else 0.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = if (block.sub) "◦" else "•",
                            style = baseStyle,
                            color = LocalCabsColors.current.textMuted.copy(alpha = markerAlpha),
                            modifier = Modifier.width(16.dp)
                        )
                        Text(
                            text = styled,
                            style = baseStyle.copy(lineHeight = (baseStyle.fontSize.value + 6f).sp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is AiBlock.Numbered -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = block.prefix,
                            style = baseStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = textColor.copy(alpha = markerAlpha),
                            modifier = Modifier.width(24.dp)
                        )
                        Text(
                            text = styled,
                            style = baseStyle.copy(lineHeight = (baseStyle.fontSize.value + 6f).sp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is AiBlock.Paragraph -> {
                    Text(
                        text = styled,
                        style = baseStyle.copy(lineHeight = (baseStyle.fontSize.value + 6f).sp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Teks yang "diketik" kata demi kata. Seluruh teks sudah ikut diukur dari awal (bagian yang belum
 * muncul dibuat transparan), sehingga tinggi pesan tidak berubah dan daftar tidak meloncat.
 * Beberapa kata di ujung dibuat memudar supaya kemunculannya halus.
 */
@Composable
private fun StreamingText(
    text: String,
    animate: Boolean,
    onRevealProgress: () -> Unit = {},
    onDone: () -> Unit
) {
    val color = MaterialTheme.colorScheme.onSurface
    val blocks = remember(text) { parseAiMarkdownBlocks(text) }
    val plain = remember(blocks) { blocks.joinToString("") { it.content.text } }
    var shown by remember(text) { mutableIntStateOf(if (animate) 0 else plain.length) }
    LaunchedEffect(text) {
        if (!animate) return@LaunchedEffect
        val stops = buildList {
            plain.forEachIndexed { i, c -> if (c == ' ' || c == '\n') add(i) }
            add(plain.length)
        }
        val totalMs = (plain.length * 7L).coerceIn(500L, 1_800L)
        val stepMs = (totalMs / stops.size.coerceAtLeast(1)).coerceAtLeast(8L)
        stops.forEachIndexed { idx, stop ->
            shown = stop
            if (idx % 6 == 0) onRevealProgress()
            delay(stepMs)
        }
        shown = plain.length
        onDone()
    }
    AiMarkdownBlockList(
        blocks = blocks,
        shownChars = shown,
        textColor = color,
        baseStyle = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = plain }
    )
}

@Composable
private fun SuggestionOption(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    emphasized: Boolean = false
) {
    val press = remember { MutableInteractionSource() }
    Surface(
        interactionSource = press,
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = if (emphasized) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (emphasized) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
            .pressScale(press)
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = LocalCabsColors.current.textMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** Kata kerja yang bergantian selama AI berpikir (selalu dimulai dari "Berpikir"). */
private val ThinkingVerbs = listOf(
    "Berpikir",
    "Menimbang",
    "Meracik rencana",
    "Membuka peta",
    "Merangkai rute",
    "Mencicipi pilihan",
    "Menjelajah ide",
    "Mengintip kalender"
)

/**
 * Indikator "AI sedang berpikir": bintang kecil yang berkelip, kata kerja yang berganti tiap
 * beberapa detik dengan kilau berjalan, dan lama menunggu setelah beberapa detik, supaya
 * pengguna tahu prosesnya masih berjalan, bukan macet.
 */
@Composable
private fun ThinkingIndicator(modifier: Modifier = Modifier) {
    val verbs = remember { listOf(ThinkingVerbs.first()) + ThinkingVerbs.drop(1).shuffled() }
    var verbIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3_000)
            verbIndex = (verbIndex + 1) % verbs.size
        }
    }

    val transition = rememberInfiniteTransition(label = "thinking")
    val sweep by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(tween(1_600, easing = LinearEasing)),
        label = "thinking_shimmer"
    )
    val accent = MaterialTheme.colorScheme.primary
    val shine = MaterialTheme.colorScheme.background

    Row(
        modifier = modifier
            .padding(vertical = 4.dp)
            .clearAndSetSemantics { contentDescription = "AI sedang berpikir" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ThinkingSpark(size = 16.dp)
        AnimatedContent(
            targetState = verbs[verbIndex],
            transitionSpec = {
                (slideInVertically(tween(320)) { it / 2 } + fadeIn(tween(320))) togetherWith
                    (slideOutVertically(tween(240)) { -it / 2 } + fadeOut(tween(200))) using
                    SizeTransform(clip = false)
            },
            label = "thinking_verb"
        ) { verb ->
            Text(
                text = "$verb…",
                style = MaterialTheme.typography.bodyMedium,
                color = accent,
                modifier = Modifier
                    // Lapisan terpisah supaya pita kilau hanya mewarnai huruf (SrcAtop), bukan latar.
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val band = size.width * 0.35f
                        val x = size.width * sweep
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, shine.copy(alpha = 0.6f), Color.Transparent),
                                startX = x - band,
                                endX = x + band
                            ),
                            blendMode = BlendMode.SrcAtop
                        )
                    }
            )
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

/**
 * Kotak tulis berbentuk kartu: kolom teks multi-baris di atas, lalu baris tombol di bawah
 * (mikrofon dan kirim bulat). Tombol kirim berubah warna saat ada teks.
 */
@Composable
private fun Composer(
    value: String,
    onValueChange: (String) -> Unit,
    sendEnabled: Boolean,
    onSend: () -> Unit,
    /** null = HP tidak punya pengenal suara; tombol mikrofon tidak ditampilkan. */
    onVoice: (() -> Unit)? = null
) {
    val cabsColors = LocalCabsColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 8.dp)
    ) {
        Column(modifier = Modifier.padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 8.dp)) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                maxLines = 6,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                "Ceritakan rencana perjalananmu…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = cabsColors.textMuted,
                                maxLines = 1
                            )
                        }
                        inner()
                    }
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Spacer(Modifier.weight(1f))
                if (onVoice != null) {
                    IconButton(onClick = onVoice) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Bicara ke AI",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                val container by animateColorAsState(
                    if (sendEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    tween(180),
                    label = "send_bg"
                )
                val content by animateColorAsState(
                    if (sendEnabled) MaterialTheme.colorScheme.onPrimary else cabsColors.textMuted,
                    tween(180),
                    label = "send_fg"
                )
                val press = remember { MutableInteractionSource() }
                Surface(
                    interactionSource = press,
                    onClick = onSend,
                    enabled = sendEnabled,
                    shape = CircleShape,
                    color = container,
                    contentColor = content,
                    modifier = Modifier
                        .pressScale(press)
                        .size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "Kirim pesan",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
