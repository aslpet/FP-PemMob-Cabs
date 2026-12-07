package com.example.fp_cabs.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * Mengubah pesan error teknis (HTTP status, exception jaringan) menjadi kalimat
 * yang bisa dipahami pengguna. Pesan aslinya tetap perlu di-log oleh pemanggil
 * untuk keperluan debugging.
 */
public final class UserFacingErrors {
    public static final String AI_BUSY =
            "AI sedang sibuk karena banyak pengguna. Coba lagi dalam beberapa saat.";
    public static final String NO_CONNECTION =
            "Tidak bisa terhubung ke server Cabs. Periksa koneksi internetmu, lalu coba lagi.";
    public static final String TIMEOUT =
            "Server terlalu lama merespons. Coba lagi.";
    public static final String SESSION_EXPIRED =
            "Sesi login kamu berakhir. Keluar lalu masuk lagi untuk melanjutkan.";
    public static final String SERVER_NOT_READY =
            "Server Cabs belum siap. Tutup aplikasi lalu buka lagi.";

    private UserFacingErrors() {
    }

    /**
     * @param raw      pesan error asli, boleh null
     * @param fallback pesan yang dipakai jika error tidak dikenali
     */
    @NonNull
    public static String fromRaw(@Nullable String raw, @NonNull String fallback) {
        if (raw == null || raw.trim().isEmpty()) {
            return fallback;
        }
        String text = raw.toLowerCase(Locale.ROOT);

        // Urutan penting: "failed to connect ... after 20000ms" adalah masalah koneksi, bukan timeout server.
        if (containsAny(text,
                "failed to connect",
                "unable to resolve host",
                "unknownhost",
                "no address associated",
                "network is unreachable",
                "connection refused",
                "connection reset",
                "software caused connection abort")) {
            return NO_CONNECTION;
        }
        if (containsAny(text,
                "http 503",
                "http 429",
                "high demand",
                "overloaded",
                "resource_exhausted",
                "resource exhausted")) {
            return AI_BUSY;
        }
        if (containsAny(text, "timeout", "timed out")) {
            return TIMEOUT;
        }
        if (containsAny(text, "http 401", "http 403", "sesi login")) {
            return SESSION_EXPIRED;
        }
        if (text.contains("proxy_base_url")) {
            return SERVER_NOT_READY;
        }
        return fallback;
    }

    private static boolean containsAny(@NonNull String text, @NonNull String... needles) {
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }
        return false;
    }
}
