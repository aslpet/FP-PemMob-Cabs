package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * POJO representing a complete single-day or multi-day itinerary stored in Cloud Firestore.
 */
public class Itinerary {
    private String id = "";
    private String userId = "";
    private String title = "";
    private String city = "";
    private String startDate = "";
    private String endDate = "";
    private int totalDays = 1;
    private String transportMode = "motorcycle";
    private long totalEstimatedBudget = 0L;
    private String status = ItineraryStatus.SAVED;
    private int currentDayNumber = 1;
    private int currentStopIndex = 0;
    private int totalDistanceMeters = 0;
    private int totalDurationSeconds = 0;
    private int photoCount = 0;
    private long createdAt = 0L;
    private long updatedAt = 0L;
    private Long finishedAt = null;
    private Map<String, DayRoute> dayRoutes = new HashMap<>();
    private List<ItineraryStop> stops = new ArrayList<>();

    public Itinerary() {
    }

    @NonNull
    public Itinerary copy() {
        Itinerary clone = new Itinerary();
        clone.id = this.id;
        clone.userId = this.userId;
        clone.title = this.title;
        clone.city = this.city;
        clone.startDate = this.startDate;
        clone.endDate = this.endDate;
        clone.totalDays = this.totalDays;
        clone.transportMode = this.transportMode;
        clone.totalEstimatedBudget = this.totalEstimatedBudget;
        clone.status = this.status;
        clone.currentDayNumber = this.currentDayNumber;
        clone.currentStopIndex = this.currentStopIndex;
        clone.totalDistanceMeters = this.totalDistanceMeters;
        clone.totalDurationSeconds = this.totalDurationSeconds;
        clone.photoCount = this.photoCount;
        clone.createdAt = this.createdAt;
        clone.updatedAt = this.updatedAt;
        clone.finishedAt = this.finishedAt;

        Map<String, DayRoute> routesCopy = new HashMap<>();
        if (this.dayRoutes != null) {
            for (Map.Entry<String, DayRoute> entry : this.dayRoutes.entrySet()) {
                if (entry.getValue() != null) {
                    routesCopy.put(entry.getKey(), entry.getValue().copy());
                }
            }
        }
        clone.dayRoutes = routesCopy;

        List<ItineraryStop> stopsCopy = new ArrayList<>();
        if (this.stops != null) {
            for (ItineraryStop stop : this.stops) {
                if (stop != null) {
                    stopsCopy.add(stop.copy());
                }
            }
        }
        clone.stops = stopsCopy;
        return clone;
    }

    @NonNull
    public String getId() {
        return id != null ? id : "";
    }

    public void setId(@Nullable String id) {
        this.id = id != null ? id : "";
    }

    @NonNull
    public String getUserId() {
        return userId != null ? userId : "";
    }

    public void setUserId(@Nullable String userId) {
        this.userId = userId != null ? userId : "";
    }

    @NonNull
    public String getTitle() {
        return title != null ? title : "";
    }

    public void setTitle(@Nullable String title) {
        this.title = title != null ? title : "";
    }

    @NonNull
    public String getCity() {
        return city != null ? city : "";
    }

    public void setCity(@Nullable String city) {
        this.city = city != null ? city : "";
    }

    @NonNull
    public String getStartDate() {
        return startDate != null ? startDate : "";
    }

    public void setStartDate(@Nullable String startDate) {
        this.startDate = startDate != null ? startDate : "";
    }

    @NonNull
    public String getEndDate() {
        return endDate != null ? endDate : "";
    }

    public void setEndDate(@Nullable String endDate) {
        this.endDate = endDate != null ? endDate : "";
    }

    public int getTotalDays() {
        return Math.max(1, totalDays);
    }

    public void setTotalDays(int totalDays) {
        this.totalDays = Math.max(1, totalDays);
    }

    @NonNull
    public String getTransportMode() {
        return transportMode != null ? transportMode : "motorcycle";
    }

    public void setTransportMode(@Nullable String transportMode) {
        this.transportMode = transportMode != null ? transportMode : "motorcycle";
    }

    public long getTotalEstimatedBudget() {
        return totalEstimatedBudget;
    }

    public void setTotalEstimatedBudget(long totalEstimatedBudget) {
        this.totalEstimatedBudget = totalEstimatedBudget;
    }

    @NonNull
    public String getStatus() {
        return status != null ? status : ItineraryStatus.SAVED;
    }

    public void setStatus(@Nullable String status) {
        this.status = status != null ? status : ItineraryStatus.SAVED;
    }

    public int getCurrentDayNumber() {
        return Math.max(1, currentDayNumber);
    }

    public void setCurrentDayNumber(int currentDayNumber) {
        this.currentDayNumber = Math.max(1, currentDayNumber);
    }

    public int getCurrentStopIndex() {
        return Math.max(0, currentStopIndex);
    }

    public void setCurrentStopIndex(int currentStopIndex) {
        this.currentStopIndex = Math.max(0, currentStopIndex);
    }

    public int getTotalDistanceMeters() {
        return totalDistanceMeters;
    }

    public void setTotalDistanceMeters(int totalDistanceMeters) {
        this.totalDistanceMeters = totalDistanceMeters;
    }

    public int getTotalDurationSeconds() {
        return totalDurationSeconds;
    }

    public void setTotalDurationSeconds(int totalDurationSeconds) {
        this.totalDurationSeconds = totalDurationSeconds;
    }

    public int getPhotoCount() {
        return photoCount;
    }

    public void setPhotoCount(int photoCount) {
        this.photoCount = photoCount;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Nullable
    public Long getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(@Nullable Long finishedAt) {
        this.finishedAt = finishedAt;
    }

    @NonNull
    public Map<String, DayRoute> getDayRoutes() {
        if (dayRoutes == null) {
            dayRoutes = new HashMap<>();
        }
        return dayRoutes;
    }

    public void setDayRoutes(@Nullable Map<String, DayRoute> dayRoutes) {
        this.dayRoutes = dayRoutes != null ? dayRoutes : new HashMap<>();
    }

    @NonNull
    public List<ItineraryStop> getStops() {
        if (stops == null) {
            stops = new ArrayList<>();
        }
        return stops;
    }

    public void setStops(@Nullable List<ItineraryStop> stops) {
        this.stops = stops != null ? stops : new ArrayList<>();
    }
}
