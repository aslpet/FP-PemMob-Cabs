package com.example.fp_cabs.viewmodel;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.example.fp_cabs.data.local.TraveledDistanceStore;
import com.example.fp_cabs.data.local.TripPhotoEntity;
import com.example.fp_cabs.data.repository.AuthRepository;
import com.example.fp_cabs.data.repository.ItineraryRepository;
import com.example.fp_cabs.data.repository.PhotoRepository;
import com.example.fp_cabs.model.AlbumUiState;
import com.example.fp_cabs.model.Itinerary;
import com.example.fp_cabs.model.ItineraryStatus;
import com.example.fp_cabs.util.AppExecutors;
import com.example.fp_cabs.util.ResultCallback;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Java ViewModel managing Album (Saved & Finished) and Trip Recap details + local photo gallery.
 */
public final class AlbumViewModel extends ViewModel {
    private final AuthRepository authRepository;
    private final ItineraryRepository itineraryRepository;
    private final PhotoRepository photoRepository;
    private final AppExecutors executors;
    private final TraveledDistanceStore traveledStore;

    private final MutableLiveData<AlbumUiState> uiState = new MutableLiveData<>(
            new AlbumUiState(
                    Collections.emptyList(),
                    Collections.emptyList(),
                    Collections.emptyMap(),
                    // Dianggap memuat sampai Firestore mengirim daftar pertama, supaya Album tidak
                    // sempat menampilkan "Belum ada perjalanan" sebelum datanya datang.
                    true,
                    null,
                    null,
                    Collections.emptyList(),
                    0
            )
    );

    private List<Itinerary> savedList = new ArrayList<>();
    private List<Itinerary> finishedList = new ArrayList<>();
    /** Jumlah foto pratinjau per perjalanan di carousel Album. */
    private static final int PREVIEW_PHOTO_LIMIT = 8;

    private Map<String, List<TripPhotoEntity>> previewPhotos = new HashMap<>();
    @Nullable
    private Itinerary recapItinerary;
    private List<TripPhotoEntity> recapPhotos = new ArrayList<>();
    private int recapDayFilter = 0;

    @Nullable
    private LiveData<List<Itinerary>> itinerariesSource;
    @Nullable
    private LiveData<List<TripPhotoEntity>> recapPhotosSource;

    private final Observer<List<Itinerary>> itinerariesObserver = this::onItinerariesChanged;
    private final Observer<List<TripPhotoEntity>> recapPhotosObserver = this::onRecapPhotosChanged;

    public AlbumViewModel(
            @NonNull AuthRepository authRepository,
            @NonNull ItineraryRepository itineraryRepository,
            @NonNull PhotoRepository photoRepository,
            @NonNull AppExecutors executors,
            @NonNull TraveledDistanceStore traveledStore
    ) {
        this.traveledStore = traveledStore;
        this.authRepository = authRepository;
        this.itineraryRepository = itineraryRepository;
        this.photoRepository = photoRepository;
        this.executors = executors;
        refreshObservation();
    }

    @NonNull
    public LiveData<AlbumUiState> getUiState() {
        return uiState;
    }

    public void refreshObservation() {
        String uid = authRepository.getCurrentUserId();
        if (itinerariesSource != null) {
            itinerariesSource.removeObserver(itinerariesObserver);
        }
        itinerariesSource = itineraryRepository.observeItineraries(uid);
        itinerariesSource.observeForever(itinerariesObserver);
    }

