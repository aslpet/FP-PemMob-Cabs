package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * POJO representing a single stop inside an itinerary. Compatible with Firestore toObject().
 */
public class ItineraryStop {
    private String id = "";
    private int dayNumber = 1;
    private int order = 1;
    private String name = "";
    private String searchQuery = "";
    private String address = "";
    private String category = "";
    private double lat = 0.0;
    private double lng = 0.0;
    private boolean geocodeVerified = true;
    private String startTime = "09:00";
    private String endTime = "10:00";
    private int durationMinutes = 60;
    private int travelDistanceFromPrevM = 0;
    private int travelDurationFromPrevMin = 0;
    private long estimatedCost = 0L;
    private String notes = "";
    private String status = StopStatus.UPCOMING;
    private Long actualArrivedAt = null;

    public ItineraryStop() {
    }

    @NonNull
    public ItineraryStop copy() {
        ItineraryStop clone = new ItineraryStop();
        clone.id = this.id;
        clone.dayNumber = this.dayNumber;
        clone.order = this.order;
        clone.name = this.name;
        clone.searchQuery = this.searchQuery;
        clone.address = this.address;
        clone.category = this.category;
        clone.lat = this.lat;
        clone.lng = this.lng;
        clone.geocodeVerified = this.geocodeVerified;
        clone.startTime = this.startTime;
        clone.endTime = this.endTime;
        clone.durationMinutes = this.durationMinutes;
        clone.travelDistanceFromPrevM = this.travelDistanceFromPrevM;
        clone.travelDurationFromPrevMin = this.travelDurationFromPrevMin;
        clone.estimatedCost = this.estimatedCost;
        clone.notes = this.notes;
        clone.status = this.status;
        clone.actualArrivedAt = this.actualArrivedAt;
        return clone;
    }

    @NonNull
    public String getId() {
        return id != null ? id : "";
    }

    public void setId(@Nullable String id) {
        this.id = id != null ? id : "";
    }

    public int getDayNumber() {
        return dayNumber;
    }

    public void setDayNumber(int dayNumber) {
        this.dayNumber = dayNumber;
    }

    public int getOrder() {
        return order;
    }

    public void setOrder(int order) {
        this.order = order;
    }

    @NonNull
    public String getName() {
        return name != null ? name : "";
    }

    public void setName(@Nullable String name) {
        this.name = name != null ? name : "";
    }

    @NonNull
    public String getSearchQuery() {
        return searchQuery != null ? searchQuery : "";
    }

    public void setSearchQuery(@Nullable String searchQuery) {
        this.searchQuery = searchQuery != null ? searchQuery : "";
    }

    @NonNull
    public String getAddress() {
        return address != null ? address : "";
    }

    public void setAddress(@Nullable String address) {
        this.address = address != null ? address : "";
    }

    @NonNull
    public String getCategory() {
        return category != null ? category : "";
    }

    public void setCategory(@Nullable String category) {
        this.category = category != null ? category : "";
    }

    public double getLat() {
        return lat;
    }

    public void setLat(double lat) {
        this.lat = lat;
    }

    public double getLng() {
        return lng;
    }

    public void setLng(double lng) {
        this.lng = lng;
    }

    public boolean isGeocodeVerified() {
        return geocodeVerified;
    }

    public void setGeocodeVerified(boolean geocodeVerified) {
        this.geocodeVerified = geocodeVerified;
    }

    @NonNull
    public String getStartTime() {
        return startTime != null ? startTime : "09:00";
    }

    public void setStartTime(@Nullable String startTime) {
        this.startTime = startTime != null ? startTime : "09:00";
    }

    @NonNull
    public String getEndTime() {
        return endTime != null ? endTime : "10:00";
    }

    public void setEndTime(@Nullable String endTime) {
        this.endTime = endTime != null ? endTime : "10:00";
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(int durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public int getTravelDistanceFromPrevM() {
        return travelDistanceFromPrevM;
    }

    public void setTravelDistanceFromPrevM(int travelDistanceFromPrevM) {
        this.travelDistanceFromPrevM = travelDistanceFromPrevM;
    }

    public int getTravelDurationFromPrevMin() {
        return travelDurationFromPrevMin;
    }

    public void setTravelDurationFromPrevMin(int travelDurationFromPrevMin) {
        this.travelDurationFromPrevMin = travelDurationFromPrevMin;
    }

    public long getEstimatedCost() {
        return estimatedCost;
    }

    public void setEstimatedCost(long estimatedCost) {
        this.estimatedCost = estimatedCost;
    }

    @NonNull
    public String getNotes() {
        return notes != null ? notes : "";
    }

    public void setNotes(@Nullable String notes) {
        this.notes = notes != null ? notes : "";
    }

    @NonNull
    public String getStatus() {
        return status != null ? status : StopStatus.UPCOMING;
    }

    public void setStatus(@Nullable String status) {
        this.status = status != null ? status : StopStatus.UPCOMING;
    }

    @Nullable
    public Long getActualArrivedAt() {
        return actualArrivedAt;
    }

    public void setActualArrivedAt(@Nullable Long actualArrivedAt) {
        this.actualArrivedAt = actualArrivedAt;
    }
}
