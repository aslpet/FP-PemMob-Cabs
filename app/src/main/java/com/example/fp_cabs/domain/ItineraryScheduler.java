package com.example.fp_cabs.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.fp_cabs.data.remote.GeminiApiClient;
import com.example.fp_cabs.data.remote.TomTomApiClient;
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
 * Hybrid Scheduler: Gemini Structured JSON -> Parallel TomTom Geocoding -> Per-Day Routing -> Time Sync.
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
    private final TomTomApiClient tomTomClient;
    private final AppExecutors executors;

    public ItineraryScheduler(
            @NonNull GeminiApiClient geminiClient,
            @NonNull TomTomApiClient tomTomClient,
            @NonNull AppExecutors executors
    ) {
        this.geminiClient = geminiClient;
        this.tomTomClient = tomTomClient;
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
                Double cityLat = null;
                Double cityLng = null;
                if (!itinerary.getCity().isEmpty()) {
                    try {
                        GeocodedPlace cityPlace = tomTomClient.geocodeCity(itinerary.getCity());
                        if (cityPlace != null) {
                            cityLat = cityPlace.getLat();
                            cityLng = cityPlace.getLng();
                        }
                    } catch (Exception ignored) {
                    }
                }
                if (cityLat == null || cityLng == null) {
                    cityLat = startLat;
                    cityLng = startLng;
                }

                verifyStopsCoordinatesParallel(itinerary, cityLat, cityLng, startLocationLabel, startLat, startLng);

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
            @Nullable Double cityLat,
            @Nullable Double cityLng,
            @Nullable String startLocationLabel,
            @Nullable Double startLat,
            @Nullable Double startLng
    ) {
        List<ItineraryStop> stops = itinerary.getStops();
        if (stops.isEmpty()) return;

        String city = itinerary.getCity().trim();
        List<Callable<Void>> tasks = new ArrayList<>();
        for (ItineraryStop stop : stops) {
            tasks.add(() -> {
                if (startLat != null && startLng != null
                        && PlaceGeocodeMatcher.matchesStartLabel(stop.getName(), startLocationLabel)) {
                    stop.setLat(startLat);
                    stop.setLng(startLng);
                    stop.setAddress(startLocationLabel != null ? startLocationLabel : stop.getAddress());
                    stop.setGeocodeVerified(true);
                    return null;
                }

                GeocodedPlace found = null;
                String expectedName = PlaceGeocodeMatcher.cleanQuery(stop.getName(), null);
                if (expectedName.isEmpty()) {
                    expectedName = stop.getName();
                }

                try {
                    String primaryQuery = appendCityIfMissing(stop.getSearchQuery(), city);
                    if (!primaryQuery.isEmpty()) {
                        found = tomTomClient.geocodeVerifiedPlace(primaryQuery, expectedName, city, cityLat, cityLng);
                    }
                    String cleanedWithCity = PlaceGeocodeMatcher.cleanQuery(stop.getName(), city);
                    if (found == null && !cleanedWithCity.isEmpty() && !cleanedWithCity.equalsIgnoreCase(primaryQuery)) {
                        found = tomTomClient.geocodeVerifiedPlace(cleanedWithCity, expectedName, city, cityLat, cityLng);
                    }
                    String mainCity = PlaceGeocodeMatcher.stripIndonesianSubRegion(city);
                    if (found == null && !mainCity.isEmpty() && !mainCity.equalsIgnoreCase(city)) {
                        String cleanedWithMainCity = PlaceGeocodeMatcher.cleanQuery(stop.getName(), mainCity);
                        if (!cleanedWithMainCity.isEmpty()
                                && !cleanedWithMainCity.equalsIgnoreCase(primaryQuery)
                                && !cleanedWithMainCity.equalsIgnoreCase(cleanedWithCity)) {
                            found = tomTomClient.geocodeVerifiedPlace(cleanedWithMainCity, expectedName, mainCity, cityLat, cityLng);
                        }
                    }
                    if (found == null && !stop.getName().trim().isEmpty()) {
                        String fallbackQuery = appendCityIfMissing(stop.getName(), city);
                        if (!fallbackQuery.equalsIgnoreCase(primaryQuery) && !fallbackQuery.equalsIgnoreCase(cleanedWithCity)) {
                            found = tomTomClient.geocodeVerifiedPlace(fallbackQuery, expectedName, city, cityLat, cityLng);
                        }
                    }
                } catch (Exception ignored) {
                }

                if (found != null) {
                    stop.setLat(found.getLat());
                    stop.setLng(found.getLng());
                    stop.setAddress(found.getFormattedAddress());
                    stop.setGeocodeVerified(true);
                } else {
                    stop.setLat(0.0);
                    stop.setLng(0.0);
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

    @NonNull
    private static String appendCityIfMissing(@Nullable String query, @NonNull String city) {
        String q = query != null ? query.trim() : "";
        if (q.isEmpty() || city.isEmpty()) return q;
        if (q.toLowerCase().contains(city.toLowerCase())) return q;
        return q + ", " + city;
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

        for (ItineraryStop s : dayStops) {
            s.setTravelDistanceFromPrevM(0);
            s.setTravelDurationFromPrevMin(0);
        }

        List<ItineraryStop> verifiedStops = new ArrayList<>();
        for (ItineraryStop s : dayStops) {
            if (s.isGeocodeVerified() && (s.getLat() != 0.0 || s.getLng() != 0.0)) {
                verifiedStops.add(s);
            }
        }

        List<double[]> waypoints = new ArrayList<>();
        List<Integer> waypointStopIndices = new ArrayList<>();
        for (int i = 0; i < verifiedStops.size(); i++) {
            ItineraryStop s = verifiedStops.get(i);
            if (!waypoints.isEmpty()) {
                double[] prevPt = waypoints.get(waypoints.size() - 1);
                double samePlaceDist = GeoGeometryUtils.haversineDistanceMeters(
                        prevPt[0], prevPt[1], s.getLat(), s.getLng()
                );
                if (samePlaceDist < 50.0) {
                    continue;
                }
            }
            waypoints.add(new double[]{s.getLat(), s.getLng()});
            waypointStopIndices.add(i);
        }

        DayRoute dayRoute = new DayRoute();
        dayRoute.setDayNumber(dayNumber);
        dayRoute.setDate(itinerary.getStartDate());

        if (waypoints.size() >= 2) {
            try {
                RouteResult route = tomTomClient.fetchRoute(waypoints, itinerary.getTransportMode());
                dayRoute.setDistanceMeters(route.getTotalDistanceMeters());
                dayRoute.setDurationSeconds(route.getTotalDurationSeconds());
                dayRoute.setEncodedPolyline(route.getEncodedPolyline());

                List<RouteResult.LegInfo> legs = route.getLegs();
                for (int k = 1; k < waypointStopIndices.size(); k++) {
                    if (k - 1 < legs.size()) {
                        RouteResult.LegInfo leg = legs.get(k - 1);
                        ItineraryStop targetStop = verifiedStops.get(waypointStopIndices.get(k));
                        targetStop.setTravelDistanceFromPrevM(leg.getDistanceMeters());
                        targetStop.setTravelDurationFromPrevMin(Math.max(1, Math.round(leg.getDurationSeconds() / 60f)));
                    }
                }
            } catch (Exception ignored) {
                // Keep Haversine fallback distances when routing fails
                int totalDist = 0;
                for (int k = 1; k < waypointStopIndices.size(); k++) {
                    ItineraryStop prev = verifiedStops.get(waypointStopIndices.get(k - 1));
                    ItineraryStop curr = verifiedStops.get(waypointStopIndices.get(k));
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
