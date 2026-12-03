package com.example.fp_cabs.data.local;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

/**
 * Room DAO for querying and mutating local trip recap photo records.
 */
@Dao
public interface TripPhotoDao {
    @Query("SELECT * FROM trip_photos WHERE uid = :uid AND itineraryId = :itineraryId ORDER BY dayNumber ASC, takenAt ASC")
    LiveData<List<TripPhotoEntity>> observePhotosByItinerary(@NonNull String uid, @NonNull String itineraryId);

    @Query("SELECT * FROM trip_photos WHERE uid = :uid AND itineraryId = :itineraryId AND stopId = :stopId ORDER BY takenAt ASC")
    LiveData<List<TripPhotoEntity>> observePhotosByStop(@NonNull String uid, @NonNull String itineraryId, @NonNull String stopId);

    @Query("SELECT * FROM trip_photos WHERE uid = :uid AND itineraryId = :itineraryId ORDER BY dayNumber ASC, takenAt ASC")
    List<TripPhotoEntity> getPhotosByItinerarySync(@NonNull String uid, @NonNull String itineraryId);

    @Query("SELECT filePath FROM trip_photos WHERE uid = :uid AND itineraryId = :itineraryId ORDER BY takenAt ASC LIMIT 1")
    String getFirstPhotoPathSync(@NonNull String uid, @NonNull String itineraryId);

    @Query("SELECT COUNT(*) FROM trip_photos WHERE uid = :uid AND itineraryId = :itineraryId")
    int countPhotosByItinerarySync(@NonNull String uid, @NonNull String itineraryId);

    @Insert
    long insertPhoto(@NonNull TripPhotoEntity photo);

    @Query("DELETE FROM trip_photos WHERE id = :id")
    void deletePhotoById(long id);

    @Query("DELETE FROM trip_photos WHERE uid = :uid AND itineraryId = :itineraryId")
    void deletePhotosByItinerary(@NonNull String uid, @NonNull String itineraryId);
}
