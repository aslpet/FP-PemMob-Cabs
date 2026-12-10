package com.example.fp_cabs.viewmodel;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.fp_cabs.data.remote.TomTomApiClient;
import com.example.fp_cabs.data.repository.AuthRepository;
import com.example.fp_cabs.data.repository.ItineraryRepository;
import com.example.fp_cabs.domain.GeoGeometryUtils;
import com.example.fp_cabs.domain.ItineraryScheduler;
import com.example.fp_cabs.model.GeocodedPlace;
import com.example.fp_cabs.model.Itinerary;
import com.example.fp_cabs.model.ItineraryStatus;
import com.example.fp_cabs.model.ItineraryStop;
import com.example.fp_cabs.model.PreviewUiState;
import com.example.fp_cabs.model.StopStatus;
import com.example.fp_cabs.util.AppExecutors;
import com.example.fp_cabs.util.OneTimeEvent;
import com.example.fp_cabs.util.ResultCallback;
import com.example.fp_cabs.util.UserFacingErrors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Java ViewModel managing Preview Itinerary (Timeline, Sheets Table, Map Preview, Editing & Auto Re-route).
 */
public final class PreviewViewModel extends ViewModel {
    private static final String TAG = "PreviewViewModel";

    private final AuthRepository authRepository;
    private final ItineraryRepository itineraryRepository;
    private final TomTomApiClient tomTomClient;
    private final ItineraryScheduler scheduler;
    private final AppExecutors executors;

    private final MutableLiveData<PreviewUiState> uiState = new MutableLiveData<>(
            new PreviewUiState(null, true, false, false, false, 0, 1, null, false, null)
    );
    private final MutableLiveData<OneTimeEvent<String>> navigateToAlbumEvent = new MutableLiveData<>();
    private final MutableLiveData<OneTimeEvent<String>> navigateToActiveTripEvent = new MutableLiveData<>();

    @Nullable
    private Itinerary workingItinerary;
    private int timelineDay = 0;
    private int mapDay = 1;
    private List<GeocodedPlace> autocompleteResults = Collections.emptyList();

    /** Id yang terakhir diminta lewat loadItinerary (draft berganti id setelah tersimpan). */
    @Nullable
    private String requestedItineraryId;
    private boolean autoSaveInFlight = false;
    private boolean autoSavePending = false;
    private boolean startQueued = false;

    public PreviewViewModel(
            @NonNull AuthRepository authRepository,
            @NonNull ItineraryRepository itineraryRepository,
            @NonNull TomTomApiClient tomTomClient,
            @NonNull ItineraryScheduler scheduler,
            @NonNull AppExecutors executors
    ) {
        this.authRepository = authRepository;
        this.itineraryRepository = itineraryRepository;
        this.tomTomClient = tomTomClient;
        this.scheduler = scheduler;
        this.executors = executors;
    }

    @NonNull
    public LiveData<PreviewUiState> getUiState() {
        return uiState;
    }

    @NonNull
    public LiveData<OneTimeEvent<String>> getNavigateToAlbumEvent() {
        return navigateToAlbumEvent;
    }

    @NonNull
    public LiveData<OneTimeEvent<String>> getNavigateToActiveTripEvent() {
        return navigateToActiveTripEvent;
    }

    public void loadItinerary(@NonNull String itineraryId) {
        if (workingItinerary != null && (itineraryId.equals(workingItinerary.getId())
                || itineraryId.equals(requestedItineraryId))) {
            return;
        }
        requestedItineraryId = itineraryId;
        String uid = authRepository.getCurrentUserId();
        publishState(true, false, false, false, null);

        Itinerary draft = itineraryRepository.getDraftItinerary();
        if (draft != null && itineraryId.equals(draft.getId())) {
            workingItinerary = draft;
            timelineDay = 0;
            mapDay = 1;
            publishState(false, false, false, false, null);
            // Rencana baru dari chat langsung tersimpan; tidak perlu tombol "Simpan".
            autoSave();
            return;
        }

        if (uid == null) {
            publishState(false, false, false, false, "Sesi login berakhir. Silakan masuk kembali.");
            return;
        }

        itineraryRepository.getItineraryById(uid, itineraryId, new ResultCallback<>() {
            @Override
            public void onSuccess(@NonNull Itinerary item) {
                workingItinerary = item.copy();
                timelineDay = 0;
                mapDay = Math.min(item.getCurrentDayNumber(), item.getTotalDays());
                publishState(false, false, false, false, null);
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                Log.w(TAG, "Load itinerary failed: " + errorMessage);
                publishState(false, false, false, false, UserFacingErrors.fromRaw(errorMessage, "Itinerary gagal dimuat. Coba buka lagi."));
            }
        });
    }

