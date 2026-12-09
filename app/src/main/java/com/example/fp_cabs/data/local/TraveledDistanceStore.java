package com.example.fp_cabs.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/**
 * Jarak yang benar-benar ditempuh selama perjalanan, per itinerary dan per hari.
 *
 * <p>Disimpan lokal di HP (bukan di Firestore), sama seperti foto: perjalanan dilakukan di satu HP,
 * dan menambah field ke dokumen Itinerary mewajibkan rules Firestore baru di-deploy lebih dulu.
 */
public final class TraveledDistanceStore {
    private static final String PREFS = "cabs_traveled_distance";
    private final SharedPreferences prefs;

    public TraveledDistanceStore(@NonNull Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void add(@NonNull String itineraryId, int dayNumber, double meters) {
        if (meters <= 0 || itineraryId.isEmpty()) return;
        prefs.edit()
                .putFloat(totalKey(itineraryId), (float) (getTotalMeters(itineraryId) + meters))
                .putFloat(dayKey(itineraryId, dayNumber), (float) (getDayMeters(itineraryId, dayNumber) + meters))
                .apply();
    }

    public double getTotalMeters(@NonNull String itineraryId) {
        return prefs.getFloat(totalKey(itineraryId), 0f);
    }

    public double getDayMeters(@NonNull String itineraryId, int dayNumber) {
        return prefs.getFloat(dayKey(itineraryId, dayNumber), 0f);
    }

    private static String totalKey(String id) {
        return "total_" + id;
    }

    private static String dayKey(String id, int day) {
        return "day_" + id + "_" + day;
    }
}
