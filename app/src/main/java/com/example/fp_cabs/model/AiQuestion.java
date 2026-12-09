package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pertanyaan pilihan dari AI ("Budget-nya kira-kira?" → Hemat / Sedang / Bebas), ditampilkan sebagai
 * kartu yang bisa dijawab dengan sekali ketuk. Selalu ada opsi "Lainnya" untuk jawaban bebas di UI.
 */
public final class AiQuestion {
    public static final int MAX_QUESTIONS = 3;
    public static final int MIN_OPTIONS = 2;
    public static final int MAX_OPTIONS = 4;
    static final int MAX_HEADER_CHARS = 14;

    /** Label pendek, mis. "Budget" atau "Transportasi". */
    private final String header;
    private final String question;
    private final List<String> options;
    private final boolean multiSelect;

    public AiQuestion(@NonNull String header, @NonNull String question, @NonNull List<String> options, boolean multiSelect) {
        this.header = header;
        this.question = question;
        this.options = Collections.unmodifiableList(new ArrayList<>(options));
        this.multiSelect = multiSelect;
    }

    @NonNull
    public String getHeader() {
        return header;
    }

    @NonNull
    public String getQuestion() {
        return question;
    }

    @NonNull
    public List<String> getOptions() {
        return options;
    }

    public boolean isMultiSelect() {
        return multiSelect;
    }

    /**
     * Membuat pertanyaan dari keluaran AI yang belum tentu rapi. Null kalau tidak layak ditampilkan
     * (tanpa teks pertanyaan, atau opsinya kurang dari {@link #MIN_OPTIONS} setelah dibersihkan).
     */
    @Nullable
    public static AiQuestion sanitize(@Nullable String header, @Nullable String question,
                                      @Nullable List<String> rawOptions, boolean multiSelect) {
        String q = question != null ? question.trim() : "";
        if (q.isEmpty() || rawOptions == null) return null;
        List<String> opts = new ArrayList<>();
        for (String o : rawOptions) {
            if (o == null) continue;
            String t = o.trim();
            if (t.isEmpty() || t.equalsIgnoreCase("lainnya") || containsIgnoreCase(opts, t)) continue;
            opts.add(t);
            if (opts.size() == MAX_OPTIONS) break;
        }
        if (opts.size() < MIN_OPTIONS) return null;
        String h = header != null ? header.trim() : "";
        if (h.isEmpty()) h = "Pertanyaan";
        if (h.length() > MAX_HEADER_CHARS) h = h.substring(0, MAX_HEADER_CHARS).trim();
        return new AiQuestion(h, q, opts, multiSelect);
    }

    /**
     * Ringkasan jawaban yang dikirim sebagai pesan pengguna, satu baris per pertanyaan:
     * "Budget: Hemat". Pertanyaan yang dilewati ditulis "terserah". [answers] sejajar dengan
     * [questions]; elemen null/kosong = dilewati.
     */
    @NonNull
    public static String formatAnswers(@NonNull List<AiQuestion> questions, @NonNull List<List<String>> answers) {
        StringBuilder sb = new StringBuilder();
        boolean anyAnswered = false;
        for (int i = 0; i < questions.size(); i++) {
            List<String> a = i < answers.size() ? answers.get(i) : null;
            boolean answered = a != null && !a.isEmpty();
            anyAnswered |= answered;
            if (sb.length() > 0) sb.append('\n');
            sb.append(questions.get(i).getHeader()).append(": ")
                    .append(answered ? String.join(", ", a) : "terserah");
        }
        if (!anyAnswered) return "Terserah kamu saja untuk detail-detail itu.";
        return sb.toString();
    }

    private static boolean containsIgnoreCase(List<String> list, String value) {
        for (String s : list) {
            if (s.equalsIgnoreCase(value)) return true;
        }
        return false;
    }
}