    public void selectTimelineDay(int day) {
        this.timelineDay = day;
        publishState(false, false, false, false, null);
    }

    public void selectMapDay(int day) {
        this.mapDay = day;
        publishState(false, false, false, false, null);
    }

    public void updateTitle(@NonNull String newTitle) {
        if (workingItinerary == null || !isEditableInternal()) return;
        String clean = newTitle.trim();
        if (!clean.isEmpty()) {
            workingItinerary.setTitle(clean);
            publishState(false, false, false, false, null);
            autoSave();
        }
    }

    public void updateStopDetails(
            @NonNull String stopId,
            @NonNull String startTime,
            int durationMinutes,
            long estimatedCost,
            @NonNull String notes
    ) {
        if (workingItinerary == null || !isEditableInternal()) return;
        for (ItineraryStop stop : workingItinerary.getStops()) {
            if (stopId.equals(stop.getId())) {
                int safeDuration = Math.max(15, durationMinutes);
                int startMin = GeoGeometryUtils.parseTimeToMinutes(startTime);
                stop.setStartTime(GeoGeometryUtils.formatMinutesToTime(startMin));
                stop.setDurationMinutes(safeDuration);
                stop.setEndTime(GeoGeometryUtils.formatMinutesToTime(startMin + safeDuration));
                stop.setEstimatedCost(Math.max(0L, estimatedCost));
                stop.setNotes(notes.trim());
                break;
            }
        }
        recomputeCostTotal();
        publishState(false, false, false, false, null);
        autoSave();
    }

    public void moveStop(@NonNull String stopId, int direction) {
        if (workingItinerary == null || !isEditableInternal()) return;
        ItineraryStop target = findStop(stopId);
        if (target == null) return;
        int day = target.getDayNumber();

        List<ItineraryStop> dayStops = getOrderedDayStops(day);
        int idx = -1;
        for (int i = 0; i < dayStops.size(); i++) {
            if (stopId.equals(dayStops.get(i).getId())) {
                idx = i;
                break;
            }
        }
        int swapIdx = idx + direction;
        if (idx < 0 || swapIdx < 0 || swapIdx >= dayStops.size()) return;

        Collections.swap(dayStops, idx, swapIdx);
        for (int i = 0; i < dayStops.size(); i++) {
            dayStops.get(i).setOrder(i + 1);
        }
        recalculateAffectedDay(day);
    }

    public void deleteStop(@NonNull String stopId) {
        if (workingItinerary == null || !isEditableInternal()) return;
        ItineraryStop target = findStop(stopId);
        if (target == null) return;
        int day = target.getDayNumber();

        workingItinerary.getStops().removeIf(s -> stopId.equals(s.getId()));
        List<ItineraryStop> remaining = getOrderedDayStops(day);
        for (int i = 0; i < remaining.size(); i++) {
            remaining.get(i).setOrder(i + 1);
        }
        recalculateAffectedDay(day);
    }

    public void searchPlaces(@NonNull String query) {
        String trimmed = query.trim();
        if (trimmed.length() < 2) {
            autocompleteResults = Collections.emptyList();
            publishState(false, false, false, false, null);
            return;
        }
        publishState(false, false, false, true, null);
        Double biasLat = null;
        Double biasLng = null;
        if (workingItinerary != null) {
            for (ItineraryStop s : workingItinerary.getStops()) {
                if (s.isGeocodeVerified() && (s.getLat() != 0.0 || s.getLng() != 0.0)) {
                    biasLat = s.getLat();
                    biasLng = s.getLng();
                    break;
                }
            }
        }
        Double finalBiasLat = biasLat;
        Double finalBiasLng = biasLng;
        executors.io().execute(() -> {
            try {
                List<GeocodedPlace> places = tomTomClient.autocompletePlaces(trimmed, finalBiasLat, finalBiasLng);
                executors.runOnMain(() -> {
                    autocompleteResults = places;
                    publishState(false, false, false, false, null);
                });
            } catch (Exception e) {
                executors.runOnMain(() -> publishState(false, false, false, false, e.getLocalizedMessage()));
            }
        });
    }

    public void clearAutocomplete() {
        autocompleteResults = Collections.emptyList();
        publishState(false, false, false, false, null);
    }

