package com.example.fp_cabs.data.remote;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.fp_cabs.data.repository.AuthRepository;
import com.example.fp_cabs.domain.PlaceCategory;
import com.example.fp_cabs.model.AiQuestion;
import com.example.fp_cabs.model.AiChatResponse;
import com.example.fp_cabs.model.ChatMessage;
import com.example.fp_cabs.model.Itinerary;
import com.example.fp_cabs.model.ItineraryStatus;
import com.example.fp_cabs.model.ItineraryStop;
import com.example.fp_cabs.model.ReplanSuggestion;
import com.example.fp_cabs.model.StopStatus;
import com.example.fp_cabs.util.AppExecutors;
import com.example.fp_cabs.util.ResultCallback;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * OkHttp + Gson client for Gemini AI via Cloudflare Worker Proxy (Chat, Structured Itinerary, Mid-Trip Re-plan).
 */
public final class GeminiApiClient {
    private static final MediaType JSON_MEDIA = MediaType.get("application/json; charset=utf-8");

    /** Jenis permintaan, diteruskan ke proxy sebagai "requestKind" untuk memilih batas waktu. */
    private enum RequestKind {
        /** Balasan chat singkat. */
        CHAT("chat"),
        /** Output JSON besar (finalisasi itinerary, replan); bisa butuh puluhan detik. */
        ITINERARY("itinerary");

        private final String wireName;

        RequestKind(String wireName) {
            this.wireName = wireName;
        }
    }

    /** Untuk chat. readTimeout harus lebih besar dari CHAT_GEMINI_TIMING.totalBudgetMs di proxy (38 detik). */
    private final OkHttpClient client;
    /** Untuk itinerary/replan. readTimeout harus lebih besar dari LONG_GEMINI_TIMING.totalBudgetMs (90 detik). */
    private final OkHttpClient longClient;
    private final Gson gson;
    private final AppExecutors executors;
    private final ApiConfigManager apiConfigManager;
    private final AuthRepository authRepository;

    public GeminiApiClient(
            @NonNull AppExecutors executors,
            @NonNull ApiConfigManager apiConfigManager,
            @NonNull AuthRepository authRepository
    ) {
        this.executors = executors;
        this.apiConfigManager = apiConfigManager;
        this.authRepository = authRepository;
        this.gson = new Gson();
        this.client = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(45, TimeUnit.SECONDS)
                .writeTimeout(45, TimeUnit.SECONDS)
                .build();
        this.longClient = client.newBuilder()
                .readTimeout(100, TimeUnit.SECONDS)
                .build();
    }

    public boolean hasProxyConfigured() {
        return !apiConfigManager.getProxyBaseUrl().isEmpty();
    }

