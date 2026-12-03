package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * Structured response parsed from Gemini Mode 1 conversational JSON.
 */
public final class AiChatResponse {
    private final String replyText;
    private final List<String> quickReplies;
    private final boolean suggestGpsStartPoint;
    private final boolean readyToFinalize;

    public AiChatResponse(
            @NonNull String replyText,
            @Nullable List<String> quickReplies,
            boolean suggestGpsStartPoint,
            boolean readyToFinalize
    ) {
        this.replyText = replyText;
        this.quickReplies = quickReplies != null
                ? Collections.unmodifiableList(quickReplies)
                : Collections.emptyList();
        this.suggestGpsStartPoint = suggestGpsStartPoint;
        this.readyToFinalize = readyToFinalize;
    }

    @NonNull
    public String getReplyText() {
        return replyText;
    }

    @NonNull
    public List<String> getQuickReplies() {
        return quickReplies;
    }

    public boolean isSuggestGpsStartPoint() {
        return suggestGpsStartPoint;
    }

    public boolean isReadyToFinalize() {
        return readyToFinalize;
    }
}
