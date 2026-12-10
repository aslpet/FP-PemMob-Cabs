package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * Represents a single chat message in the AI Chat Planner.
 */
public final class ChatMessage {
    public enum Role {
        USER,
        MODEL
    }

    private final String id;
    private final Role role;
    private final String text;
    private final List<String> quickReplies;
    private final long timestamp;
    private final List<AiQuestion> questions;
    private final String thinking;

    public ChatMessage(
            @NonNull String id,
            @NonNull Role role,
            @NonNull String text,
            @Nullable List<String> quickReplies,
            long timestamp
    ) {
        this(id, role, text, quickReplies, timestamp, null, "");
    }

    public ChatMessage(
            @NonNull String id,
            @NonNull Role role,
            @NonNull String text,
            @Nullable List<String> quickReplies,
            long timestamp,
            @Nullable List<AiQuestion> questions
    ) {
        this(id, role, text, quickReplies, timestamp, questions, "");
    }

    public ChatMessage(
            @NonNull String id,
            @NonNull Role role,
            @NonNull String text,
            @Nullable List<String> quickReplies,
            long timestamp,
            @Nullable List<AiQuestion> questions,
            @Nullable String thinking
    ) {
        this.questions = questions != null
                ? Collections.unmodifiableList(questions)
                : Collections.emptyList();
        this.id = id;
        this.role = role;
        this.text = text;
        this.quickReplies = quickReplies != null
                ? Collections.unmodifiableList(quickReplies)
                : Collections.emptyList();
        this.timestamp = timestamp;
        this.thinking = thinking != null ? thinking.trim() : "";
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public Role getRole() {
        return role;
    }

    @NonNull
    public String getText() {
        return text;
    }

    @NonNull
    public List<String> getQuickReplies() {
        return quickReplies;
    }

    public long getTimestamp() {
        return timestamp;
    }

    /** Pertanyaan pilihan dari AI di pesan ini (kartu tanya-jawab). */
    @NonNull
    public List<AiQuestion> getQuestions() {
        return questions;
    }

    /** Alur berpikir singkat AI di pesan ini; kosong untuk pesan pengguna atau sapaan awal. */
    @NonNull
    public String getThinking() {
        return thinking;
    }
}
