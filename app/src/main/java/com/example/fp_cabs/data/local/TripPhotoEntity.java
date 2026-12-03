package com.example.fp_cabs.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Room entity storing metadata for locally captured trip recap photos.
 */
@Entity(
        tableName = "trip_photos",
        indices = {@Index("uid"), @Index("itineraryId")}
)
public class TripPhotoEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String uid = "";

    @NonNull
    public String itineraryId = "";

    public int dayNumber;

    @Nullable
    public String stopId;

    @NonNull
    public String stopName = "";

    @NonNull
    public String filePath = "";

    public double lat;
    public double lng;
    public long takenAt;
}
