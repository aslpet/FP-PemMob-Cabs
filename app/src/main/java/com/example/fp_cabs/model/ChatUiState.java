package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * Immutable UI state snapshot for ChatPlannerScreen.
 */
public final class ChatUiState {
    private final List<ChatMessage> messages;
    private final List<String> quickReplies;
    private final boolean isAiThinking;
    private final boolean isFinalizing;
    @Nullable
    private final String finalizingStageLabel;
    private final boolean suggestGpsStartPoint;
    private final boolean readyToFinalize;
    @Nullable
    private final String startPointLabel;
    @Nullable
    private final Double startLat;
    @Nullable
    private final Double startLng;
    @Nullable
    private final String errorMessage;
    private final boolean retryAvailable;
    private final boolean locatingStartPoint;

    public ChatUiState(
            @NonNull List<ChatMessage> messages,
            @NonNull List<String> quickReplies,
            boolean isAiThinking,
            boolean isFinalizing,
            @Nullable String finalizingStageLabel,
            boolean suggestGpsStartPoint,
            boolean readyToFinalize,
            @Nullable String startPointLabel,
            @Nullable Double startLat,
            @Nullable Double startLng,
            @Nullable String errorMessage,
            boolean retryAvailable,
            boolean locatingStartPoint
    ) {
        this.messages = Collections.unmodifiableList(messages);
        this.quickReplies = Collections.unmodifiableList(quickReplies);
        this.isAiThinking = isAiThinking;
        this.isFinalizing = isFinalizing;
        this.finalizingStageLabel = finalizingStageLabel;
        this.suggestGpsStartPoint = suggestGpsStartPoint;
        this.readyToFinalize = readyToFinalize;
        this.startPointLabel = startPointLabel;
        this.startLat = startLat;
        this.startLng = startLng;
        this.errorMessage = errorMessage;
        this.retryAvailable = retryAvailable;
        this.locatingStartPoint = locatingStartPoint;
    }

    @NonNull
    public List<ChatMessage> getMessages() {
        return messages;
    }

    @NonNull
    public List<String> getQuickReplies() {
        return quickReplies;
    }

    public boolean isAiThinking() {
        return isAiThinking;
    }

    public boolean isFinalizing() {
        return isFinalizing;
    }

    @Nullable
    public String getFinalizingStageLabel() {
        return finalizingStageLabel;
    }

    public boolean isSuggestGpsStartPoint() {
        return suggestGpsStartPoint;
    }

    public boolean isReadyToFinalize() {
        return readyToFinalize;
    }

    @Nullable
    public String getStartPointLabel() {
        return startPointLabel;
    }

    @Nullable
    public Double getStartLat() {
        return startLat;
    }

    @Nullable
    public Double getStartLng() {
        return startLng;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }

    /** True jika error terakhir berasal dari aksi yang bisa diulang lewat tombol "Coba lagi". */
    /** True selama lokasi GPS diambil dan diubah jadi nama tempat. */
    public boolean isLocatingStartPoint() {
        return locatingStartPoint;
    }

    public boolean isRetryAvailable() {
        return retryAvailable;
    }
}
