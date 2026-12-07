package com.example.fp_cabs.viewmodel;

import android.location.Location;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.fp_cabs.data.remote.GeminiApiClient;
import com.example.fp_cabs.data.repository.ItineraryRepository;
import com.example.fp_cabs.domain.ItineraryScheduler;
import com.example.fp_cabs.model.AiChatResponse;
import com.example.fp_cabs.model.ChatMessage;
import com.example.fp_cabs.model.ChatUiState;
import com.example.fp_cabs.model.Itinerary;
import com.example.fp_cabs.sensor.LocationTracker;
import com.example.fp_cabs.util.OneTimeEvent;
import com.example.fp_cabs.util.ResultCallback;
import com.example.fp_cabs.util.UserFacingErrors;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Java ViewModel driving the 3-stage adaptive AI Chat Planner and Hybrid Scheduler finalization.
 */
public final class ChatPlannerViewModel extends ViewModel {
    private static final String TAG = "ChatPlannerViewModel";

    /** Aksi terakhir yang gagal, untuk tombol "Coba lagi". */
    private enum FailedAction {
        NONE,
        SEND,
        FINALIZE,
        GPS
    }

    private final GeminiApiClient geminiClient;
    private final ItineraryScheduler scheduler;
    private final ItineraryRepository itineraryRepository;
    private final LocationTracker locationTracker;

    private final MutableLiveData<ChatUiState> uiState = new MutableLiveData<>();
    private final MutableLiveData<OneTimeEvent<String>> navigateToPreviewEvent = new MutableLiveData<>();

    private final List<ChatMessage> conversation = new ArrayList<>();
    private List<String> currentQuickReplies = Collections.emptyList();
    private boolean suggestGps = false;
    private boolean readyToFinalize = false;
    private FailedAction failedAction = FailedAction.NONE;
    @Nullable
    private String startPointLabel;
    @Nullable
    private Double startLat;
    @Nullable
    private Double startLng;

    public ChatPlannerViewModel(
            @NonNull GeminiApiClient geminiClient,
            @NonNull ItineraryScheduler scheduler,
            @NonNull ItineraryRepository itineraryRepository,
            @NonNull LocationTracker locationTracker
    ) {
        this.geminiClient = geminiClient;
        this.scheduler = scheduler;
        this.itineraryRepository = itineraryRepository;
        this.locationTracker = locationTracker;
        resetChat();
    }

    @NonNull
    public LiveData<ChatUiState> getUiState() {
        return uiState;
    }

    @NonNull
    public LiveData<OneTimeEvent<String>> getNavigateToPreviewEvent() {
        return navigateToPreviewEvent;
    }

    public void resetChat() {
        failedAction = FailedAction.NONE;
        conversation.clear();
        startPointLabel = null;
        startLat = null;
        startLng = null;
        readyToFinalize = false;
        suggestGps = true;
        currentQuickReplies = Arrays.asList(
                "Besok seharian di Surabaya, kulineran",
                "Akhir pekan 2 hari di Malang",
                "Sore ini jalan santai di Jakarta"
        );
        conversation.add(new ChatMessage(
                "msg_welcome",
                ChatMessage.Role.MODEL,
                "Halo! Aku Cabs AI Planner. Mau jalan-jalan ke mana?\n\nCeritakan 3 hal utama dulu ya:\n1. Kapan (tanggal/jam/berapa hari)\n2. Di mana (kota atau kawasan)\n3. Ngapain (kuliner, wisata, atau aktivitas impian)",
                currentQuickReplies,
                System.currentTimeMillis()
        ));
        publishState(false, false, null, null);
    }

    public void sendMessage(@NonNull String rawText) {
        String text = rawText.trim();
        if (text.isEmpty()) {
            return;
        }
        ChatUiState current = uiState.getValue();
        if (current != null && (current.isAiThinking() || current.isFinalizing())) {
            return;
        }

        conversation.add(new ChatMessage(
                "user_" + System.currentTimeMillis(),
                ChatMessage.Role.USER,
                text,
                null,
                System.currentTimeMillis()
        ));
        requestAiReply();
    }

