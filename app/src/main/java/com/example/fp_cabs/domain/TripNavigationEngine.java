package com.example.fp_cabs.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.fp_cabs.model.Itinerary;
import com.example.fp_cabs.model.ItineraryStatus;
import com.example.fp_cabs.model.ItineraryStop;
import com.example.fp_cabs.model.StopStatus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure Java navigation & edge-case evaluation engine for Active Trip mode.
 */
public final class TripNavigationEngine {
    public static final double ARRIVAL_RADIUS_METERS = 40.0;
    public static final double OFF_ROUTE_THRESHOLD_METERS = 80.0;
    public static final long OFF_ROUTE_SUSTAINED_MS = 10_000L;
    public static final long REROUTE_COOLDOWN_MS = 20_000L;
    public static final int LATE_THRESHOLD_MINUTES = 15;

    public enum AdvanceOutcome {
        NEXT_STOP,
        DAY_COMPLETED,
        TRIP_COMPLETED
    }

    public static final class LocationEvalResult {
        public final double distanceToTargetMeters;
        public final boolean arrivedTriggered;
        public final boolean offRouteTriggered;
        public final int lateMinutes;
        public final boolean runningLateTriggered;

        public LocationEvalResult(
                double distanceToTargetMeters,
                boolean arrivedTriggered,
                boolean offRouteTriggered,
                int lateMinutes,
                boolean runningLateTriggered
        ) {
            this.distanceToTargetMeters = distanceToTargetMeters;
            this.arrivedTriggered = arrivedTriggered;
            this.offRouteTriggered = offRouteTriggered;
            this.lateMinutes = lateMinutes;
            this.runningLateTriggered = runningLateTriggered;
        }
    }

    private final Set<String> arrivalPromptedStopIds = new HashSet<>();
    private final Set<String> latePromptedStopIds = new HashSet<>();
    private long offRouteStartTimeMs = -1L;
    private long lastRerouteTimestampMs = -1L;

    public void resetStopTrackers() {
        offRouteStartTimeMs = -1L;
    }

    @NonNull
    public LocationEvalResult evaluateLocation(
            double userLat,
            double userLng,
            @NonNull ItineraryStop targetStop,
            @NonNull List<double[]> activeRoutePolyline,
            int etaMinutes,
            int nowMinutesOfDay,
            long nowEpochMs
    ) {
        double distToTarget = GeoGeometryUtils.haversineDistanceMeters(
                userLat, userLng, targetStop.getLat(), targetStop.getLng()
        );

        boolean arrived = false;
        if (distToTarget <= ARRIVAL_RADIUS_METERS && !arrivalPromptedStopIds.contains(targetStop.getId())) {
            arrivalPromptedStopIds.add(targetStop.getId());
            arrived = true;
        }

        boolean offRoute = false;
        if (!arrived && !activeRoutePolyline.isEmpty()) {
            double distToLine = GeoGeometryUtils.minDistanceToPolylineMeters(userLat, userLng, activeRoutePolyline);
            if (distToLine > OFF_ROUTE_THRESHOLD_METERS) {
                if (offRouteStartTimeMs < 0L) {
                    offRouteStartTimeMs = nowEpochMs;
                } else if (nowEpochMs - offRouteStartTimeMs >= OFF_ROUTE_SUSTAINED_MS) {
                    if (lastRerouteTimestampMs < 0L || nowEpochMs - lastRerouteTimestampMs >= REROUTE_COOLDOWN_MS) {
                        offRoute = true;
                        lastRerouteTimestampMs = nowEpochMs;
                        offRouteStartTimeMs = -1L;
                    }
                }
            } else {
                offRouteStartTimeMs = -1L;
            }
        }

        int scheduledStartMin = GeoGeometryUtils.parseTimeToMinutes(targetStop.getStartTime());
        int projectedArrivalMin = nowMinutesOfDay + Math.max(0, etaMinutes);
        int lateBy = projectedArrivalMin - scheduledStartMin;
        boolean runningLate = false;
        if (lateBy > LATE_THRESHOLD_MINUTES && !latePromptedStopIds.contains(targetStop.getId())) {
            latePromptedStopIds.add(targetStop.getId());
            runningLate = true;
        }

        return new LocationEvalResult(distToTarget, arrived, offRoute, Math.max(0, lateBy), runningLate);
    }

