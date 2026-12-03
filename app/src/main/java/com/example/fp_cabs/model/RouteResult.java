package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * Result of a Geoapify Routing API call.
 */
public final class RouteResult {
    public static final class LegInfo {
        private final int distanceMeters;
        private final int durationSeconds;

        public LegInfo(int distanceMeters, int durationSeconds) {
            this.distanceMeters = distanceMeters;
            this.durationSeconds = durationSeconds;
        }

        public int getDistanceMeters() {
            return distanceMeters;
        }

        public int getDurationSeconds() {
            return durationSeconds;
        }
    }

    private final int totalDistanceMeters;
    private final int totalDurationSeconds;
    private final String encodedPolyline;
    private final List<double[]> coordinates; // each item: [lat, lng]
    private final List<LegInfo> legs;

    public RouteResult(
            int totalDistanceMeters,
            int totalDurationSeconds,
            @NonNull String encodedPolyline,
            @Nullable List<double[]> coordinates,
            @Nullable List<LegInfo> legs
    ) {
        this.totalDistanceMeters = totalDistanceMeters;
        this.totalDurationSeconds = totalDurationSeconds;
        this.encodedPolyline = encodedPolyline;
        this.coordinates = coordinates != null
                ? Collections.unmodifiableList(coordinates)
                : Collections.emptyList();
        this.legs = legs != null
                ? Collections.unmodifiableList(legs)
                : Collections.emptyList();
    }

    public int getTotalDistanceMeters() {
        return totalDistanceMeters;
    }

    public int getTotalDurationSeconds() {
        return totalDurationSeconds;
    }

    @NonNull
    public String getEncodedPolyline() {
        return encodedPolyline;
    }

    @NonNull
    public List<double[]> getCoordinates() {
        return coordinates;
    }

    @NonNull
    public List<LegInfo> getLegs() {
        return legs;
    }
}
