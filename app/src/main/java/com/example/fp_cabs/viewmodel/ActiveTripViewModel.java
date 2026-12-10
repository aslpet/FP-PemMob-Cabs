package com.example.fp_cabs.viewmodel;

import android.location.Location;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.example.fp_cabs.data.local.TraveledDistanceStore;
import com.example.fp_cabs.data.local.TripPhotoEntity;
import com.example.fp_cabs.data.remote.GeminiApiClient;
import com.example.fp_cabs.data.remote.TomTomApiClient;
import com.example.fp_cabs.data.repository.AuthRepository;
import com.example.fp_cabs.data.repository.ItineraryRepository;
import com.example.fp_cabs.data.repository.PhotoRepository;
import com.example.fp_cabs.domain.GeoGeometryUtils;
import com.example.fp_cabs.domain.PlaceGeocodeMatcher;
import com.example.fp_cabs.domain.TravelDistanceAccumulator;
import com.example.fp_cabs.domain.TripNavigationEngine;
import com.example.fp_cabs.model.DayRoute;
import com.example.fp_cabs.model.GeocodedPlace;
import com.example.fp_cabs.model.Itinerary;
import com.example.fp_cabs.model.ItineraryStatus;
import com.example.fp_cabs.model.ItineraryStop;
import com.example.fp_cabs.model.ReplanSuggestion;
import com.example.fp_cabs.model.RouteResult;
import com.example.fp_cabs.model.StopStatus;
import com.example.fp_cabs.model.TripEvent;
import com.example.fp_cabs.model.TripUiState;
import com.example.fp_cabs.sensor.CompassSensorManager;
import com.example.fp_cabs.sensor.LocationTracker;
import com.example.fp_cabs.util.AppExecutors;
import com.example.fp_cabs.util.OneTimeEvent;
import com.example.fp_cabs.util.ResultCallback;
import com.example.fp_cabs.util.UserFacingErrors;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/**
 * Java ViewModel orchestrating GPS, Compass (Accel+Mag), TripNavigationEngine,
 * TomTom re-routing, Gemini AI Re-plan, and Firestore progress updates.
 */
public final class ActiveTripViewModel extends ViewModel {
    private final AuthRepository authRepository;
    private final ItineraryRepository itineraryRepository;
    private final PhotoRepository photoRepository;
    private final LocationTracker locationTracker;
    private final CompassSensorManager compassManager;
    private final TomTomApiClient tomTomClient;
    private final GeminiApiClient geminiClient;
    private final AppExecutors executors;
    private final TraveledDistanceStore traveledStore;
    private final TripNavigationEngine engine = new TripNavigationEngine();
    private final TravelDistanceAccumulator distanceAccumulator = new TravelDistanceAccumulator();

    /** Jeda minimum sebelum mencoba lagi mengambil rute yang sebelumnya gagal (rute masih kosong). */
    private static final long EMPTY_ROUTE_RETRY_MS = 30_000L;
    private long lastRouteRequestMs = 0L;
    private boolean routeRequestInFlight = false;
    /** Naik setiap kali rute diminta; hasil permintaan lama yang datang terlambat diabaikan. */
    private int routeRequestSeq = 0;

    private final MutableLiveData<TripUiState> uiState = new MutableLiveData<>(
            new TripUiState(null, null, Collections.emptyList(), null, null, 0f, "[]", "[]", 0.0, 0, 0, false, false, true, null)
    );
    private final MutableLiveData<OneTimeEvent<TripEvent>> tripEvents = new MutableLiveData<>();

    @Nullable
    private Itinerary workingItinerary;
    @Nullable
    private Double userLat;
    @Nullable
    private Double userLng;
    private float azimuthDeg = 0f;
    private String activeRoutePolyline = "[]";
    private List<double[]> activeRoutePoints = Collections.emptyList();
    private double distanceToActiveMeters = 0.0;
    private int etaMinutes = 0;
    private int activeStopPhotoCount = 0;
    private int tripLocalPhotoCount = 0;
    private boolean sensorsStarted = false;
    @Nullable
    private String lastUserRoutedStopId = null;

    @Nullable
    private LiveData<List<TripPhotoEntity>> stopPhotoSource;
    @Nullable
    private String observedPhotoStopId;
    private final Observer<List<TripPhotoEntity>> stopPhotoObserver = list -> {
        activeStopPhotoCount = list != null ? list.size() : 0;
        publishState(false, false, false, null);
    };