    private void onItinerariesChanged(@Nullable List<Itinerary> all) {
        List<Itinerary> inProgress = new ArrayList<>();
        List<Itinerary> saved = new ArrayList<>();
        List<Itinerary> finished = new ArrayList<>();

        if (all != null) {
            for (Itinerary item : all) {
                String status = item.getStatus();
                if (ItineraryStatus.IN_PROGRESS.equals(status)) {
                    inProgress.add(item);
                } else if (ItineraryStatus.FINISHED.equals(status)) {
                    finished.add(item);
                } else {
                    saved.add(item);
                }
            }
        }

        List<Itinerary> combinedSaved = new ArrayList<>(inProgress.size() + saved.size());
        combinedSaved.addAll(inProgress);
        combinedSaved.addAll(saved);

        savedList = combinedSaved;
        finishedList = finished;
        publishState(false, null);

        String uid = authRepository.getCurrentUserId();
        if (uid != null && !finished.isEmpty()) {
            executors.io().execute(() -> {
                Map<String, List<TripPhotoEntity>> newPreviews = new HashMap<>();
                for (Itinerary fin : finished) {
                    List<TripPhotoEntity> photos =
                            photoRepository.getPreviewPhotosSync(uid, fin.getId(), PREVIEW_PHOTO_LIMIT);
                    if (!photos.isEmpty()) {
                        newPreviews.put(fin.getId(), photos);
                    }
                }
                executors.runOnMain(() -> {
                    previewPhotos = newPreviews;
                    publishState(false, null);
                });
            });
        }
    }

    public void loadRecap(@NonNull String itineraryId) {
        String uid = authRepository.getCurrentUserId();
        if (uid == null) {
            publishState(false, "Sesi login berakhir.");
            return;
        }
        recapDayFilter = 0;
        publishState(true, null);

        if (recapPhotosSource != null) {
            recapPhotosSource.removeObserver(recapPhotosObserver);
        }
        recapPhotosSource = photoRepository.observePhotosByItinerary(uid, itineraryId);
        recapPhotosSource.observeForever(recapPhotosObserver);

        itineraryRepository.getItineraryById(uid, itineraryId, new ResultCallback<>() {
            @Override
            public void onSuccess(@NonNull Itinerary item) {
                recapItinerary = item;
                publishState(false, null);
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                publishState(false, errorMessage);
            }
        });
    }

    public void selectRecapDay(int day) {
        recapDayFilter = day;
        publishState(false, null);
    }

    public void deleteItinerary(@NonNull String itineraryId) {
        String uid = authRepository.getCurrentUserId();
        if (uid == null) return;
        itineraryRepository.deleteItinerary(uid, itineraryId, new ResultCallback<>() {
            @Override
            public void onSuccess(@NonNull Void unused) {
                photoRepository.deletePhotosForItinerary(uid, itineraryId);
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                publishState(false, errorMessage);
            }
        });
    }

    public void deleteLocalPhoto(@NonNull TripPhotoEntity photo) {
        photoRepository.deleteSinglePhoto(photo, new ResultCallback<>() {
            @Override
            public void onSuccess(@NonNull Void unused) {
                // LiveData from Room updates recapPhotos automatically
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                publishState(false, errorMessage);
            }
        });
    }

    private void onRecapPhotosChanged(@Nullable List<TripPhotoEntity> entities) {
        List<TripPhotoEntity> existing = new ArrayList<>();
        if (entities != null) {
            for (TripPhotoEntity e : entities) {
                if (photoRepository.fileExists(e.filePath)) {
                    existing.add(e);
                }
            }
        }
        recapPhotos = existing;
        publishState(false, null);
    }

    private void publishState(boolean loading, @Nullable String error) {
        uiState.setValue(new AlbumUiState(
                new ArrayList<>(savedList),
                new ArrayList<>(finishedList),
                new HashMap<>(previewPhotos),
                loading,
                error,
                recapItinerary != null ? recapItinerary.copy() : null,
                new ArrayList<>(recapPhotos),
                recapDayFilter,
                recapItinerary != null ? traveledStore.getTotalMeters(recapItinerary.getId()) : 0
        ));
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        if (itinerariesSource != null) {
            itinerariesSource.removeObserver(itinerariesObserver);
        }
        if (recapPhotosSource != null) {
            recapPhotosSource.removeObserver(recapPhotosObserver);
        }
    }
}
