package com.example.fp_cabs.model;

import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.List;

/**
 * Gemini Mode 3 response suggesting adjusted stops when running late.
 */
public final class ReplanSuggestion {
    private final String reasonSummary;
    private final List<ItineraryStop> adjustedStops;

    public ReplanSuggestion(
            @NonNull String reasonSummary,
            @NonNull List<ItineraryStop> adjustedStops
    ) {
        this.reasonSummary = reasonSummary;
        this.adjustedStops = Collections.unmodifiableList(adjustedStops);
    }

    @NonNull
    public String getReasonSummary() {
        return reasonSummary;
    }

    @NonNull
    public List<ItineraryStop> getAdjustedStops() {
        return adjustedStops;
    }
}
