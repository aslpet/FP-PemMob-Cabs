package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * POJO representing the Geoapify route summary and polyline for a single itinerary day.
 */
public class DayRoute {
    private int dayNumber = 1;
    private String date = "";
    private int distanceMeters = 0;
    private int durationSeconds = 0;
    private String encodedPolyline = "[]";

    public DayRoute() {
    }

    @NonNull
    public DayRoute copy() {
        DayRoute clone = new DayRoute();
        clone.dayNumber = this.dayNumber;
        clone.date = this.date;
        clone.distanceMeters = this.distanceMeters;
        clone.durationSeconds = this.durationSeconds;
        clone.encodedPolyline = this.encodedPolyline;
        return clone;
    }

    public int getDayNumber() {
        return dayNumber;
    }

    public void setDayNumber(int dayNumber) {
        this.dayNumber = dayNumber;
    }

    @NonNull
    public String getDate() {
        return date != null ? date : "";
    }

    public void setDate(@Nullable String date) {
        this.date = date != null ? date : "";
    }

    public int getDistanceMeters() {
        return distanceMeters;
    }

    public void setDistanceMeters(int distanceMeters) {
        this.distanceMeters = distanceMeters;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(int durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    @NonNull
    public String getEncodedPolyline() {
        return encodedPolyline != null ? encodedPolyline : "[]";
    }

    public void setEncodedPolyline(@Nullable String encodedPolyline) {
        this.encodedPolyline = encodedPolyline != null ? encodedPolyline : "[]";
    }
}
