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
    private final Map<String, String> thumbnailPaths;
    private final boolean isLoading;
    @Nullable
    private final String errorMessage;

    // Recap state
    @Nullable
    private final Itinerary selectedRecapItinerary;
    private final List<TripPhotoEntity> recapPhotos;
    private final int selectedRecapDay; // 0 = All

    public AlbumUiState(
            @NonNull List<Itinerary> savedItineraries,
            @NonNull List<Itinerary> finishedItineraries,
            @NonNull Map<String, String> thumbnailPaths,
            boolean isLoading,
            @Nullable String errorMessage,
            @Nullable Itinerary selectedRecapItinerary,
            @NonNull List<TripPhotoEntity> recapPhotos,
            int selectedRecapDay
    ) {
        this.savedItineraries = Collections.unmodifiableList(savedItineraries);
        this.finishedItineraries = Collections.unmodifiableList(finishedItineraries);
        this.thumbnailPaths = Collections.unmodifiableMap(thumbnailPaths);
        this.isLoading = isLoading;
        this.errorMessage = errorMessage;
        this.selectedRecapItinerary = selectedRecapItinerary;
        this.recapPhotos = Collections.unmodifiableList(recapPhotos);
        this.selectedRecapDay = selectedRecapDay;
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
    public Map<String, String> getThumbnailPaths() {
        return thumbnailPaths;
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