    public void sendChatTurn(
            @NonNull List<ChatMessage> history,
            @NonNull ResultCallback<AiChatResponse> callback
    ) {
        executors.io().execute(() -> {
            try {
                String systemPrompt =
                        "Kamu adalah asisten perencana perjalanan Cabs yang ramah dan ringkas dalam Bahasa Indonesia.\n" +
                        todayContext() +
                        "Aturan percakapan 3 tahap:\n" +
                        "1. Tahap 1: Pastikan 3 informasi utama terkumpul: Kapan (tanggal/jam/berapa hari), Di mana (kota/kawasan), dan Ngapain (aktivitas/tujuan). Jika belum lengkap, tanyakan dengan ramah.\n" +
                        "2. Tahap 2: Begitu 3 informasi utama terkumpul, berikan gambaran saran rencana awal yang ringkas, lalu ajukan 1-3 pertanyaan personalisasi yang adaptif & relevan (misal budget, moda transport, mood/pace, kuliner/pantangan, atau teman perjalanan) — jangan kaku seperti checklist.\n" +
                        "Pertanyaan pilihan WAJIB lewat field questions, bukan ditulis di replyText: tiap pertanyaan punya header (label 1-2 kata, maks 14 huruf, mis. \"Budget\"), question (kalimat tanya singkat), options (2-4 jawaban singkat yang saling berbeda, tanpa \"Lainnya\" karena aplikasi menambahkannya sendiri), dan multiSelect (true kalau boleh pilih lebih dari satu, mis. jenis kuliner). replyText cukup berisi saran ringkas + ajakan menjawab kartu pertanyaan. Kalau ada questions, kosongkan quickReplies. Jangan tanyakan lagi hal yang sudah dijawab pengguna.\n" +
                        "3. Tahap 3: Layani revisi pengguna. Set readyToFinalize=true HANYA setelah 3 informasi utama terkumpul DAN kamu sudah memberi saran awal.\n" +
                        "Set suggestGpsStartPoint=true jika menanyakan titik awal keberangkatan relevan.\n" +
                        "Field thinking opsional: isi singkat (2-3 poin '- ') HANYA untuk jawaban yang menyusun saran rencana, revisi rute/biaya, atau ringkasan; KOSONGKAN (\"\") untuk sapaan, jawaban singkat, atau sekadar menanyakan detail awal.\n" +
                        "Format replyText rapi: gunakan **tebal** untuk judul atau nama tempat penting dan daftar '- ', pisahkan bagian dengan baris kosong, jangan pakai '###', tabel, simbol '|', atau baris 'Perjalanan ke ...'.\n" +
                        "Selalu kembalikan JSON murni dengan format:\n" +
                        "{\"thinking\":\"\",\"replyText\":\"...\",\"quickReplies\":[\"...\"],\"questions\":[{\"header\":\"...\",\"question\":\"...\",\"options\":[\"...\"],\"multiSelect\":false}],\"suggestGpsStartPoint\":false,\"readyToFinalize\":false}";

                JsonObject body = new JsonObject();
                body.add("systemInstruction", buildTextPartObject(systemPrompt));
                body.add("contents", buildContentsArray(history));

                JsonObject genConfig = new JsonObject();
                genConfig.addProperty("responseMimeType", "application/json");
                genConfig.addProperty("temperature", 0.7);
                body.add("generationConfig", genConfig);

                String rawText = executeGenerateContent(body, RequestKind.CHAT);
                AiChatResponse parsed = parseChatResponse(rawText);
                executors.runOnMain(() -> callback.onSuccess(parsed));
            } catch (Exception e) {
                String msg = e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Gagal menghubungi Gemini AI.";
                executors.runOnMain(() -> callback.onError(msg));
            }
        });
    }

    private static final String[] DAY_NAMES = {"Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu"};

    /**
     * Tanggal & jam lokal hari ini untuk prompt. Tanpa ini model menebak tahun sendiri (pernah menghasilkan 2023)
     * atau menyarankan jam yang sudah lewat untuk perjalanan hari ini.
     */
    @NonNull
    public static String todayContext() {
        Calendar now = Calendar.getInstance();
        String date = String.format(Locale.US, "%04d-%02d-%02d",
                now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
        String time = String.format(Locale.US, "%02d:%02d",
                now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE));
        String dayName = DAY_NAMES[now.get(Calendar.DAY_OF_WEEK) - 1];
        return "Hari ini " + dayName + ", " + date + " pukul " + time + " waktu lokal. Hitung \"besok\", \"akhir pekan\", dan tanggal lain " +
                "dari tanggal ini, jangan pakai tanggal yang sudah lewat, dan untuk perjalanan hari ini jangan sarankan jam atau sesi yang sudah lewat dari pukul " + time + ".\n";
    }

