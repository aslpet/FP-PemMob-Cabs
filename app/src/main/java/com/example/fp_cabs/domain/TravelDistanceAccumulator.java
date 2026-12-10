package com.example.fp_cabs.domain;

/**
 * Menjumlahkan jarak yang benar-benar ditempuh dari titik-titik GPS, sambil menyaring derau.
 *
 * <ul>
 *   <li>Titik dengan akurasi lebih buruk dari {@link #MAX_ACCURACY_M} diabaikan.</li>
 *   <li>Pergeseran kecil (di bawah {@link #MIN_STEP_M} atau setengah akurasi) tidak dihitung, tapi
 *       titik acuannya tidak dipindah, jadi gerakan pelan tetap terhitung setelah cukup jauh.</li>
 *   <li>Lompatan yang mustahil (lebih cepat dari {@link #MAX_SPEED_MPS}) tidak dihitung; titik acuan
 *       dipindah ke posisi baru supaya penghitungan berlanjut dari sana.</li>
 * </ul>
 */
public final class TravelDistanceAccumulator {
    static final float MAX_ACCURACY_M = 35f;
    static final double MIN_STEP_M = 8.0;
    /** ±200 km/jam: di atas ini pasti lompatan GPS, bukan perjalanan. */
    static final double MAX_SPEED_MPS = 55.0;

    private boolean hasAnchor = false;
    private double anchorLat;
    private double anchorLng;
    private long anchorTimeMs;

    /**
     * @param accuracyM akurasi horizontal dalam meter; nilai negatif = tidak diketahui
     * @return jarak (meter) yang ditambahkan dari titik ini; 0 kalau diabaikan
     */
    public double accept(double lat, double lng, float accuracyM, long timeMs) {
        if (accuracyM > MAX_ACCURACY_M) return 0;
        if (!hasAnchor) {
            setAnchor(lat, lng, timeMs);
            return 0;
        }
        double d = GeoGeometryUtils.haversineDistanceMeters(anchorLat, anchorLng, lat, lng);
        if (d < Math.max(MIN_STEP_M, Math.max(0f, accuracyM) * 0.85)) return 0;

        double seconds = (timeMs - anchorTimeMs) / 1000.0;
        if (seconds > 0 && d / seconds > MAX_SPEED_MPS) {
            setAnchor(lat, lng, timeMs);
            return 0;
        }
        setAnchor(lat, lng, timeMs);
        return d;
    }

    /** Mulai dari awal, mis. setelah pindah hari atau setelah GPS lama terputus. */
    public void reset() {
        hasAnchor = false;
    }

    private void setAnchor(double lat, double lng, long timeMs) {
        hasAnchor = true;
        anchorLat = lat;
        anchorLng = lng;
        anchorTimeMs = timeMs;
    }
}