    @Nullable
    private LiveData<List<TripPhotoEntity>> tripPhotoSource;
    @Nullable
    private String observedPhotoItineraryId;
    private final Observer<List<TripPhotoEntity>> tripPhotoObserver = this::onTripPhotosChanged;

    private void onTripPhotosChanged(@Nullable List<TripPhotoEntity> list) {
        int existing = 0;
        if (list != null) {
            for (TripPhotoEntity p : list) {
                if (photoRepository.fileExists(p.filePath)) {
                    existing++;
                }
            }
        }
        tripLocalPhotoCount = existing;
        if (workingItinerary != null && existing > workingItinerary.getPhotoCount()) {
            workingItinerary.setPhotoCount(existing);
        }
        publishState(false, false, false, null);
    }

    public ActiveTripViewModel(
            @NonNull AuthRepository authRepository,
            @NonNull ItineraryRepository itineraryRepository,
            @NonNull PhotoRepository photoRepository,
            @NonNull LocationTracker locationTracker,
            @NonNull CompassSensorManager compassManager,
            @NonNull TomTomApiClient tomTomClient,
            @NonNull GeminiApiClient geminiClient,
            @NonNull TraveledDistanceStore traveledStore,
            @NonNull AppExecutors executors
    ) {
        this.traveledStore = traveledStore;
        this.authRepository = authRepository;
        this.itineraryRepository = itineraryRepository;
        this.photoRepository = photoRepository;
        this.locationTracker = locationTracker;
        this.compassManager = compassManager;
        this.tomTomClient = tomTomClient;
        this.geminiClient = geminiClient;
        this.executors = executors;
    }

    @NonNull
    public LiveData<TripUiState> getUiState() {
        return uiState;
    }

    @NonNull
    public LiveData<OneTimeEvent<TripEvent>> getTripEvents() {
        return tripEvents;
    }

    public void loadItinerary(@NonNull String itineraryId) {
        if (workingItinerary != null && itineraryId.equals(workingItinerary.getId())) {
            return;
        }
        String uid = authRepository.getCurrentUserId();
        if (uid == null) {
            publishState(false, false, false, "Sesi login berakhir.");
            return;
        }
        publishState(false, false, true, null);
        itineraryRepository.getItineraryById(uid, itineraryId, new ResultCallback<>() {
            @Override
            public void onSuccess(@NonNull Itinerary item) {
                workingItinerary = item.copy();
                if (!ItineraryStatus.IN_PROGRESS.equals(workingItinerary.getStatus())) {
                    workingItinerary.setStatus(ItineraryStatus.IN_PROGRESS);
                }
                lastUserRoutedStopId = null;
                ensureActiveStopExists();
                recomputeActiveRouteFromUserOrDay();
                attachTripPhotoObserver();
                attachStopPhotoObserver();
                publishState(false, false, false, null);
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                publishState(false, false, false,
                        UserFacingErrors.fromRaw(errorMessage, "Perjalanan gagal dimuat. Coba buka lagi."));
            }
        });
    }

    public void startSensors() {
        if (sensorsStarted) return;
        sensorsStarted = true;
        locationTracker.startTracking(this::onLocationUpdated);
        compassManager.start(newAzimuth -> {
            azimuthDeg = newAzimuth;
            publishState(false, false, false, null);
        });
    }

    public void stopSensors() {
        if (!sensorsStarted) return;
        sensorsStarted = false;
        locationTracker.stopTracking();
        compassManager.stop();
        distanceAccumulator.reset();
    }

