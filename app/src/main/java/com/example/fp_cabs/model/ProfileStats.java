package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Ringkasan perjalanan pengguna untuk halaman Profil. Dihitung dari daftar itinerary,
 * jadi tidak disimpan terpisah di Firestore.
 */
public final class ProfileStats {
    public static final ProfileStats EMPTY = new ProfileStats(0, 0, 0, 0);

    private final int savedCount;
    private final int finishedCount;
    private final int citiesVisited;
    private final int photoCount;

    public ProfileStats(int savedCount, int finishedCount, int citiesVisited, int photoCount) {
        this.savedCount = savedCount;
        this.finishedCount = finishedCount;
        this.citiesVisited = citiesVisited;
        this.photoCount = photoCount;
    }

    /**
     * Kota dan foto hanya dihitung dari perjalanan yang sudah selesai. Nama kota dibandingkan
     * tanpa membedakan huruf besar/kecil ("Surabaya" dan "surabaya" dihitung satu).
     */
    @NonNull
    public static ProfileStats from(@Nullable List<Itinerary> itineraries) {
        if (itineraries == null || itineraries.isEmpty()) {
            return EMPTY;
        }
        int saved = 0;
        int finished = 0;
        int photos = 0;
        Set<String> cities = new HashSet<>();
        for (Itinerary item : itineraries) {
            if (ItineraryStatus.FINISHED.equals(item.getStatus())) {
                finished++;
                photos += Math.max(0, item.getPhotoCount());
                String city = item.getCity();
                if (city != null && !city.trim().isEmpty()) {
                    cities.add(city.trim().toLowerCase(Locale.ROOT));
                }
            } else {
                saved++;
            }
        }
        return new ProfileStats(saved, finished, cities.size(), photos);
    }

    public int getSavedCount() {
        return savedCount;
    }

    public int getFinishedCount() {
        return finishedCount;
    }

    public int getCitiesVisited() {
        return citiesVisited;
    }

    public int getPhotoCount() {
        return photoCount;
    }
}