    @NonNull
    public Itinerary generateStructuredItineraryBlocking(
            @NonNull List<ChatMessage> history,
            @Nullable String startLocationLabel,
            @Nullable Double startLat,
            @Nullable Double startLng
    ) throws IOException {
        StringBuilder promptBuilder = new StringBuilder();
        promptBuilder.append("Ubah seluruh percakapan di atas menjadi itinerary perjalanan JSON yang realistis dan terstruktur.\n");
        promptBuilder.append(todayContext());
        if (startLocationLabel != null && !startLocationLabel.isEmpty()) {
            promptBuilder.append("Titik awal pengguna: ").append(startLocationLabel);
            if (startLat != null && startLng != null) {
                promptBuilder.append(" (lat=").append(startLat).append(", lng=").append(startLng).append(")");
            }
            promptBuilder.append(".\n");
        }
        promptBuilder.append(
                "Aturan wajib:\n" +
                "- transportMode harus salah satu dari: drive, motorcycle, walk, bicycle, transit.\n" +
                "- Setiap stop adalah satu tempat/aktivitas di lokasi fisik nyata. JANGAN membuat stop bertuliskan \"Perjalanan dari X ke Y\" karena rute antar-tempat dihitung otomatis oleh sistem.\n" +
                "- searchQuery WAJIB berisi SATU lokasi fisik nyata yang spesifik untuk TomTom Geocoding (format: \"Nama Tempat Resmi, Jalan/Kawasan, Kota\"), TANPA kata kerja aktivitas (jangan tulis \"Makan siang di...\" atau tanda kurung).\n" +
                "- category wajib salah satu dari: " + PlaceCategory.promptList() + ".\n" +
                "- startTime & endTime berformat HH:mm, kronologis per dayNumber (1..totalDays).\n" +
                "- notes boleh diisi tips penting yang ringkas, atau string kosong \"\" jika tidak ada catatan khusus.\n" +
                "Kembalikan JSON dengan skema:\n" +
                "{\"title\":\"...\",\"city\":\"...\",\"startDate\":\"YYYY-MM-DD\",\"endDate\":\"YYYY-MM-DD\"," +
                "\"totalDays\":1,\"transportMode\":\"motorcycle\",\"totalEstimatedBudget\":250000," +
                "\"stops\":[{\"dayNumber\":1,\"order\":1,\"name\":\"...\",\"searchQuery\":\"...\",\"category\":\"...\"," +
                "\"startTime\":\"09:00\",\"endTime\":\"10:30\",\"durationMinutes\":90,\"estimatedCost\":50000,\"notes\":\"\"}]}"
        );

        List<ChatMessage> augmented = new ArrayList<>(history);
        augmented.add(new ChatMessage(
                "sys_finalize",
                ChatMessage.Role.USER,
                promptBuilder.toString(),
                null,
                System.currentTimeMillis()
        ));

        JsonObject body = new JsonObject();
        body.add("contents", buildContentsArray(augmented));
        JsonObject genConfig = new JsonObject();
        genConfig.addProperty("responseMimeType", "application/json");
        genConfig.addProperty("temperature", 0.3);
        body.add("generationConfig", genConfig);

        String rawText = executeGenerateContent(body, RequestKind.ITINERARY);
        return parseItineraryJson(rawText);
    }

    @NonNull
    public ReplanSuggestion replanRemainingStopsBlocking(
            double currentLat,
            double currentLng,
            @NonNull String nowTime,
            @NonNull List<ItineraryStop> remainingStops,
            @NonNull String city,
            @NonNull String transportMode
    ) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("Pengguna sedang dalam perjalanan di ").append(city)
                .append(" menggunakan mode ").append(transportMode).append(".\n")
                .append("Posisi GPS saat ini: ").append(currentLat).append(", ").append(currentLng)
                .append(". Jam saat ini: ").append(nowTime).append(".\n")
                .append("Sisa destinasi hari ini:\n")
                .append(gson.toJson(remainingStops)).append("\n\n")
                .append("Sesuaikan sisa jadwal agar realistis mulai dari jam saat ini (boleh memangkas durasi, menukar urutan, atau mengganti destinasi jika terlalu jauh).\n")
                .append("category wajib salah satu dari: ").append(PlaceCategory.promptList()).append(".\n")
                .append("Kembalikan JSON murni:\n")
                .append("{\"reasonSummary\":\"Ringkasan singkat penyesuaian untuk disetujui pengguna\"," +
                        "\"stops\":[{\"name\":\"...\",\"searchQuery\":\"...\",\"category\":\"...\"," +
                        "\"startTime\":\"HH:mm\",\"endTime\":\"HH:mm\",\"durationMinutes\":60,\"estimatedCost\":0,\"notes\":\"\"}]}");

        JsonObject body = new JsonObject();
        JsonArray contents = new JsonArray();
        JsonObject userTurn = new JsonObject();
        userTurn.addProperty("role", "user");
        JsonArray parts = new JsonArray();
        JsonObject part = new JsonObject();
        part.addProperty("text", sb.toString());
        parts.add(part);
        userTurn.add("parts", parts);
        contents.add(userTurn);
        body.add("contents", contents);

        JsonObject genConfig = new JsonObject();
        genConfig.addProperty("responseMimeType", "application/json");
        genConfig.addProperty("temperature", 0.4);
        body.add("generationConfig", genConfig);