    private void onLocationUpdated(@NonNull Location location) {
        userLat = location.getLatitude();
        userLng = location.getLongitude();
        compassManager.updateLocationForDeclination(userLat, userLng, location.getAltitude());

        if (workingItinerary == null) {
            publishState(false, false, false, null);
            return;
        }
        ItineraryStop activeStop = TripNavigationEngine.findActiveStop(workingItinerary);
        if (activeStop == null) {
            publishState(false, false, false, null);
            return;
        }

        accumulateTraveledDistance(location);

        // Hitung rute langsung dari posisi GPS pengguna pada fix pertama untuk stop aktif saat ini.
        long now = System.currentTimeMillis();
        boolean hasValidCoords = activeStop.isGeocodeVerified()
                && (activeStop.getLat() != 0.0 || activeStop.getLng() != 0.0);
        if (!hasValidCoords) {
            distanceToActiveMeters = 0.0;
            etaMinutes = 0;
            publishState(false, false, false, null);
            return;
        }
        if (!activeStop.getId().equals(lastUserRoutedStopId) && !routeRequestInFlight) {
            lastUserRoutedStopId = activeStop.getId();
            rerouteToActiveStop(userLat, userLng, activeStop);
        } else if (hasValidCoords && "[]".equals(activeRoutePolyline) && !routeRequestInFlight
                && now - lastRouteRequestMs >= EMPTY_ROUTE_RETRY_MS) {
            recomputeActiveRouteFromUserOrDay();
        }

        Calendar cal = Calendar.getInstance();
        int nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        // Deteksi terlambat hanya berlaku kalau hari aktif memang dijadwalkan hari ini.
        Boolean scheduledToday = TripNavigationEngine.isDayScheduledOn(
                workingItinerary.getStartDate(), workingItinerary.getCurrentDayNumber(), cal
        );
        TripNavigationEngine.LocationEvalResult eval = engine.evaluateLocation(
                userLat,
                userLng,
                activeStop,
                activeRoutePoints,
                etaMinutes,
                nowMinutes,
                System.currentTimeMillis(),
                scheduledToday
        );
        distanceToActiveMeters = eval.distanceToTargetMeters;
        if (etaMinutes == 0 && distanceToActiveMeters > 0) {
            etaMinutes = Math.max(1, (int) Math.round(distanceToActiveMeters / 400.0));
        }

        if (eval.arrivedTriggered) {
            tripEvents.setValue(new OneTimeEvent<>(TripEvent.arrival(activeStop.copy())));
        } else if (eval.offRouteTriggered) {
            rerouteToActiveStop(userLat, userLng, activeStop);
        } else if (eval.runningLateTriggered) {
            tripEvents.setValue(new OneTimeEvent<>(TripEvent.delay(eval.lateMinutes)));
        }
        publishState(false, false, false, null);
    }

    private void accumulateTraveledDistance(@NonNull Location location) {
        if (workingItinerary == null) return;
        float accuracy = location.hasAccuracy() ? location.getAccuracy() : -1f;
        double added = distanceAccumulator.accept(
                location.getLatitude(), location.getLongitude(), accuracy, location.getTime()
        );
        if (added > 0) {
            traveledStore.add(workingItinerary.getId(), workingItinerary.getCurrentDayNumber(), added);
        }
    }

    public void markArrivedManual() {
        if (workingItinerary == null) return;
        ItineraryStop active = TripNavigationEngine.findActiveStop(workingItinerary);
        if (active != null) {
            tripEvents.setValue(new OneTimeEvent<>(TripEvent.arrival(active.copy())));
        }
    }

    public void openDelayDialogManual() {
        if (workingItinerary == null) return;
        ItineraryStop active = TripNavigationEngine.findActiveStop(workingItinerary);
        int lateMin = 15;
        if (active != null) {
            Calendar cal = Calendar.getInstance();
            int nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
            int scheduled = GeoGeometryUtils.parseTimeToMinutes(active.getStartTime());
            lateMin = Math.max(5, nowMin + etaMinutes - scheduled);
        }
        tripEvents.setValue(new OneTimeEvent<>(TripEvent.delay(lateMin)));
    }

    public void confirmStopDoneAndNext() {
        resolveCurrentStop(StopStatus.DONE);
    }

    public void skipCurrentStop() {
        resolveCurrentStop(StopStatus.SKIPPED);
    }

    /**
     * Lewati satu tempat dari "Jadwal hari ini". Kalau tempat itu tujuan sekarang, sama dengan
     * {@link #skipCurrentStop()}; kalau masih menunggu giliran, cukup ditandai dilewati sehingga
     * nanti dilompati saat pindah ke tempat berikutnya.
     */
    public void skipStop(@NonNull String stopId) {
        if (workingItinerary == null) return;
        for (ItineraryStop stop : workingItinerary.getStops()) {
            if (!stopId.equals(stop.getId())) continue;
            if (StopStatus.ACTIVE.equals(stop.getStatus())) {
                skipCurrentStop();
            } else if (StopStatus.UPCOMING.equals(stop.getStatus())) {
                stop.setStatus(StopStatus.SKIPPED);
                persistWorkingItinerary();
                publishState(false, false, false, null);
            }
            return;
        }
    }

