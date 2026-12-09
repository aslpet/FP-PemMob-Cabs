package com.example.fp_cabs.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Arrays;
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

    /** Untuk ruang sempit: 285000 → "Rp285.000", 1400000 → "Rp1,4 jt", 12500000 → "Rp12,5 jt". */
    @NonNull
    public static String rupiahCompact(long amount) {
        if (Math.abs(amount) < 1_000_000) return rupiah(amount);
        DecimalFormat format = new DecimalFormat("0.#", ID_SYMBOLS);
        String sign = amount < 0 ? "-" : "";
        return sign + "Rp" + format.format(Math.abs(amount) / 1_000_000.0) + " jt";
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

    private static final String[] MONTHS = {
            "Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    };

    /**
     * Rentang tanggal ISO ("2026-12-12") → "12 Des 2026", "12–14 Des 2026", "30 Nov – 2 Des 2026".
     * Mengembalikan "" kalau tanggal mulai tidak valid.
     */
    @NonNull
    public static String dateRange(@Nullable String startIso, @Nullable String endIso) {
        int[] start = parseIsoDate(startIso);
        if (start == null) {
            return "";
        }
        int[] end = parseIsoDate(endIso);
        if (end == null || Arrays.equals(start, end)) {
            return start[2] + " " + MONTHS[start[1] - 1] + " " + start[0];
        }
        if (start[0] == end[0] && start[1] == end[1]) {
            return start[2] + "–" + end[2] + " " + MONTHS[end[1] - 1] + " " + end[0];
        }
        if (start[0] == end[0]) {
            return start[2] + " " + MONTHS[start[1] - 1] + " – " + end[2] + " " + MONTHS[end[1] - 1] + " " + end[0];
        }
        return start[2] + " " + MONTHS[start[1] - 1] + " " + start[0]
                + " – " + end[2] + " " + MONTHS[end[1] - 1] + " " + end[0];
    }

    /** "2026-12-12" → {2026, 12, 12}; null kalau formatnya tidak sesuai. */
    @Nullable
    private static int[] parseIsoDate(@Nullable String iso) {
        if (iso == null) {
            return null;
        }
        String[] parts = iso.trim().split("-");
        if (parts.length != 3) {
            return null;
        }
        try {
            int year = Integer.parseInt(parts[0]);
            int month = Integer.parseInt(parts[1]);
            int day = Integer.parseInt(parts[2]);
            if (month < 1 || month > 12 || day < 1 || day > 31) {
                return null;
            }
            return new int[]{year, month, day};
        } catch (NumberFormatException e) {
            return null;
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
