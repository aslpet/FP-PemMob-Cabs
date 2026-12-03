package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * Immutable UI state snapshot for PreviewItineraryScreen.
 */
public final class PreviewUiState {
    @Nullable
    private final Itinerary itinerary;
    private final boolean isLoading;
    private final boolean isSaving;
    private final boolean isRecalculatingRoute;
    private final boolean isEditable;
    private final int selectedTimelineDay; // 0 = All
    private final int selectedMapDay;      // 1..totalDays, or 0 = All
    private final List<GeocodedPlace> autocompleteResults;
    private final boolean isSearchingPlaces;
    @Nullable
    private final String errorMessage;

    public PreviewUiState(
            @Nullable Itinerary itinerary,
            boolean isLoading,
            boolean isSaving,
            boolean isRecalculatingRoute,
            boolean isEditable,
            int selectedTimelineDay,
            int selectedMapDay,
            @Nullable List<GeocodedPlace> autocompleteResults,
            boolean isSearchingPlaces,
            @Nullable String errorMessage
    ) {
        this.itinerary = itinerary;
        this.isLoading = isLoading;
        this.isSaving = isSaving;
        this.isRecalculatingRoute = isRecalculatingRoute;
        this.isEditable = isEditable;
        this.selectedTimelineDay = selectedTimelineDay;
        this.selectedMapDay = selectedMapDay;
        this.autocompleteResults = autocompleteResults != null
                ? Collections.unmodifiableList(autocompleteResults)
                : Collections.emptyList();
        this.isSearchingPlaces = isSearchingPlaces;
        this.errorMessage = errorMessage;
    }

    @Nullable
    public Itinerary getItinerary() {
        return itinerary;
    }

    public boolean isLoading() {
        return isLoading;
    }

    public boolean isSaving() {
        return isSaving;
    }

    public boolean isRecalculatingRoute() {
        return isRecalculatingRoute;
    }

    public boolean isEditable() {
        return isEditable;
    }

    public int getSelectedTimelineDay() {
        return selectedTimelineDay;
    }

    public int getSelectedMapDay() {
        return selectedMapDay;
    }

    @NonNull
    public List<GeocodedPlace> getAutocompleteResults() {
        return autocompleteResults;
    }

    public boolean isSearchingPlaces() {
        return isSearchingPlaces;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }
}