    private void resolveCurrentStop(@NonNull String status) {
        if (workingItinerary == null) return;
        TripNavigationEngine.AdvanceOutcome outcome = engine.resolveActiveStopAndAdvance(
                workingItinerary, status, System.currentTimeMillis()
        );
        persistWorkingItinerary();

        if (outcome == TripNavigationEngine.AdvanceOutcome.NEXT_STOP) {
            recomputeActiveRouteFromUserOrDay();
            attachStopPhotoObserver();
            publishState(false, false, false, null);
        } else if (outcome == TripNavigationEngine.AdvanceOutcome.DAY_COMPLETED) {
            publishState(false, false, false, null);
            tripEvents.setValue(new OneTimeEvent<>(TripEvent.dayCompleted(workingItinerary.getCurrentDayNumber())));
        } else {
            publishState(false, false, false, null);
            tripEvents.setValue(new OneTimeEvent<>(TripEvent.tripCompleted(workingItinerary.getId())));
        }
    }

    public void shiftScheduleAndReroute(int delayMinutes) {
        if (workingItinerary == null) return;
        TripNavigationEngine.shiftRemainingStops(
                workingItinerary.getStops(),
                workingItinerary.getCurrentDayNumber(),
                Math.max(15, delayMinutes)
        );
        persistWorkingItinerary();
        recomputeActiveRouteFromUserOrDay();
        publishState(false, false, false, null);
    }

    public void requestAiReplan() {
        if (workingItinerary == null) return;
        ItineraryStop active = TripNavigationEngine.findActiveStop(workingItinerary);
        if (active == null) return;

        List<ItineraryStop> remaining = new ArrayList<>();
        for (ItineraryStop s : TripNavigationEngine.getOrderedDayStops(workingItinerary, workingItinerary.getCurrentDayNumber())) {
            if (StopStatus.ACTIVE.equals(s.getStatus()) || StopStatus.UPCOMING.equals(s.getStatus())) {
                remaining.add(s.copy());
            }
        }
        double lat = userLat != null ? userLat : active.getLat();
        double lng = userLng != null ? userLng : active.getLng();

        Calendar cal = Calendar.getInstance();
        String nowStr = GeoGeometryUtils.formatMinutesToTime(cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE));
        String city = workingItinerary.getCity();
        String mode = workingItinerary.getTransportMode();

