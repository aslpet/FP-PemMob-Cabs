package com.example.fp_cabs.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.fp_cabs.data.local.LocalPhotoStorage;
import com.example.fp_cabs.data.local.TripPhotoDao;
import com.example.fp_cabs.data.local.TripPhotoEntity;
import com.example.fp_cabs.util.AppExecutors;
import com.example.fp_cabs.util.ResultCallback;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Coordinates Room photo metadata, private JPEG files, and Firestore photoCount sync.
 */
public final class PhotoRepository {
    private final TripPhotoDao photoDao;
    private final LocalPhotoStorage photoStorage;
    private final ItineraryRepository itineraryRepository;
    private final AppExecutors executors;

    public PhotoRepository(
            @NonNull TripPhotoDao photoDao,
            @NonNull LocalPhotoStorage photoStorage,
            @NonNull ItineraryRepository itineraryRepository,
            @NonNull AppExecutors executors
    ) {
        this.photoDao = photoDao;
        this.photoStorage = photoStorage;
        this.itineraryRepository = itineraryRepository;
        this.executors = executors;
    }

    @NonNull
    public File createOutputPhotoFile(@NonNull String uid, @NonNull String itineraryId) {
        return photoStorage.createOutputPhotoFile(uid, itineraryId);
    }

    @NonNull
    public LiveData<List<TripPhotoEntity>> observePhotosByItinerary(
            @NonNull String uid,
            @NonNull String itineraryId
    ) {
        return photoDao.observePhotosByItinerary(uid, itineraryId);
    }

    @NonNull
    public LiveData<List<TripPhotoEntity>> observePhotosByStop(
            @NonNull String uid,
            @NonNull String itineraryId,
            @NonNull String stopId
    ) {
        return photoDao.observePhotosByStop(uid, itineraryId, stopId);
    }

    @Nullable
    public String getFirstExistingPhotoPathSync(@NonNull String uid, @NonNull String itineraryId) {
        String path = photoDao.getFirstPhotoPathSync(uid, itineraryId);
        if (path != null && photoStorage.fileExists(path)) {
            return path;
        }
        return null;
    }

    /**
     * Foto pratinjau satu perjalanan untuk Album: urut hari lalu waktu, hanya file yang masih ada,
     * paling banyak {@code limit}. Dipanggil dari thread IO.
     */
    @NonNull
    public List<TripPhotoEntity> getPreviewPhotosSync(
            @NonNull String uid,
            @NonNull String itineraryId,
            int limit
    ) {
        List<TripPhotoEntity> result = new ArrayList<>();
        for (TripPhotoEntity photo : photoDao.getPhotosByItinerarySync(uid, itineraryId)) {
            if (result.size() >= limit) break;
            if (photoStorage.fileExists(photo.filePath)) {
                result.add(photo);
            }
        }
        return result;
    }

    public boolean fileExists(@NonNull String filePath) {
        return photoStorage.fileExists(filePath);
    }

    /** Menghitung jumlah foto lokal yang filenya masih ada di perangkat. Dipanggil dari thread IO. */
    public int getPhotoCountSync(@NonNull String uid, @NonNull String itineraryId) {
        int count = 0;
        for (TripPhotoEntity photo : photoDao.getPhotosByItinerarySync(uid, itineraryId)) {
            if (photoStorage.fileExists(photo.filePath)) {
                count++;
            }
        }
        return count;
    }

    public void saveCapturedPhoto(
            @NonNull String uid,
            @NonNull String itineraryId,
            int dayNumber,
            @Nullable String stopId,
            @NonNull String stopName,
            @NonNull String filePath,
            double lat,
            double lng,
            @NonNull ResultCallback<TripPhotoEntity> callback
    ) {
        executors.io().execute(() -> {
            try {
                TripPhotoEntity entity = new TripPhotoEntity();
                entity.uid = uid;
                entity.itineraryId = itineraryId;
                entity.dayNumber = dayNumber;
                entity.stopId = stopId;
                entity.stopName = stopName;
                entity.filePath = filePath;
                entity.lat = lat;
                entity.lng = lng;
                entity.takenAt = System.currentTimeMillis();
                entity.id = photoDao.insertPhoto(entity);

                itineraryRepository.incrementPhotoCount(uid, itineraryId, 1);
                executors.runOnMain(() -> callback.onSuccess(entity));
            } catch (Exception e) {
                executors.runOnMain(() -> callback.onError(
                        e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Gagal menyimpan foto."
                ));
            }
        });
    }

    public void deleteSinglePhoto(
            @NonNull TripPhotoEntity photo,
            @NonNull ResultCallback<Void> callback
    ) {
        executors.io().execute(() -> {
            try {
                photoDao.deletePhotoById(photo.id);
                photoStorage.deleteFile(photo.filePath);
                itineraryRepository.incrementPhotoCount(photo.uid, photo.itineraryId, -1);
                executors.runOnMain(() -> callback.onSuccess(null));
            } catch (Exception e) {
                executors.runOnMain(() -> callback.onError(
                        e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Gagal menghapus foto."
                ));
            }
        });
    }

    public void deletePhotosForItinerary(@NonNull String uid, @NonNull String itineraryId) {
        executors.io().execute(() -> {
            photoDao.deletePhotosByItinerary(uid, itineraryId);
            photoStorage.deleteItineraryFolder(uid, itineraryId);
        });
    }
}
