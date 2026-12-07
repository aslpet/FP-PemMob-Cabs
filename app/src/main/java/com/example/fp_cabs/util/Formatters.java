package com.example.fp_cabs.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Format angka untuk ditampilkan ke pengguna dengan gaya Indonesia:
 * titik sebagai pemisah ribuan dan koma sebagai pemisah desimal ("Rp60.000", "3,4 km").
 */
public final class Formatters {
    private static final DecimalFormatSymbols ID_SYMBOLS = buildSymbols();

    private Formatters() {
    }

    /** 60000 → "Rp60.000". */
    @NonNull
    public static String rupiah(long amount) {
        DecimalFormat format = new DecimalFormat("#,##0", ID_SYMBOLS);
        String sign = amount < 0 ? "-" : "";
        return sign + "Rp" + format.format(Math.abs(amount));
    }

    /** 850 → "850 m", 3400 → "3,4 km", 152000 → "152 km". */
    @NonNull
    public static String distance(double meters) {
        if (meters < 0) {
            meters = 0;
        }
        if (meters < 1000) {
            return Math.round(meters) + " m";
        }
        double km = meters / 1000.0;
        if (km >= 100) {
            return new DecimalFormat("#,##0", ID_SYMBOLS).format(Math.round(km)) + " km";
        }
        return new DecimalFormat("0.0", ID_SYMBOLS).format(km) + " km";
    }

    /** 45 → "45 mnt", 60 → "1 jam", 80 → "1 jam 20 mnt". */
    @NonNull
    public static String duration(int minutes) {
        if (minutes < 60) {
            return Math.max(0, minutes) + " mnt";
        }
        int hours = minutes / 60;
        int rest = minutes % 60;
        return rest == 0 ? hours + " jam" : hours + " jam " + rest + " mnt";
    }

    /** Kode transportMode dari itinerary ("motorcycle") → label untuk pengguna ("Motor"). */
    @NonNull
    public static String transportMode(@Nullable String mode) {
        if (mode == null) {
            return "";
        }
        switch (mode.trim().toLowerCase(Locale.ROOT)) {
            case "drive":
            case "car":
                return "Mobil";
            case "motorcycle":
                return "Motor";
            case "walk":
                return "Jalan kaki";
            case "bicycle":
                return "Sepeda";
            case "transit":
                return "Transportasi umum";
            default:
                return mode;
        }
    }

    @NonNull
    private static DecimalFormatSymbols buildSymbols() {
        // Diset manual (bukan dari Locale) supaya hasilnya sama di semua perangkat dan di unit test JVM.
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        return symbols;
    }
}
