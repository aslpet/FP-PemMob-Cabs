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
    private final List<AiQuestion> questions;

    public AiChatResponse(
            @NonNull String replyText,
            @Nullable List<String> quickReplies,
            boolean suggestGpsStartPoint,
            boolean readyToFinalize
    ) {
        this(replyText, quickReplies, suggestGpsStartPoint, readyToFinalize, null);
    }

    public AiChatResponse(
            @NonNull String replyText,
            @Nullable List<String> quickReplies,
            boolean suggestGpsStartPoint,
            boolean readyToFinalize,
            @Nullable List<AiQuestion> questions
    ) {
        this.questions = questions != null
                ? Collections.unmodifiableList(questions)
                : Collections.emptyList();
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

    /** Pertanyaan pilihan untuk kartu tanya-jawab; kosong kalau AI tidak bertanya. */
    @NonNull
    public List<AiQuestion> getQuestions() {
        return questions;
    }
}
