package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * One-shot event emitted by ActiveTripViewModel for dialogs and navigation.
 */
public final class TripEvent {
    public enum Type {
        SHOW_ARRIVAL_DIALOG,
        SHOW_DELAY_DIALOG,
        SHOW_AI_REPLAN_PREVIEW,
        SHOW_DAY_COMPLETED_DIALOG,
        SHOW_TRIP_COMPLETED_DIALOG,
        NAVIGATE_TO_ALBUM_SAVED,
        NAVIGATE_TO_RECAP
    }

    private final Type type;
    @Nullable
    private final ItineraryStop stop;
    private final int delayMinutes;
    private final int completedDayNumber;
    @Nullable
    private final ReplanSuggestion replanSuggestion;
    @Nullable
    private final String itineraryId;

    private TripEvent(
            @NonNull Type type,
            @Nullable ItineraryStop stop,
            int delayMinutes,
            int completedDayNumber,
            @Nullable ReplanSuggestion replanSuggestion,
            @Nullable String itineraryId
    ) {
        this.type = type;
        this.stop = stop;
        this.delayMinutes = delayMinutes;
        this.completedDayNumber = completedDayNumber;
        this.replanSuggestion = replanSuggestion;
        this.itineraryId = itineraryId;
    }

    @NonNull
    public static TripEvent arrival(@NonNull ItineraryStop stop) {
        return new TripEvent(Type.SHOW_ARRIVAL_DIALOG, stop, 0, 0, null, null);
    }

    @NonNull
    public static TripEvent delay(int delayMinutes) {
        return new TripEvent(Type.SHOW_DELAY_DIALOG, null, delayMinutes, 0, null, null);
    }

    @NonNull
    public static TripEvent aiReplanPreview(@NonNull ReplanSuggestion suggestion) {
        return new TripEvent(Type.SHOW_AI_REPLAN_PREVIEW, null, 0, 0, suggestion, null);
    }

    @NonNull
    public static TripEvent dayCompleted(int dayNumber) {
        return new TripEvent(Type.SHOW_DAY_COMPLETED_DIALOG, null, 0, dayNumber, null, null);
    }

    @NonNull
    public static TripEvent tripCompleted(@NonNull String itineraryId) {
        return new TripEvent(Type.SHOW_TRIP_COMPLETED_DIALOG, null, 0, 0, null, itineraryId);
    }

    @NonNull
    public static TripEvent navigateAlbumSaved() {
        return new TripEvent(Type.NAVIGATE_TO_ALBUM_SAVED, null, 0, 0, null, null);
    }

    @NonNull
    public static TripEvent navigateRecap(@NonNull String itineraryId) {
        return new TripEvent(Type.NAVIGATE_TO_RECAP, null, 0, 0, null, itineraryId);
    }

    @NonNull
    public Type getType() {
        return type;
    }

    @Nullable
    public ItineraryStop getStop() {
        return stop;
    }

    public int getDelayMinutes() {
        return delayMinutes;
    }

    public int getCompletedDayNumber() {
        return completedDayNumber;
    }

    @Nullable
    public ReplanSuggestion getReplanSuggestion() {
        return replanSuggestion;
    }

    @Nullable
    public String getItineraryId() {
        return itineraryId;
    }
}
