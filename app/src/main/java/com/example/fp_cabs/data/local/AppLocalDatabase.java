package com.example.fp_cabs.data.local;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

/**
 * Singleton Room database for local trip photo metadata.
 */
@Database(entities = {TripPhotoEntity.class}, version = 1, exportSchema = false)
public abstract class AppLocalDatabase extends RoomDatabase {
    private static volatile AppLocalDatabase instance;

    @NonNull
    public abstract TripPhotoDao tripPhotoDao();

    @NonNull
    public static AppLocalDatabase getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (AppLocalDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                            context.getApplicationContext(),
                            AppLocalDatabase.class,
                            "cabs_local.db"
                    ).build();
                }
            }
        }
        return instance;
    }
}
