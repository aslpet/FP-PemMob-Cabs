package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * Immutable UI state snapshot for ActiveTripScreen.
 */
public final class TripUiState {
    @Nullable
    private final Itinerary itinerary;
    @Nullable
    private final ItineraryStop activeStop;
    private final List<ItineraryStop> activeDayStops;
    @Nullable
    private final Double userLat;
    @Nullable
    private final Double userLng;
    private final float azimuthDeg;
    private final String activeRoutePolyline;
    private final String remainingDayRoutePolyline;
    private final double distanceToActiveMeters;
    private final int etaMinutes;
    private final int activeStopPhotoCount;
    private final boolean isRerouting;
    private final boolean isAiReplanning;
    private final boolean isLoading;
    @Nullable
    private final String errorMessage;
    /** Jarak yang benar-benar ditempuh (GPS) hari ini dan sepanjang perjalanan, dalam meter. */
    private final double traveledDayMeters;
    private final double traveledTotalMeters;

    public TripUiState(
            @Nullable Itinerary itinerary,
            @Nullable ItineraryStop activeStop,
            @NonNull List<ItineraryStop> activeDayStops,
            @Nullable Double userLat,
            @Nullable Double userLng,
            float azimuthDeg,
            @NonNull String activeRoutePolyline,
            @NonNull String remainingDayRoutePolyline,
            double distanceToActiveMeters,
            int etaMinutes,
            int activeStopPhotoCount,
            boolean isRerouting,
            boolean isAiReplanning,
            boolean isLoading,
            @Nullable String errorMessage
    ) {
        this(itinerary, activeStop, activeDayStops, userLat, userLng, azimuthDeg, activeRoutePolyline,
                remainingDayRoutePolyline, distanceToActiveMeters, etaMinutes, activeStopPhotoCount,
                isRerouting, isAiReplanning, isLoading, errorMessage, 0.0, 0.0);
    }

    public TripUiState(
            @Nullable Itinerary itinerary,
            @Nullable ItineraryStop activeStop,
            @NonNull List<ItineraryStop> activeDayStops,
            @Nullable Double userLat,
            @Nullable Double userLng,
            float azimuthDeg,
            @NonNull String activeRoutePolyline,
            @NonNull String remainingDayRoutePolyline,
            double distanceToActiveMeters,
            int etaMinutes,
            int activeStopPhotoCount,
            boolean isRerouting,
            boolean isAiReplanning,
            boolean isLoading,
            @Nullable String errorMessage,
            double traveledDayMeters,
            double traveledTotalMeters
    ) {
        this.traveledDayMeters = traveledDayMeters;
        this.traveledTotalMeters = traveledTotalMeters;
        this.itinerary = itinerary;
        this.activeStop = activeStop;
        this.activeDayStops = Collections.unmodifiableList(activeDayStops);
        this.userLat = userLat;
        this.userLng = userLng;
        this.azimuthDeg = azimuthDeg;
        this.activeRoutePolyline = activeRoutePolyline;
        this.remainingDayRoutePolyline = remainingDayRoutePolyline;
        this.distanceToActiveMeters = distanceToActiveMeters;
        this.etaMinutes = etaMinutes;
        this.activeStopPhotoCount = activeStopPhotoCount;
        this.isRerouting = isRerouting;
        this.isAiReplanning = isAiReplanning;
        this.isLoading = isLoading;
        this.errorMessage = errorMessage;
    }

    @Nullable
    public Itinerary getItinerary() {
        return itinerary;
    }

    @Nullable
    public ItineraryStop getActiveStop() {
        return activeStop;
    }

    @NonNull
    public List<ItineraryStop> getActiveDayStops() {
        return activeDayStops;
    }

    @Nullable
    public Double getUserLat() {
        return userLat;
    }

    @Nullable
    public Double getUserLng() {
        return userLng;
    }

    public float getAzimuthDeg() {
        return azimuthDeg;
    }

    @NonNull
    public String getActiveRoutePolyline() {
        return activeRoutePolyline;
    }

    @NonNull
    public String getRemainingDayRoutePolyline() {
        return remainingDayRoutePolyline;
    }

    public double getDistanceToActiveMeters() {
        return distanceToActiveMeters;
    }

    public int getEtaMinutes() {
        return etaMinutes;
    }

    public int getActiveStopPhotoCount() {
        return activeStopPhotoCount;
    }

    public boolean isRerouting() {
        return isRerouting;
    }

    public boolean isAiReplanning() {
        return isAiReplanning;
    }

    public boolean isLoading() {
        return isLoading;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }

    public double getTraveledDayMeters() {
        return traveledDayMeters;
    }

    public double getTraveledTotalMeters() {
        return traveledTotalMeters;
    }
}
