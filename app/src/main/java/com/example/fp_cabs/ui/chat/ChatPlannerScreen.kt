package com.example.fp_cabs.ui.chat

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.fp_cabs.model.ChatMessage
import com.example.fp_cabs.model.ChatUiState
import com.example.fp_cabs.ui.theme.LocalCabsColors
import kotlinx.coroutines.launch

private val BubbleShape = RoundedCornerShape(20.dp)
private val OptionShape = RoundedCornerShape(12.dp)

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
                val aiBubbleMaxWidth = maxWidth * 0.9f
                val userBubbleMaxWidth = maxWidth * 0.8f
                val lastIndex = uiState.messages.lastIndex
                // Belum ada obrolan selain sapaan awal: tampilkan layar sambutan, bukan gelembung chat.
                val isWelcomeOnly = uiState.messages.size == 1 &&
                    uiState.messages[0].role == ChatMessage.Role.MODEL &&
                    !isBusy

                if (isWelcomeOnly) {
                    PlannerWelcome(
                        prompts = uiState.quickReplies,
                        showGpsOption = uiState.isSuggestGpsStartPoint() && uiState.startPointLabel == null,
                        onPromptClick = onSendMessage,
                        onGpsClick = requestGpsStartPoint
                    )
                } else LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(uiState.messages, key = { _, msg -> msg.id }) { index, msg ->
                        if (msg.role == ChatMessage.Role.USER) {
                            UserMessageBubble(text = msg.text, maxWidth = userBubbleMaxWidth)
                        } else {
                            // Pilihan jawaban hanya tampil di balasan AI terakhir.
                            val isLatest = index == lastIndex && !isBusy
                            val showGpsOption = isLatest &&
                                uiState.isSuggestGpsStartPoint() &&
                                uiState.startPointLabel == null
                            AiMessageBubble(
                                text = msg.text,
                                maxWidth = aiBubbleMaxWidth,
                                quickReplies = if (isLatest) uiState.quickReplies else emptyList(),
                                showGpsOption = showGpsOption,
                                onQuickReply = onSendMessage,
                                onGpsOption = requestGpsStartPoint
                            )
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
                sendEnabled = inputText.isNotBlank() && !isBusy,
                onSend = {
                    val toSend = inputText
                    inputText = ""
                    onSendMessage(toSend)
                }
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
    val isBusy = uiState.isAiThinking || uiState.isFinalizing
    val status = when {
        uiState.isFinalizing -> uiState.finalizingStageLabel ?: "Menyusun itinerary…"
        uiState.isAiThinking -> "Sedang berpikir…"
        else -> "Siap merencanakan perjalananmu"
    }

    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(cabsColors.aiContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = cabsColors.aiAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Cabs Planner",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isBusy) cabsColors.aiAccent else cabsColors.textMuted,
                        maxLines = 1
                    )
                }
            }
        },
        actions = {
            IconButton(onClick = onNewChatClick, enabled = !uiState.isFinalizing) {
                Icon(
                    imageVector = Icons.Rounded.AddComment,
                    contentDescription = "Chat baru"
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}

@Composable
private fun UserMessageBubble(text: String, maxWidth: Dp) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            shape = BubbleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.widthIn(max = maxWidth)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun AiMessageBubble(
    text: String,
    maxWidth: Dp,
    quickReplies: List<String>,
    showGpsOption: Boolean,
    onQuickReply: (String) -> Unit,
    onGpsOption: () -> Unit
) {
    val hasOptions = showGpsOption || quickReplies.isNotEmpty()

    Surface(
        shape = BubbleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.widthIn(max = maxWidth)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (hasOptions) {
                Spacer(modifier = Modifier.size(2.dp))
                if (showGpsOption) {
                    SuggestionOption(
                        text = "Gunakan lokasi GPS saya",
                        leadingIcon = Icons.Rounded.LocationOn,
                        emphasized = true,
                        onClick = onGpsOption
                    )
                }
                quickReplies.forEach { reply ->
                    SuggestionOption(text = reply, onClick = { onQuickReply(reply) })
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
    emphasized: Boolean = false
) {
    val borderColor = if (emphasized) {
        MaterialTheme.colorScheme.primary
    } else {
        LocalCabsColors.current.outlineStrong
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(OptionShape)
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
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant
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

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(cabsColors.aiContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = cabsColors.aiAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Rencanamu siap disusun",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Cabs Planner",
                        style = MaterialTheme.typography.bodySmall,
                        color = cabsColors.textMuted
                    )
                }
            }
            Text(
                text = "Cabs akan mengubah obrolan ini menjadi jadwal lengkap: urutan tempat, jam, dan rute di peta. Kamu masih bisa mengeditnya nanti.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Buat itinerary")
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
        shape = RoundedCornerShape(16.dp),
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
    onSend: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            TextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = { Text("Ceritakan rencana perjalananmu…") },
                textStyle = MaterialTheme.typography.bodyLarge,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.weight(1f)
            )
            FilledIconButton(
                onClick = onSend,
                enabled = sendEnabled,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Kirim pesan",
                    modifier = Modifier.size(20.dp)
                )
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
