package com.example.fp_cabs.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.fp_cabs.data.remote.GeminiApiClient;
import com.example.fp_cabs.data.remote.GeoapifyApiClient;
import com.example.fp_cabs.model.ChatMessage;
import com.example.fp_cabs.model.DayRoute;
import com.example.fp_cabs.model.GeocodedPlace;
import com.example.fp_cabs.model.Itinerary;
import com.example.fp_cabs.model.ItineraryStop;
import com.example.fp_cabs.model.RouteResult;
import com.example.fp_cabs.util.AppExecutors;
import com.example.fp_cabs.util.ResultCallback;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;

/**
 * Hybrid Scheduler: Gemini Structured JSON -> Parallel Geoapify Geocoding -> Per-Day Routing -> Time Sync.
 */
public final class ItineraryScheduler {
    public enum Stage {
        AI_SCHEDULING("Menyusun jadwal dengan AI..."),
        GEOCODING("Memverifikasi koordinat lokasi..."),
        ROUTING("Menghitung rute perjalanan...");

        private final String label;

        Stage(String label) {
            this.label = label;
        }

        @NonNull
        public String getLabel() {
            return label;
        }
    }

    public interface ProgressListener {
        void onStageChanged(@NonNull Stage stage);
    }

    private final GeminiApiClient geminiClient;
    private final GeoapifyApiClient geoapifyClient;
    private final AppExecutors executors;

    public ItineraryScheduler(
            @NonNull GeminiApiClient geminiClient,
            @NonNull GeoapifyApiClient geoapifyClient,
            @NonNull AppExecutors executors
    ) {
        this.geminiClient = geminiClient;
        this.geoapifyClient = geoapifyClient;
        this.executors = executors;
    }

    public void buildFinalItinerary(
            @NonNull List<ChatMessage> history,
            @Nullable String startLocationLabel,
            @Nullable Double startLat,
            @Nullable Double startLng,
            @Nullable ProgressListener progressListener,
            @NonNull ResultCallback<Itinerary> callback
    ) {
        executors.io().execute(() -> {
            try {
                notifyStage(progressListener, Stage.AI_SCHEDULING);
                Itinerary itinerary = geminiClient.generateStructuredItineraryBlocking(
                        history, startLocationLabel, startLat, startLng
                );

                notifyStage(progressListener, Stage.GEOCODING);
                Double cityLat = startLat;
                Double cityLng = startLng;
                if (!itinerary.getCity().isEmpty()) {
                    try {
                        GeocodedPlace cityPlace = geoapifyClient.geocodePlace(itinerary.getCity(), startLat, startLng);
                        if (cityPlace != null) {
                            cityLat = cityPlace.getLat();
                            cityLng = cityPlace.getLng();
                        }
                    } catch (Exception ignored) {
                    }
                }

                verifyStopsCoordinatesParallel(itinerary, cityLat, cityLng);

                notifyStage(progressListener, Stage.ROUTING);
                recalculateAllDaysBlocking(itinerary);

                executors.runOnMain(() -> callback.onSuccess(itinerary));
            } catch (Exception e) {
                String msg = e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Gagal menyusun itinerary.";
                executors.runOnMain(() -> callback.onError(msg));
            }
        });
    }

    public void recalculateRouteForDay(
            @NonNull Itinerary itinerary,
            int dayNumber,
            @NonNull ResultCallback<Itinerary> callback
    ) {
        executors.io().execute(() -> {
            try {
                Itinerary copy = itinerary.copy();
                recalculateSingleDayBlocking(copy, dayNumber);
                recomputeTotals(copy);
                executors.runOnMain(() -> callback.onSuccess(copy));
            } catch (Exception e) {
                String msg = e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Gagal menghitung ulang rute.";
                executors.runOnMain(() -> callback.onError(msg));
            }
        });
    }

    private void verifyStopsCoordinatesParallel(
            @NonNull Itinerary itinerary,
            @Nullable Double biasLat,
            @Nullable Double biasLng
    ) {
        List<ItineraryStop> stops = itinerary.getStops();
        if (stops.isEmpty()) return;

        List<Callable<Void>> tasks = new ArrayList<>();
        for (ItineraryStop stop : stops) {
            tasks.add(() -> {
                GeocodedPlace found = null;
                try {
                    found = geoapifyClient.geocodePlace(stop.getSearchQuery(), biasLat, biasLng);
                    if (found == null && !stop.getName().isEmpty()) {
                        String fallbackQuery = stop.getName() + (itinerary.getCity().isEmpty() ? "" : ", " + itinerary.getCity());
                        found = geoapifyClient.geocodePlace(fallbackQuery, biasLat, biasLng);
                    }
                } catch (Exception ignored) {
                }

                if (found != null) {
                    stop.setLat(found.getLat());
                    stop.setLng(found.getLng());
                    stop.setAddress(found.getFormattedAddress());
                    stop.setGeocodeVerified(true);
                } else {
                    if (biasLat != null && biasLng != null) {
                        stop.setLat(biasLat);
                        stop.setLng(biasLng);
                    }
                    stop.setGeocodeVerified(false);
                }
                return null;
            });
        }

        try {
            List<Future<Void>> futures = executors.io().invokeAll(tasks);
            for (Future<Void> f : futures) {
                f.get();
            }
        } catch (Exception ignored) {
        }
    }

    private void recalculateAllDaysBlocking(@NonNull Itinerary itinerary) {
        for (int day = 1; day <= itinerary.getTotalDays(); day++) {
            recalculateSingleDayBlocking(itinerary, day);
        }
        recomputeTotals(itinerary);
    }

