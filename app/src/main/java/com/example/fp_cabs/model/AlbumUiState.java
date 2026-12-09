package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.fp_cabs.data.local.TripPhotoEntity;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Immutable UI state snapshot for AlbumScreen and TripRecapScreen.
 */
public final class AlbumUiState {
    private final List<Itinerary> savedItineraries;
    private final List<Itinerary> finishedItineraries;
    /** Foto pratinjau per itinerary selesai (id → beberapa foto pertama), untuk carousel Album. */
    private final Map<String, List<TripPhotoEntity>> previewPhotos;
    private final boolean isLoading;
    @Nullable
    private final String errorMessage;

    // Recap state
    @Nullable
    private final Itinerary selectedRecapItinerary;
    private final List<TripPhotoEntity> recapPhotos;
    private final int selectedRecapDay; // 0 = All
    /** Jarak yang benar-benar ditempuh (GPS) untuk recap yang dibuka; 0 = tidak tercatat. */
    private final double recapTraveledMeters;

    public AlbumUiState(
            @NonNull List<Itinerary> savedItineraries,
            @NonNull List<Itinerary> finishedItineraries,
            @NonNull Map<String, List<TripPhotoEntity>> previewPhotos,
            boolean isLoading,
            @Nullable String errorMessage,
            @Nullable Itinerary selectedRecapItinerary,
            @NonNull List<TripPhotoEntity> recapPhotos,
            int selectedRecapDay
    ) {
        this(savedItineraries, finishedItineraries, previewPhotos, isLoading, errorMessage,
                selectedRecapItinerary, recapPhotos, selectedRecapDay, 0);
    }

    public AlbumUiState(
            @NonNull List<Itinerary> savedItineraries,
            @NonNull List<Itinerary> finishedItineraries,
            @NonNull Map<String, List<TripPhotoEntity>> previewPhotos,
            boolean isLoading,
            @Nullable String errorMessage,
            @Nullable Itinerary selectedRecapItinerary,
            @NonNull List<TripPhotoEntity> recapPhotos,
            int selectedRecapDay,
            double recapTraveledMeters
    ) {
        this.savedItineraries = Collections.unmodifiableList(savedItineraries);
        this.finishedItineraries = Collections.unmodifiableList(finishedItineraries);
        this.previewPhotos = Collections.unmodifiableMap(previewPhotos);
        this.isLoading = isLoading;
        this.errorMessage = errorMessage;
        this.selectedRecapItinerary = selectedRecapItinerary;
        this.recapPhotos = Collections.unmodifiableList(recapPhotos);
        this.selectedRecapDay = selectedRecapDay;
        this.recapTraveledMeters = recapTraveledMeters;
    }

    public double getRecapTraveledMeters() {
        return recapTraveledMeters;
    }

    @NonNull
    public List<Itinerary> getSavedItineraries() {
        return savedItineraries;
    }

    @NonNull
    public List<Itinerary> getFinishedItineraries() {
        return finishedItineraries;
    }

    @NonNull
    public Map<String, List<TripPhotoEntity>> getPreviewPhotos() {
        return previewPhotos;
    }

    public boolean isLoading() {
        return isLoading;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }

    @Nullable
    public Itinerary getSelectedRecapItinerary() {
        return selectedRecapItinerary;
    }

    @NonNull
    public List<TripPhotoEntity> getRecapPhotos() {
        return recapPhotos;
    }

    public int getSelectedRecapDay() {
        return selectedRecapDay;
    }
}