    public void addPlaceAsStop(@NonNull GeocodedPlace place, int dayNumber) {
        if (workingItinerary == null || !isEditableInternal()) return;
        int safeDay = Math.max(1, Math.min(dayNumber, workingItinerary.getTotalDays()));
        List<ItineraryStop> dayStops = getOrderedDayStops(safeDay);

        int startMin = 9 * 60;
        if (!dayStops.isEmpty()) {
            ItineraryStop last = dayStops.get(dayStops.size() - 1);
            startMin = GeoGeometryUtils.parseTimeToMinutes(last.getEndTime()) + 15;
        }

        ItineraryStop stop = new ItineraryStop();
        stop.setId("stop_" + System.currentTimeMillis());
        stop.setDayNumber(safeDay);
        stop.setOrder(dayStops.size() + 1);
        stop.setName(place.getName());
        stop.setSearchQuery(place.getFormattedAddress());
        stop.setAddress(place.getFormattedAddress());
        stop.setCategory("Destinasi");
        stop.setLat(place.getLat());
        stop.setLng(place.getLng());
        stop.setGeocodeVerified(true);
        stop.setDurationMinutes(60);
        stop.setStartTime(GeoGeometryUtils.formatMinutesToTime(startMin));
        stop.setEndTime(GeoGeometryUtils.formatMinutesToTime(startMin + 60));
        stop.setStatus(StopStatus.UPCOMING);
        workingItinerary.getStops().add(stop);

        autocompleteResults = Collections.emptyList();
        recalculateAffectedDay(safeDay);
    }

    public void saveItinerary() {
        if (workingItinerary == null) return;
        String uid = authRepository.getCurrentUserId();
        if (uid == null) {
            publishState(false, false, false, false, "Kamu belum login.");
            return;
        }
        workingItinerary.setStatus(ItineraryStatus.SAVED);
        publishState(false, true, false, false, null);
        itineraryRepository.saveItinerary(uid, workingItinerary, new ResultCallback<>() {
            @Override
            public void onSuccess(@NonNull Itinerary saved) {
                workingItinerary = saved;
                publishState(false, false, false, false, null);
                navigateToAlbumEvent.setValue(new OneTimeEvent<>(saved.getId()));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                Log.w(TAG, "Save itinerary failed: " + errorMessage);
                publishState(false, false, false, false, UserFacingErrors.fromRaw(errorMessage, "Itinerary gagal disimpan. Coba lagi."));
            }
        });
    }

    public void startOrResumeTrip() {
        if (workingItinerary == null) return;
        if (autoSaveInFlight) {
            // Tunggu simpan otomatis selesai supaya draft tidak tersimpan dua kali dengan id berbeda.
            startQueued = true;
            publishState(false, true, false, false, null);
            return;
        }
        String uid = authRepository.getCurrentUserId();
        if (uid == null) {
            publishState(false, false, false, false, "Kamu belum login.");
            return;
        }

        if (!ItineraryStatus.IN_PROGRESS.equals(workingItinerary.getStatus())) {
            workingItinerary.setStatus(ItineraryStatus.IN_PROGRESS);
            workingItinerary.setCurrentDayNumber(1);
            workingItinerary.setCurrentStopIndex(0);
            // Activate first stop of day 1
            List<ItineraryStop> day1 = getOrderedDayStops(1);
            if (!day1.isEmpty()) {
                day1.get(0).setStatus(StopStatus.ACTIVE);
            }
        }

        publishState(false, true, false, false, null);
        itineraryRepository.saveItinerary(uid, workingItinerary, new ResultCallback<>() {
            @Override
            public void onSuccess(@NonNull Itinerary saved) {
                workingItinerary = saved;
                publishState(false, false, false, false, null);
                navigateToActiveTripEvent.setValue(new OneTimeEvent<>(saved.getId()));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                Log.w(TAG, "Start trip failed: " + errorMessage);
                publishState(false, false, false, false, UserFacingErrors.fromRaw(errorMessage, "Perjalanan gagal dimulai. Coba lagi."));
            }
        });
    }

    public void clearError() {
        publishState(false, false, false, false, null);
    }

