package com.example.fp_cabs.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * Menyusun nama tempat yang ramah dibaca dari hasil reverse geocoding
 * ("Gubeng, Surabaya"), dengan cadangan berupa koordinat.
 */
public final class PlaceLabels {

    /** Hasil penamaan lokasi: label lengkap dan nama kota (bisa null kalau tidak diketahui). */
    public static final class Place {
        @NonNull
        public final String label;
        @Nullable
        public final String city;

        public Place(@NonNull String label, @Nullable String city) {
            this.label = label;
            this.city = city;
        }
    }

    private PlaceLabels() {
    }

    /**
     * Bagian dari android.location.Address → Place. Kecamatan/kelurahan (subLocality) di depan,
     * lalu kota. "Kota Surabaya" disingkat jadi "Surabaya". Kalau semua kosong, pakai koordinat.
     */
    @NonNull
    public static Place fromParts(
            @Nullable String subLocality,
            @Nullable String locality,
            @Nullable String subAdminArea,
            @Nullable String adminArea,
            double lat,
            double lng
    ) {
        String city = firstNonBlank(stripRegionPrefix(locality), stripRegionPrefix(subAdminArea), adminArea);
        String area = clean(subLocality);
        if (area != null && city != null && area.equalsIgnoreCase(city)) {
            area = null;
        }
        if (city == null && area == null) {
            return new Place(coordinates(lat, lng), null);
        }
        String label = area == null ? city : (city == null ? area : area + ", " + city);
        return new Place(label, city);
    }

    /** -7.265, 112.752 → "-7.26500, 112.75200". */
    @NonNull
    public static String coordinates(double lat, double lng) {
        return String.format(Locale.US, "%.5f, %.5f", lat, lng);
    }

    @Nullable
    private static String stripRegionPrefix(@Nullable String value) {
        String v = clean(value);
        if (v == null) {
            return null;
        }
        String lower = v.toLowerCase(Locale.ROOT);
        if (lower.startsWith("kota ")) {
            return clean(v.substring(5));
        }
        if (lower.startsWith("kabupaten ")) {
            return clean(v.substring(10));
        }
        return v;
    }

    @Nullable
    private static String firstNonBlank(@Nullable String... values) {
        for (String v : values) {
            String c = clean(v);
            if (c != null) {
                return c;
            }
        }
        return null;
    }

    @Nullable
    private static String clean(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String t = value.trim();
        return t.isEmpty() ? null : t;
    }
}