        publishState(false, true, false, null);
        executors.io().execute(() -> {
            try {
                ReplanSuggestion suggestion = geminiClient.replanRemainingStopsBlocking(
                        lat, lng, nowStr, remaining, city, mode
                );
                // Verify geocoding for any new/adjusted stops
                for (ItineraryStop s : suggestion.getAdjustedStops()) {
                    try {
                        String expected = PlaceGeocodeMatcher.cleanQuery(s.getName(), null);
                        if (expected.isEmpty()) expected = s.getName();
                        GeocodedPlace place = tomTomClient.geocodeVerifiedPlace(
                                s.getSearchQuery(), expected, city, lat, lng
                        );
                        if (place != null) {
                            s.setLat(place.getLat());
                            s.setLng(place.getLng());
                            s.setAddress(place.getFormattedAddress());
                            s.setGeocodeVerified(true);
                        } else {
                            s.setLat(0.0);
                            s.setLng(0.0);
                            s.setGeocodeVerified(false);
                        }
                    } catch (Exception ignored) {
                    }
                }
                executors.runOnMain(() -> {
                    publishState(false, false, false, null);
                    tripEvents.setValue(new OneTimeEvent<>(TripEvent.aiReplanPreview(suggestion)));
                });
            } catch (Exception e) {
                executors.runOnMain(() -> publishState(false, false, false,
                        e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Gagal meminta AI Re-plan."));
            }
        });
    }

    public void applyAiReplanSuggestion(@NonNull ReplanSuggestion suggestion) {
        if (workingItinerary == null) return;
        int day = workingItinerary.getCurrentDayNumber();
        List<ItineraryStop> kept = new ArrayList<>();
        for (ItineraryStop s : workingItinerary.getStops()) {
            if (s.getDayNumber() != day || StopStatus.DONE.equals(s.getStatus()) || StopStatus.SKIPPED.equals(s.getStatus())) {
                kept.add(s);
            }
        }
        int baseOrder = 1;
        for (ItineraryStop s : kept) {
            if (s.getDayNumber() == day) baseOrder++;
        }
        List<ItineraryStop> adjusted = suggestion.getAdjustedStops();
        for (int i = 0; i < adjusted.size(); i++) {
            ItineraryStop adj = adjusted.get(i).copy();
            adj.setDayNumber(day);
            adj.setOrder(baseOrder + i);
            adj.setStatus(i == 0 ? StopStatus.ACTIVE : StopStatus.UPCOMING);
            kept.add(adj);
        }
        workingItinerary.setStops(kept);
        persistWorkingItinerary();
        recomputeActiveRouteFromUserOrDay();
        attachStopPhotoObserver();
        publishState(false, false, false, null);
    }

    public void restAndSaveForNextDay() {
        if (workingItinerary == null) return;
        engine.moveToNextDay(workingItinerary);
        persistWorkingItinerary();
        tripEvents.setValue(new OneTimeEvent<>(TripEvent.navigateAlbumSaved()));
    }

    public void continueToNextDay() {
        if (workingItinerary == null) return;
        engine.moveToNextDay(workingItinerary);
        distanceAccumulator.reset();
        persistWorkingItinerary();
        recomputeActiveRouteFromUserOrDay();
        attachStopPhotoObserver();
        publishState(false, false, false, null);
    }

    public void finishTripEarly() {
        if (workingItinerary == null) return;
        engine.finishTripEarly(workingItinerary, System.currentTimeMillis());
        persistWorkingItinerary();
        publishState(false, false, false, null);
        tripEvents.setValue(new OneTimeEvent<>(TripEvent.tripCompleted(workingItinerary.getId())));
    }

    public void openRecapFromCompleted() {
        if (workingItinerary == null) return;
        tripEvents.setValue(new OneTimeEvent<>(TripEvent.navigateRecap(workingItinerary.getId())));
    }

    public void clearError() {
        publishState(false, false, false, null);
    }

    private void ensureActiveStopExists() {
        if (workingItinerary == null) return;
        List<ItineraryStop> dayStops = TripNavigationEngine.getOrderedDayStops(
                workingItinerary, workingItinerary.getCurrentDayNumber()
        );
        boolean hasActive = false;
        for (ItineraryStop s : dayStops) {
            if (StopStatus.ACTIVE.equals(s.getStatus())) {
                hasActive = true;
                break;
            }
        }
        if (!hasActive) {
            for (ItineraryStop s : dayStops) {
                if (StopStatus.UPCOMING.equals(s.getStatus())) {
                    s.setStatus(StopStatus.ACTIVE);
                    break;
                }
            }
        }
    }

    private void recomputeActiveRouteFromUserOrDay() {
        if (workingItinerary == null) return;
        ItineraryStop active = TripNavigationEngine.findActiveStop(workingItinerary);
        if (active == null) return;
        if (userLat != null && userLng != null) {
            rerouteToActiveStop(userLat, userLng, active);
        } else {
            DayRoute dr = workingItinerary.getDayRoutes().get(String.valueOf(workingItinerary.getCurrentDayNumber()));
            if (dr != null) {
                activeRoutePolyline = dr.getEncodedPolyline();
                activeRoutePoints = GeoGeometryUtils.parsePolylineJson(activeRoutePolyline);
            }
        }
    }

    private void rerouteToActiveStop(double fromLat, double fromLng, @NonNull ItineraryStop targetStop) {
        if (workingItinerary == null) return;
        if (!targetStop.isGeocodeVerified() || (targetStop.getLat() == 0.0 && targetStop.getLng() == 0.0)) {
            activeRoutePolyline = "[]";
            activeRoutePoints = Collections.emptyList();
            distanceToActiveMeters = 0.0;
            etaMinutes = 0;
            publishState(false, false, false, null);
            return;
        }
        String mode = workingItinerary.getTransportMode();
        List<double[]> waypoints = new ArrayList<>();
        waypoints.add(new double[]{fromLat, fromLng});
        waypoints.add(new double[]{targetStop.getLat(), targetStop.getLng()});

        final int seq = ++routeRequestSeq;
        routeRequestInFlight = true;
        lastRouteRequestMs = System.currentTimeMillis();
        publishState(true, false, false, null);
        executors.io().execute(() -> {
            try {
                RouteResult route = tomTomClient.fetchRoute(waypoints, mode);
                executors.runOnMain(() -> {
                    if (seq != routeRequestSeq) return; // sudah ada permintaan yang lebih baru
                    routeRequestInFlight = false;
                    activeRoutePolyline = route.getEncodedPolyline();
                    activeRoutePoints = route.getCoordinates();
                    distanceToActiveMeters = route.getTotalDistanceMeters();
                    etaMinutes = Math.max(1, Math.round(route.getTotalDurationSeconds() / 60f));
                    publishState(false, false, false, null);
                });
            } catch (Exception ignored) {
                executors.runOnMain(() -> {
                    if (seq != routeRequestSeq) return;
                    routeRequestInFlight = false;
                    publishState(false, false, false, null);
                });
            }
        });
    }

    private void persistWorkingItinerary() {
        if (workingItinerary == null) return;
        String uid = authRepository.getCurrentUserId();
        if (uid == null) return;
        if (tripLocalPhotoCount > workingItinerary.getPhotoCount()) {
            workingItinerary.setPhotoCount(tripLocalPhotoCount);
        }
        itineraryRepository.saveItinerary(uid, workingItinerary, new ResultCallback<>() {
            @Override
            public void onSuccess(@NonNull Itinerary saved) {
                // Keep synced in Firestore
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                // Non-blocking save failure during active trip
            }
        });
    }

    private void attachTripPhotoObserver() {
        if (workingItinerary == null) return;
        String uid = authRepository.getCurrentUserId();
        String itineraryId = workingItinerary.getId();
        if (uid == null || itineraryId.isEmpty()) return;
        if (itineraryId.equals(observedPhotoItineraryId)) return;

        if (tripPhotoSource != null) {
            tripPhotoSource.removeObserver(tripPhotoObserver);
        }
        observedPhotoItineraryId = itineraryId;
        tripPhotoSource = photoRepository.observePhotosByItinerary(uid, itineraryId);
        tripPhotoSource.observeForever(tripPhotoObserver);
    }

    private void attachStopPhotoObserver() {
        if (workingItinerary == null) return;
        String uid = authRepository.getCurrentUserId();
        ItineraryStop active = TripNavigationEngine.findActiveStop(workingItinerary);
        if (uid == null || active == null) return;
        if (active.getId().equals(observedPhotoStopId)) return;

        if (stopPhotoSource != null) {
            stopPhotoSource.removeObserver(stopPhotoObserver);
        }
        observedPhotoStopId = active.getId();
        stopPhotoSource = photoRepository.observePhotosByStop(uid, workingItinerary.getId(), active.getId());
        stopPhotoSource.observeForever(stopPhotoObserver);
    }

    private void publishState(
            boolean isRerouting,
            boolean isAiReplanning,
            boolean isLoading,
            @Nullable String error
    ) {
        Itinerary copy = workingItinerary != null ? workingItinerary.copy() : null;
        ItineraryStop active = copy != null ? TripNavigationEngine.findActiveStop(copy) : null;
        List<ItineraryStop> dayStops = copy != null
                ? TripNavigationEngine.getOrderedDayStops(copy, copy.getCurrentDayNumber())
                : Collections.emptyList();
        DayRoute dr = copy != null
                ? copy.getDayRoutes().get(String.valueOf(copy.getCurrentDayNumber()))
                : null;
        String dayPolyline = dr != null ? dr.getEncodedPolyline() : "[]";
        double traveledDay = copy != null ? traveledStore.getDayMeters(copy.getId(), copy.getCurrentDayNumber()) : 0.0;
        double traveledTotal = copy != null ? traveledStore.getTotalMeters(copy.getId()) : 0.0;

        uiState.setValue(new TripUiState(
                copy,
                active,
                dayStops,
                userLat,
                userLng,
                azimuthDeg,
                activeRoutePolyline,
                dayPolyline,
                distanceToActiveMeters,
                etaMinutes,
                activeStopPhotoCount,
                isRerouting,
                isAiReplanning,
                isLoading,
                error,
                traveledDay,
                traveledTotal
        ));
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        stopSensors();
        if (stopPhotoSource != null) {
            stopPhotoSource.removeObserver(stopPhotoObserver);
        }
        if (tripPhotoSource != null) {
            tripPhotoSource.removeObserver(tripPhotoObserver);
        }
    }
}