    private void recalculateSingleDayBlocking(@NonNull Itinerary itinerary, int dayNumber) {
        List<ItineraryStop> dayStops = new ArrayList<>();
        for (ItineraryStop s : itinerary.getStops()) {
            if (s.getDayNumber() == dayNumber) {
                dayStops.add(s);
            }
        }
        dayStops.sort(Comparator.comparingInt(ItineraryStop::getOrder));
        for (int i = 0; i < dayStops.size(); i++) {
            dayStops.get(i).setOrder(i + 1);
        }

        if (dayStops.isEmpty()) {
            itinerary.getDayRoutes().remove(String.valueOf(dayNumber));
            return;
        }

        dayStops.get(0).setTravelDistanceFromPrevM(0);
        dayStops.get(0).setTravelDurationFromPrevMin(0);

        List<double[]> waypoints = new ArrayList<>();
        for (ItineraryStop s : dayStops) {
            if (s.getLat() != 0.0 || s.getLng() != 0.0) {
                waypoints.add(new double[]{s.getLat(), s.getLng()});
            }
        }

        DayRoute dayRoute = new DayRoute();
        dayRoute.setDayNumber(dayNumber);
        dayRoute.setDate(itinerary.getStartDate());

        if (waypoints.size() >= 2) {
            try {
                RouteResult route = geoapifyClient.fetchRoute(waypoints, itinerary.getTransportMode());
                dayRoute.setDistanceMeters(route.getTotalDistanceMeters());
                dayRoute.setDurationSeconds(route.getTotalDurationSeconds());
                dayRoute.setEncodedPolyline(route.getEncodedPolyline());

                List<RouteResult.LegInfo> legs = route.getLegs();
                for (int i = 1; i < dayStops.size(); i++) {
                    if (i - 1 < legs.size()) {
                        RouteResult.LegInfo leg = legs.get(i - 1);
                        dayStops.get(i).setTravelDistanceFromPrevM(leg.getDistanceMeters());
                        dayStops.get(i).setTravelDurationFromPrevMin(Math.max(1, Math.round(leg.getDurationSeconds() / 60f)));
                    }
                }
            } catch (Exception ignored) {
                // Keep Haversine fallback distances when routing fails
                int totalDist = 0;
                for (int i = 1; i < dayStops.size(); i++) {
                    ItineraryStop prev = dayStops.get(i - 1);
                    ItineraryStop curr = dayStops.get(i);
                    int d = (int) Math.round(GeoGeometryUtils.haversineDistanceMeters(
                            prev.getLat(), prev.getLng(), curr.getLat(), curr.getLng()
                    ));
                    curr.setTravelDistanceFromPrevM(d);
                    curr.setTravelDurationFromPrevMin(Math.max(5, d / 400));
                    totalDist += d;
                }
                dayRoute.setDistanceMeters(totalDist);
                dayRoute.setDurationSeconds((totalDist / 400) * 60);
            }
        }

        normalizeDaySchedule(dayStops);
        Map<String, DayRoute> routes = itinerary.getDayRoutes();
        if (routes == null) {
            routes = new HashMap<>();
            itinerary.setDayRoutes(routes);
        }
        routes.put(String.valueOf(dayNumber), dayRoute);
    }

    /**
     * Pure schedule normalization: ensures nextStop.startTime >= prevStop.endTime + travelMin + 5 min buffer.
     */
    public static void normalizeDaySchedule(@NonNull List<ItineraryStop> orderedDayStops) {
        if (orderedDayStops.size() < 2) {
            return;
        }
        for (int i = 1; i < orderedDayStops.size(); i++) {
            ItineraryStop prev = orderedDayStops.get(i - 1);
            ItineraryStop curr = orderedDayStops.get(i);

            int prevEndMin = GeoGeometryUtils.parseTimeToMinutes(prev.getEndTime());
            int earliestStart = prevEndMin + Math.max(0, curr.getTravelDurationFromPrevMin()) + 5;
            int currentStart = GeoGeometryUtils.parseTimeToMinutes(curr.getStartTime());

            if (currentStart < earliestStart) {
                int duration = Math.max(15, curr.getDurationMinutes());
                curr.setStartTime(GeoGeometryUtils.formatMinutesToTime(earliestStart));
                curr.setEndTime(GeoGeometryUtils.formatMinutesToTime(earliestStart + duration));
            }
        }
    }

    private void recomputeTotals(@NonNull Itinerary itinerary) {
        int totalDist = 0;
        int totalDur = 0;
        for (DayRoute dr : itinerary.getDayRoutes().values()) {
            totalDist += dr.getDistanceMeters();
            totalDur += dr.getDurationSeconds();
        }
        itinerary.setTotalDistanceMeters(totalDist);
        itinerary.setTotalDurationSeconds(totalDur);

        long totalCost = 0L;
        for (ItineraryStop s : itinerary.getStops()) {
            totalCost += s.getEstimatedCost();
        }
        if (totalCost > 0L) {
            itinerary.setTotalEstimatedBudget(totalCost);
        }
        Collections.sort(itinerary.getStops(), Comparator
                .comparingInt(ItineraryStop::getDayNumber)
                .thenComparingInt(ItineraryStop::getOrder));
    }

    private void notifyStage(@Nullable ProgressListener listener, @NonNull Stage stage) {
        if (listener != null) {
            executors.runOnMain(() -> listener.onStageChanged(stage));
        }
    }
}