    private void recalculateAffectedDay(int dayNumber) {
        if (workingItinerary == null) return;
        publishState(false, false, true, false, null);
        scheduler.recalculateRouteForDay(workingItinerary, dayNumber, new ResultCallback<>() {
            @Override
            public void onSuccess(@NonNull Itinerary updated) {
                if (workingItinerary == null) {
                    workingItinerary = updated;
                } else {
                    workingItinerary.setDayRoutes(updated.getDayRoutes());
                    workingItinerary.setTotalDistanceMeters(updated.getTotalDistanceMeters());
                    workingItinerary.setTotalDurationSeconds(updated.getTotalDurationSeconds());
                    for (ItineraryStop updStop : updated.getStops()) {
                        if (updStop.getDayNumber() != dayNumber) continue;
                        ItineraryStop localStop = findStop(updStop.getId());
                        if (localStop != null) {
                            localStop.setOrder(updStop.getOrder());
                            localStop.setTravelDistanceFromPrevM(updStop.getTravelDistanceFromPrevM());
                            localStop.setTravelDurationFromPrevMin(updStop.getTravelDurationFromPrevMin());
                            localStop.setStartTime(updStop.getStartTime());
                            localStop.setEndTime(updStop.getEndTime());
                        }
                    }
                }
                publishState(false, false, false, false, null);
                autoSave();
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                Log.w(TAG, "Route recalculation failed: " + errorMessage);
                publishState(false, false, false, false, UserFacingErrors.forMapService(errorMessage, "Rute belum bisa dihitung ulang. Coba lagi."));
            }
        });
    }

    /**
     * Simpan diam-diam (tanpa pindah layar) setiap kali rencana yang masih bisa diedit berubah.
     * Hanya satu penyimpanan berjalan; perubahan selama menyimpan disusulkan sekali lagi.
     */
    private void autoSave() {
        if (workingItinerary == null || !isEditableInternal()) return;
        String uid = authRepository.getCurrentUserId();
        if (uid == null) return;
        if (autoSaveInFlight) {
            autoSavePending = true;
            return;
        }
        autoSaveInFlight = true;
        Itinerary snapshot = workingItinerary.copy();
        snapshot.setStatus(ItineraryStatus.SAVED);
        itineraryRepository.saveItinerary(uid, snapshot, new ResultCallback<>() {
            @Override
            public void onSuccess(@NonNull Itinerary saved) {
                autoSaveInFlight = false;
                if (workingItinerary != null) {
                    // Hanya identitas yang diambil; isi rencana mungkin sudah diedit lagi.
                    workingItinerary.setId(saved.getId());
                    workingItinerary.setUserId(saved.getUserId());
                    workingItinerary.setCreatedAt(saved.getCreatedAt());
                    workingItinerary.setUpdatedAt(saved.getUpdatedAt());
                }
                afterAutoSave();
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                autoSaveInFlight = false;
                Log.w(TAG, "Auto-save failed: " + errorMessage);
                if (!startQueued) {
                    publishState(false, false, false, false,
                            UserFacingErrors.fromRaw(errorMessage, "Rencana belum tersimpan. Periksa koneksi internet."));
                }
                afterAutoSave();
            }
        });
    }

    private void afterAutoSave() {
        if (startQueued) {
            startQueued = false;
            autoSavePending = false;
            startOrResumeTrip();
        } else if (autoSavePending) {
            autoSavePending = false;
            autoSave();
        }
    }

    @Nullable
    private ItineraryStop findStop(@NonNull String stopId) {
        if (workingItinerary == null) return null;
        for (ItineraryStop s : workingItinerary.getStops()) {
            if (stopId.equals(s.getId())) return s;
        }
        return null;
    }

    @NonNull
    private List<ItineraryStop> getOrderedDayStops(int day) {
        List<ItineraryStop> result = new ArrayList<>();
        if (workingItinerary == null) return result;
        for (ItineraryStop s : workingItinerary.getStops()) {
            if (s.getDayNumber() == day) {
                result.add(s);
            }
        }
        result.sort(Comparator.comparingInt(ItineraryStop::getOrder));
        return result;
    }

    private void recomputeCostTotal() {
        if (workingItinerary == null) return;
        long sum = 0L;
        for (ItineraryStop s : workingItinerary.getStops()) {
            sum += s.getEstimatedCost();
        }
        workingItinerary.setTotalEstimatedBudget(sum);
    }

    private boolean isEditableInternal() {
        if (workingItinerary == null) return false;
        String status = workingItinerary.getStatus();
        return ItineraryStatus.SAVED.equals(status) || workingItinerary.getId().startsWith("draft_");
    }

    private void publishState(
            boolean isLoading,
            boolean isSaving,
            boolean isRecalculatingRoute,
            boolean isSearchingPlaces,
            @Nullable String error
    ) {
        uiState.setValue(new PreviewUiState(
                workingItinerary != null ? workingItinerary.copy() : null,
                isLoading,
                isSaving,
                isRecalculatingRoute,
                isEditableInternal(),
                timelineDay,
                mapDay,
                autocompleteResults,
                isSearchingPlaces,
                error
        ));
    }
}