        String rawText = executeGenerateContent(body, RequestKind.ITINERARY);
        return parseReplanSuggestionJson(rawText, remainingStops);
    }

    @NonNull
    private String executeGenerateContent(
            @NonNull JsonObject requestBody,
            @NonNull RequestKind kind
    ) throws IOException {
        String proxyBaseUrl = apiConfigManager.getProxyBaseUrl();
        if (proxyBaseUrl.isEmpty()) {
            apiConfigManager.ensureLoadedBlocking(5000L);
            proxyBaseUrl = apiConfigManager.getProxyBaseUrl();
        }
        if (proxyBaseUrl.isEmpty()) {
            throw new IOException("proxy_base_url belum dikonfigurasi di Firebase Remote Config.");
        }

        String token = authRepository.getIdTokenBlocking(false, 10L);
        if (token == null || token.trim().isEmpty()) {
            throw new IOException("Sesi login diperlukan untuk menghubungi Gemini AI.");
        }

        JsonObject envelope = new JsonObject();
        envelope.addProperty("model", apiConfigManager.getGeminiModel());
        JsonArray fallbackArr = new JsonArray();
        for (String m : apiConfigManager.getGeminiFallbackModels()) {
            fallbackArr.add(m);
        }
        envelope.add("fallbackModels", fallbackArr);
        envelope.add("payload", requestBody);
        envelope.addProperty("requestKind", kind.wireName);
        OkHttpClient httpClient = kind == RequestKind.CHAT ? client : longClient;

        String envelopeJson = gson.toJson(envelope);
        String url = proxyBaseUrl + "/gemini";

        for (int attempt = 0; attempt < 2; attempt++) {
            Request request = new Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer " + token)
                    .post(RequestBody.create(envelopeJson, JSON_MEDIA))
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                String respStr = response.body() != null ? response.body().string() : "";
                if (response.code() == 401 && attempt == 0) {
                    String refreshed = authRepository.getIdTokenBlocking(true, 10L);
                    if (refreshed != null && !refreshed.trim().isEmpty()) {
                        token = refreshed;
                        continue;
                    }
                }
                if (!response.isSuccessful()) {
                    throw new IOException("Gemini HTTP " + response.code() + ": " + extractApiError(respStr));
                }
                JsonObject root = JsonParser.parseString(respStr).getAsJsonObject();
                JsonArray candidates = root.getAsJsonArray("candidates");
                if (candidates == null || candidates.size() == 0) {
                    throw new IOException("Gemini tidak mengembalikan respons.");
                }
                JsonObject first = candidates.get(0).getAsJsonObject();
                JsonObject content = first.getAsJsonObject("content");
                JsonArray parts = content.getAsJsonArray("parts");
                if (parts == null || parts.size() == 0) {
                    throw new IOException("Respons Gemini kosong.");
                }
                return parts.get(0).getAsJsonObject().get("text").getAsString();
            }
        }
        throw new IOException("Gagal menghubungi Gemini AI.");
    }

    @NonNull
    public static AiChatResponse parseChatResponse(@NonNull String rawText) {
        String cleaned = stripMarkdownFences(rawText);
        try {
            JsonObject obj = extractJsonObject(cleaned);
            if (obj == null) {
                return recoverTruncatedChatResponse(cleaned);
            }
            String reply = normalizeModelText(getStringOrDefault(obj, "replyText", cleaned));
            String thinking = normalizeModelText(getStringOrDefault(obj, "thinking", ""));
            List<String> quickReplies = new ArrayList<>();
            if (obj.has("quickReplies") && obj.get("quickReplies").isJsonArray()) {
                for (JsonElement el : obj.getAsJsonArray("quickReplies")) {
                    if (el.isJsonPrimitive()) {
                        String val = el.getAsString().trim();
                        if (!val.isEmpty() && quickReplies.size() < 4) {
                            quickReplies.add(val);
                        }
                    }
                }
            }
            boolean suggestGps = obj.has("suggestGpsStartPoint") && obj.get("suggestGpsStartPoint").getAsBoolean();
            boolean ready = obj.has("readyToFinalize") && obj.get("readyToFinalize").getAsBoolean();
            List<AiQuestion> questions = parseQuestions(obj);
            // Kartu pertanyaan menggantikan tombol balasan cepat supaya tidak ada dua cara menjawab.
            if (!questions.isEmpty()) quickReplies.clear();
            return new AiChatResponse(reply, quickReplies, suggestGps, ready, questions, thinking);
        } catch (Exception ignored) {
            return recoverTruncatedChatResponse(cleaned);
        }
    }

    @Nullable
    private static JsonObject extractJsonObject(@NonNull String text) {
        int start = text.indexOf('{');
        if (start < 0) return null;
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (escaped) {
                escaped = false;
                continue;
            }
            if (c == '\\' && inString) {
                escaped = true;
                continue;
            }
            if (c == '"') {
                inString = !inString;
                continue;
            }
            if (!inString) {
                if (c == '{') depth++;
                else if (c == '}') {
                    depth--;
                    if (depth == 0) {
                        String slice = text.substring(start, i + 1);
                        JsonElement parsed = JsonParser.parseString(slice);
                        return parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
                    }
                }
            }
        }
        return null;
    }

    @NonNull
    private static AiChatResponse recoverTruncatedChatResponse(@NonNull String cleaned) {
        String recoveredReply = extractPartialJsonStringField(cleaned, "replyText");
        String recoveredThinking = extractPartialJsonStringField(cleaned, "thinking");
        if (!recoveredReply.isEmpty()) {
            return new AiChatResponse(
                    normalizeModelText(recoveredReply),
                    Collections.emptyList(),
                    false,
                    false,
                    Collections.emptyList(),
                    normalizeModelText(recoveredThinking)
            );
        }
        String trimmed = cleaned.trim();
        if (trimmed.startsWith("{")) {
            return new AiChatResponse(
                    "Maaf, respons AI terpotong. Coba kirim ulang atau lanjutkan dengan pesan singkat.",
                    Collections.emptyList(),
                    false,
                    false,
                    Collections.emptyList(),
                    normalizeModelText(recoveredThinking)
            );
        }
        return new AiChatResponse(normalizeModelText(cleaned), null, false, false);
    }

    @NonNull
    private static String extractPartialJsonStringField(@NonNull String json, @NonNull String fieldName) {
        String marker = "\"" + fieldName + "\"";
        int keyIdx = json.indexOf(marker);
        if (keyIdx < 0) return "";
        int colonIdx = json.indexOf(':', keyIdx + marker.length());
        if (colonIdx < 0) return "";
        int startQuote = -1;
        for (int i = colonIdx + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (!Character.isWhitespace(c)) {
                if (c == '"') {
                    startQuote = i + 1;
                }
                break;
            }
        }
        if (startQuote < 0) return "";
        StringBuilder sb = new StringBuilder();
        boolean escaped = false;
        for (int i = startQuote; i < json.length(); i++) {
            char c = json.charAt(i);
            if (escaped) {
                switch (c) {
                    case 'n': sb.append('\n'); break;
                    case 'r': break;
                    case 't': sb.append('\t'); break;
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    default: sb.append(c); break;
                }
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                break;
            } else {
                sb.append(c);
            }
        }
        return sb.toString().trim();
    }

    @NonNull
    private static String normalizeModelText(@NonNull String text) {
        return text.replace("\\r\\n", "\n")
                .replace("\r\n", "\n")
                .replace("\\n", "\n")
                .trim();
    }

    @NonNull
    private static List<AiQuestion> parseQuestions(@NonNull JsonObject obj) {
        List<AiQuestion> result = new ArrayList<>();
        if (!obj.has("questions") || !obj.get("questions").isJsonArray()) return result;
        for (JsonElement el : obj.getAsJsonArray("questions")) {
            if (!el.isJsonObject()) continue;
            JsonObject q = el.getAsJsonObject();
            List<String> options = new ArrayList<>();
            if (q.has("options") && q.get("options").isJsonArray()) {
                for (JsonElement o : q.getAsJsonArray("options")) {
                    if (o.isJsonPrimitive()) options.add(o.getAsString());
                }
            }
            boolean multi = q.has("multiSelect") && q.get("multiSelect").isJsonPrimitive()
                    && q.get("multiSelect").getAsBoolean();
            AiQuestion parsed = AiQuestion.sanitize(
                    getStringOrDefault(q, "header", ""),
                    getStringOrDefault(q, "question", ""),
                    options,
                    multi
            );
            if (parsed != null) result.add(parsed);
            if (result.size() == AiQuestion.MAX_QUESTIONS) break;
        }
        return result;
    }

    @NonNull
    public static Itinerary parseItineraryJson(@NonNull String rawText) throws IOException {
        String cleaned = stripMarkdownFences(rawText);
        try {
            JsonObject obj = JsonParser.parseString(cleaned).getAsJsonObject();
            Itinerary itinerary = new Itinerary();
            itinerary.setId("draft_" + System.currentTimeMillis());
            itinerary.setStatus(ItineraryStatus.SAVED);
            itinerary.setTitle(getStringOrDefault(obj, "title", "Rencana Perjalanan Cabs"));
            itinerary.setCity(getStringOrDefault(obj, "city", ""));
            itinerary.setStartDate(getStringOrDefault(obj, "startDate", ""));
            itinerary.setEndDate(getStringOrDefault(obj, "endDate", ""));
            itinerary.setTotalDays(obj.has("totalDays") ? Math.max(1, obj.get("totalDays").getAsInt()) : 1);
            itinerary.setTransportMode(normalizeTransportMode(getStringOrDefault(obj, "transportMode", "motorcycle")));
            itinerary.setTotalEstimatedBudget(obj.has("totalEstimatedBudget") ? obj.get("totalEstimatedBudget").getAsLong() : 0L);

            List<ItineraryStop> stops = new ArrayList<>();
            if (obj.has("stops") && obj.get("stops").isJsonArray()) {
                JsonArray arr = obj.getAsJsonArray("stops");
                int idx = 1;
                for (JsonElement el : arr) {
                    if (!el.isJsonObject()) continue;
                    JsonObject s = el.getAsJsonObject();
                    ItineraryStop stop = new ItineraryStop();
                    stop.setId("stop_" + idx);
                    stop.setDayNumber(s.has("dayNumber") ? Math.max(1, s.get("dayNumber").getAsInt()) : 1);
                    stop.setOrder(s.has("order") ? Math.max(1, s.get("order").getAsInt()) : idx);
                    stop.setName(getStringOrDefault(s, "name", "Destinasi " + idx));
                    String sq = getStringOrDefault(s, "searchQuery", "");
                    if (sq.isEmpty()) {
                        sq = stop.getName() + (itinerary.getCity().isEmpty() ? "" : ", " + itinerary.getCity());
                    }
                    stop.setSearchQuery(sq);
                    stop.setCategory(getStringOrDefault(s, "category", "Wisata"));
                    stop.setStartTime(getStringOrDefault(s, "startTime", "09:00"));
                    stop.setEndTime(getStringOrDefault(s, "endTime", "10:00"));
                    stop.setDurationMinutes(s.has("durationMinutes") ? Math.max(15, s.get("durationMinutes").getAsInt()) : 60);
                    stop.setEstimatedCost(s.has("estimatedCost") ? Math.max(0L, s.get("estimatedCost").getAsLong()) : 0L);
                    stop.setNotes(getStringOrDefault(s, "notes", ""));
                    stop.setStatus(StopStatus.UPCOMING);
                    stops.add(stop);
                    idx++;
                }
            }
            itinerary.setStops(stops);
            return itinerary;
        } catch (Exception e) {
            throw new IOException("Format JSON itinerary dari Gemini tidak valid.", e);
        }
    }

    @NonNull
    private static ReplanSuggestion parseReplanSuggestionJson(
            @NonNull String rawText,
            @NonNull List<ItineraryStop> fallbackTemplate
    ) throws IOException {
        String cleaned = stripMarkdownFences(rawText);
        try {
            JsonObject obj = JsonParser.parseString(cleaned).getAsJsonObject();
            String summary = getStringOrDefault(obj, "reasonSummary", "Jadwal disesuaikan dengan kondisi terkini.");
            List<ItineraryStop> adjusted = new ArrayList<>();
            int baseDay = fallbackTemplate.isEmpty() ? 1 : fallbackTemplate.get(0).getDayNumber();
            if (obj.has("stops") && obj.get("stops").isJsonArray()) {
                int idx = 1;
                for (JsonElement el : obj.getAsJsonArray("stops")) {
                    if (!el.isJsonObject()) continue;
                    JsonObject s = el.getAsJsonObject();
                    ItineraryStop stop = new ItineraryStop();
                    stop.setId("replan_stop_" + System.currentTimeMillis() + "_" + idx);
                    stop.setDayNumber(baseDay);
                    stop.setOrder(idx);
                    stop.setName(getStringOrDefault(s, "name", "Destinasi " + idx));
                    stop.setSearchQuery(getStringOrDefault(s, "searchQuery", stop.getName()));
                    stop.setCategory(getStringOrDefault(s, "category", "Wisata"));
                    stop.setStartTime(getStringOrDefault(s, "startTime", "09:00"));
                    stop.setEndTime(getStringOrDefault(s, "endTime", "10:00"));
                    stop.setDurationMinutes(s.has("durationMinutes") ? Math.max(15, s.get("durationMinutes").getAsInt()) : 60);
                    stop.setEstimatedCost(s.has("estimatedCost") ? Math.max(0L, s.get("estimatedCost").getAsLong()) : 0L);
                    stop.setNotes(getStringOrDefault(s, "notes", ""));
                    stop.setStatus(idx == 1 ? StopStatus.ACTIVE : StopStatus.UPCOMING);
                    adjusted.add(stop);
                    idx++;
                }
            }
            return new ReplanSuggestion(summary, adjusted);
        } catch (Exception e) {
            throw new IOException("Gagal membaca saran penyesuaian dari AI.", e);
        }
    }

    @NonNull
    private static String normalizeTransportMode(@NonNull String raw) {
        String lower = raw.trim().toLowerCase();
        switch (lower) {
            case "drive":
            case "car":
            case "mobil":
                return "drive";
            case "walk":
            case "walking":
            case "jalan kaki":
                return "walk";
            case "bicycle":
            case "bike":
            case "sepeda":
                return "bicycle";
            case "transit":
            case "public_transport":
                return "transit";
            case "motorcycle":
            case "motor":
            default:
                return "motorcycle";
        }
    }

    @NonNull
    private static JsonObject buildTextPartObject(@NonNull String text) {
        JsonObject obj = new JsonObject();
        JsonArray parts = new JsonArray();
        JsonObject part = new JsonObject();
        part.addProperty("text", text);
        parts.add(part);
        obj.add("parts", parts);
        return obj;
    }

    @NonNull
    private static JsonArray buildContentsArray(@NonNull List<ChatMessage> history) {
        JsonArray contents = new JsonArray();
        for (ChatMessage msg : history) {
            JsonObject turn = new JsonObject();
            turn.addProperty("role", msg.getRole() == ChatMessage.Role.USER ? "user" : "model");
            JsonArray parts = new JsonArray();
            JsonObject part = new JsonObject();
            String text = msg.getText();
            // Pertanyaan kartu tidak ada di replyText; sertakan supaya AI tahu apa yang sudah ditanyakan.
            if (!msg.getQuestions().isEmpty()) {
                StringBuilder sb = new StringBuilder(text).append("\n\n[Pertanyaan yang diajukan:");
                for (AiQuestion q : msg.getQuestions()) {
                    sb.append("\n- ").append(q.getHeader()).append(": ").append(q.getQuestion())
                            .append(" (").append(String.join(" / ", q.getOptions())).append(")");
                }
                text = sb.append("]").toString();
            }
            part.addProperty("text", text);
            parts.add(part);
            turn.add("parts", parts);
            contents.add(turn);
        }
        return contents;
    }

    @NonNull
    private static String stripMarkdownFences(@NonNull String raw) {
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline >= 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    @NonNull
    private static String getStringOrDefault(@NonNull JsonObject obj, @NonNull String key, @NonNull String def) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return def;
        }
        return obj.get(key).getAsString();
    }

    @NonNull
    private static String extractApiError(@NonNull String body) {
        try {
            JsonObject obj = JsonParser.parseString(body).getAsJsonObject();
            if (obj.has("error")) {
                return obj.getAsJsonObject("error").get("message").getAsString();
            }
        } catch (Exception ignored) {
        }
        return body.isEmpty() ? "Unknown error" : body;
    }
}