    /**
     * Meminta balasan AI untuk percakapan saat ini. Dipakai oleh sendMessage dan retry,
     * sehingga "Coba lagi" tidak menambahkan pesan user yang sama dua kali.
     */
    private void requestAiReply() {
        failedAction = FailedAction.NONE;
        currentQuickReplies = Collections.emptyList();
        publishState(true, false, null, null);

        geminiClient.sendChatTurn(new ArrayList<>(conversation), new ResultCallback<>() {
            @Override
            public void onSuccess(@NonNull AiChatResponse response) {
                conversation.add(new ChatMessage(
                        "model_" + System.currentTimeMillis(),
                        ChatMessage.Role.MODEL,
                        response.getReplyText(),
                        response.getQuickReplies(),
                        System.currentTimeMillis()
                ));
                currentQuickReplies = response.getQuickReplies();
                suggestGps = response.isSuggestGpsStartPoint() || suggestGps;
                readyToFinalize = readyToFinalize || response.isReadyToFinalize();
                publishState(false, false, null, null);
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                Log.w(TAG, "Chat turn failed: " + errorMessage);
                failedAction = FailedAction.SEND;
                publishState(false, false, null,
                        UserFacingErrors.fromRaw(errorMessage, "AI gagal membalas. Coba lagi."));
            }
        });
    }

    public void attachCurrentGpsStartPoint() {
        failedAction = FailedAction.NONE;
        locationTracker.getCurrentLocationOnce(new ResultCallback<>() {
            @Override
            public void onSuccess(@NonNull Location location) {
                startLat = location.getLatitude();
                startLng = location.getLongitude();
                startPointLabel = String.format(Locale.US, "Lokasi GPS Saya (%.5f, %.5f)", startLat, startLng);
                sendMessage("Titik awal keberangkatanku dari " + startPointLabel);
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                // Pesan dari LocationTracker sudah berbahasa Indonesia, jadi tidak perlu dipetakan.
                failedAction = FailedAction.GPS;
                publishState(false, false, null, errorMessage);
            }
        });
    }

    public void finalizeItinerary() {
        if (!readyToFinalize) {
            return;
        }
        failedAction = FailedAction.NONE;
        publishState(false, true, ItineraryScheduler.Stage.AI_SCHEDULING.getLabel(), null);

        scheduler.buildFinalItinerary(
                new ArrayList<>(conversation),
                startPointLabel,
                startLat,
                startLng,
                stage -> publishState(false, true, stage.getLabel(), null),
                new ResultCallback<>() {
                    @Override
                    public void onSuccess(@NonNull Itinerary itinerary) {
                        itineraryRepository.setDraftItinerary(itinerary);
                        publishState(false, false, null, null);
                        navigateToPreviewEvent.setValue(new OneTimeEvent<>(itinerary.getId()));
                    }

                    @Override
                    public void onError(@NonNull String errorMessage) {
                        Log.w(TAG, "Finalize itinerary failed: " + errorMessage);
                        failedAction = FailedAction.FINALIZE;
                        publishState(false, false, null,
                                UserFacingErrors.fromRaw(errorMessage, "Gagal menyusun itinerary. Coba lagi."));
                    }
                }
        );
    }

    /** Mengulang aksi terakhir yang gagal (kirim chat, susun itinerary, atau ambil lokasi GPS). */
    public void retry() {
        ChatUiState current = uiState.getValue();
        if (current != null && (current.isAiThinking() || current.isFinalizing())) {
            return;
        }
        FailedAction action = failedAction;
        failedAction = FailedAction.NONE;
        switch (action) {
            case SEND:
                if (!conversation.isEmpty()
                        && conversation.get(conversation.size() - 1).getRole() == ChatMessage.Role.USER) {
                    requestAiReply();
                } else {
                    clearError();
                }
                break;
            case FINALIZE:
                finalizeItinerary();
                break;
            case GPS:
                attachCurrentGpsStartPoint();
                break;
            case NONE:
            default:
                clearError();
                break;
        }
    }

    public void clearError() {
        failedAction = FailedAction.NONE;
        ChatUiState current = uiState.getValue();
        if (current != null && current.getErrorMessage() != null) {
            publishState(current.isAiThinking(), current.isFinalizing(), current.getFinalizingStageLabel(), null);
        }
    }

    private void publishState(
            boolean thinking,
            boolean finalizing,
            @Nullable String finalizingLabel,
            @Nullable String error
    ) {
        uiState.setValue(new ChatUiState(
                new ArrayList<>(conversation),
                new ArrayList<>(currentQuickReplies),
                thinking,
                finalizing,
                finalizingLabel,
                suggestGps,
                readyToFinalize,
                startPointLabel,
                startLat,
                startLng,
                error,
                error != null && failedAction != FailedAction.NONE
        ));
    }
}