    /**
     * Shifts the active stop and all remaining UPCOMING stops on the same day by delayMinutes.
     */
    public static void shiftRemainingStops(
            @NonNull List<ItineraryStop> allStops,
            int dayNumber,
            int delayMinutes
    ) {
        if (delayMinutes <= 0) return;
        for (ItineraryStop stop : allStops) {
            if (stop.getDayNumber() == dayNumber
                    && (StopStatus.ACTIVE.equals(stop.getStatus()) || StopStatus.UPCOMING.equals(stop.getStatus()))) {
                int newStart = GeoGeometryUtils.parseTimeToMinutes(stop.getStartTime()) + delayMinutes;
                int newEnd = GeoGeometryUtils.parseTimeToMinutes(stop.getEndTime()) + delayMinutes;
                stop.setStartTime(GeoGeometryUtils.formatMinutesToTime(newStart));
                stop.setEndTime(GeoGeometryUtils.formatMinutesToTime(newEnd));
            }
        }
    }

    /**
     * Marks current active stop as DONE or SKIPPED and advances to the next stop, day, or trip completion.
     */
    @NonNull
    public AdvanceOutcome resolveActiveStopAndAdvance(
            @NonNull Itinerary itinerary,
            @NonNull String resolvedStatus,
            long resolvedTimestampMs
    ) {
        resetStopTrackers();
        int currentDay = itinerary.getCurrentDayNumber();
        List<ItineraryStop> dayStops = getOrderedDayStops(itinerary, currentDay);

        int resolvedIdx = -1;
        for (int i = 0; i < dayStops.size(); i++) {
            if (StopStatus.ACTIVE.equals(dayStops.get(i).getStatus())) {
                resolvedIdx = i;
                break;
            }
        }
        if (resolvedIdx < 0 && !dayStops.isEmpty()) {
            resolvedIdx = Math.min(itinerary.getCurrentStopIndex(), dayStops.size() - 1);
        }

        if (resolvedIdx >= 0) {
            ItineraryStop target = dayStops.get(resolvedIdx);
            target.setStatus(resolvedStatus);
            if (StopStatus.DONE.equals(resolvedStatus)) {
                target.setActualArrivedAt(resolvedTimestampMs);
            }
        }

        // Find next UPCOMING stop in current day
        for (int i = 0; i < dayStops.size(); i++) {
            ItineraryStop candidate = dayStops.get(i);
            if (StopStatus.UPCOMING.equals(candidate.getStatus())) {
                candidate.setStatus(StopStatus.ACTIVE);
                itinerary.setCurrentStopIndex(i);
                return AdvanceOutcome.NEXT_STOP;
            }
        }

        // All stops on currentDay are resolved
        if (currentDay < itinerary.getTotalDays()) {
            return AdvanceOutcome.DAY_COMPLETED;
        }

        itinerary.setStatus(ItineraryStatus.FINISHED);
        itinerary.setFinishedAt(resolvedTimestampMs);
        return AdvanceOutcome.TRIP_COMPLETED;
    }

    public void moveToNextDay(@NonNull Itinerary itinerary) {
        int nextDay = Math.min(itinerary.getTotalDays(), itinerary.getCurrentDayNumber() + 1);
        itinerary.setCurrentDayNumber(nextDay);
        itinerary.setCurrentStopIndex(0);
        List<ItineraryStop> nextDayStops = getOrderedDayStops(itinerary, nextDay);
        if (!nextDayStops.isEmpty()) {
            nextDayStops.get(0).setStatus(StopStatus.ACTIVE);
        }
        resetStopTrackers();
    }

    public void finishTripEarly(@NonNull Itinerary itinerary, long nowMs) {
        for (ItineraryStop stop : itinerary.getStops()) {
            if (StopStatus.ACTIVE.equals(stop.getStatus()) || StopStatus.UPCOMING.equals(stop.getStatus())) {
                stop.setStatus(StopStatus.SKIPPED);
            }
        }
        itinerary.setStatus(ItineraryStatus.FINISHED);
        itinerary.setFinishedAt(nowMs);
        resetStopTrackers();
    }

    @Nullable
    public static ItineraryStop findActiveStop(@NonNull Itinerary itinerary) {
        List<ItineraryStop> dayStops = getOrderedDayStops(itinerary, itinerary.getCurrentDayNumber());
        for (ItineraryStop s : dayStops) {
            if (StopStatus.ACTIVE.equals(s.getStatus())) {
                return s;
            }
        }
        for (ItineraryStop s : dayStops) {
            if (StopStatus.UPCOMING.equals(s.getStatus())) {
                return s;
            }
        }
        return null;
    }

    @NonNull
    public static List<ItineraryStop> getOrderedDayStops(@NonNull Itinerary itinerary, int dayNumber) {
        List<ItineraryStop> list = new ArrayList<>();
        for (ItineraryStop s : itinerary.getStops()) {
            if (s.getDayNumber() == dayNumber) {
                list.add(s);
            }
        }
        list.sort(Comparator.comparingInt(ItineraryStop::getOrder));
        return list;
    }
}
