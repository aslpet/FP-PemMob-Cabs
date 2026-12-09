package com.example.fp_cabs.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

/**
 * Petunjuk belokan berikutnya ("Belok kanan dalam 120 m") yang dihitung dari bentuk garis rute,
 * tanpa data instruksi dari TomTom.
 *
 * <p>Cara kerja: posisi pengguna diproyeksikan ke ruas rute terdekat, lalu rute ditelusuri ke depan.
 * Di setiap titik sudut, arah masuk & keluar diukur pada jarak {@link #BEARING_WINDOW_M} sebelum dan
 * sesudahnya, supaya tikungan yang digambar dengan banyak titik kecil tetap terbaca sebagai satu
 * belokan. Belokan pertama yang sudutnya ≥ {@link #MIN_TURN_DEG} menjadi petunjuk berikutnya.
 */
public final class TurnGuidance {

    /** Jenis manuver; urutannya tidak penting. */
    public enum Type {
        STRAIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, LEFT, RIGHT, SHARP_LEFT, SHARP_RIGHT, U_TURN, ARRIVE
    }

    public static final class Maneuver {
        @NonNull
        public final Type type;
        /** Jarak dari posisi pengguna ke titik manuver (untuk ARRIVE: ke ujung rute). */
        public final double distanceMeters;
        /** Sisa jarak sepanjang rute sampai ujungnya. */
        public final double remainingRouteMeters;

        Maneuver(@NonNull Type type, double distanceMeters, double remainingRouteMeters) {
            this.type = type;
            this.distanceMeters = distanceMeters;
            this.remainingRouteMeters = remainingRouteMeters;
        }
    }

    /** Lebih jauh dari ini dari garis rute = dianggap keluar rute; petunjuk tidak bisa dihitung. */
    public static final double MAX_OFF_ROUTE_M = 60.0;
    static final double BEARING_WINDOW_M = 20.0;
    static final double MIN_TURN_DEG = 30.0;
    /** Tikungan yang terlalu dekat dengan ujung rute dianggap bagian dari "tiba". */
    static final double ARRIVE_ZONE_M = 25.0;
    /** Titik tikungan yang berjarak ≤ ini satu sama lain dianggap satu lengkungan. */
    static final double CURVE_GAP_M = 15.0;
    /** Panjang maksimum satu lengkungan; lebih dari ini dianggap belokan berikutnya. */
    static final double CURVE_MAX_M = 60.0;

    private TurnGuidance() {
    }

    /**
     * @param route titik rute [lat, lng] berurutan dari awal ke tujuan
     * @return null kalau rute kosong atau pengguna terlalu jauh dari rute
     */
    @Nullable
    public static Maneuver next(@Nullable List<double[]> route, double userLat, double userLng) {
        if (route == null || route.size() < 2) return null;
        int n = route.size();

        double[] cum = new double[n];
        for (int i = 1; i < n; i++) {
            double[] a = route.get(i - 1);
            double[] b = route.get(i);
            cum[i] = cum[i - 1] + GeoGeometryUtils.haversineDistanceMeters(a[0], a[1], b[0], b[1]);
        }
        double total = cum[n - 1];

        // Proyeksi ke ruas terdekat (pendekatan bidang datar lokal; cukup untuk ruas pendek).
        int bestSeg = 0;
        double bestDist = Double.MAX_VALUE;
        double bestT = 0;
        double cosLat = Math.cos(Math.toRadians(userLat));
        for (int i = 0; i < n - 1; i++) {
            double[] a = route.get(i);
            double[] b = route.get(i + 1);
            double ax = (a[1] - userLng) * cosLat, ay = a[0] - userLat;
            double bx = (b[1] - userLng) * cosLat, by = b[0] - userLat;
            double dx = bx - ax, dy = by - ay;
            double len2 = dx * dx + dy * dy;
            double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / len2));
            double px = ax + t * dx, py = ay + t * dy;
            double d = Math.sqrt(px * px + py * py) * 111_320.0;
            if (d < bestDist) {
                bestDist = d;
                bestSeg = i;
                bestT = t;
            }
        }
        if (bestDist > MAX_OFF_ROUTE_M) return null;

        double userAlong = cum[bestSeg] + bestT * (cum[bestSeg + 1] - cum[bestSeg]);
        double remaining = Math.max(0, total - userAlong);

        for (int j = bestSeg + 1; j < n - 1; j++) {
            double along = cum[j];
            if (along <= userAlong) continue;
            if (total - along < ARRIVE_ZONE_M) break;

            double[] before = pointAt(route, cum, along - BEARING_WINDOW_M);
            double[] at = route.get(j);
            double[] after = pointAt(route, cum, along + BEARING_WINDOW_M);
            float inBearing = GeoGeometryUtils.initialBearingDeg(before[0], before[1], at[0], at[1]);
            float outBearing = GeoGeometryUtils.initialBearingDeg(at[0], at[1], after[0], after[1]);
            double turn = GeoGeometryUtils.shortestAngleDelta(inBearing, outBearing);
            if (Math.abs(turn) >= MIN_TURN_DEG) {
                // Tikungan yang digambar dengan banyak titik rapat dihitung sebagai satu belokan:
                // telusuri titik berikutnya selama masih rapat dan berbelok ke arah yang sama.
                int k = j;
                while (k + 1 < n - 1
                        && cum[k + 1] - cum[k] <= CURVE_GAP_M
                        && cum[k + 1] - along <= CURVE_MAX_M
                        && Math.signum(localTurn(route, k + 1)) == Math.signum(turn)
                        && Math.abs(localTurn(route, k + 1)) >= 3.0) {
                    k++;
                }
                if (k > j) {
                    double[] end = route.get(k);
                    double[] out = pointAt(route, cum, cum[k] + BEARING_WINDOW_M);
                    float curveOut = GeoGeometryUtils.initialBearingDeg(end[0], end[1], out[0], out[1]);
                    turn = GeoGeometryUtils.shortestAngleDelta(inBearing, curveOut);
                }
                return new Maneuver(classify(turn), along - userAlong, remaining);
            }
        }
        return new Maneuver(remaining <= ARRIVE_ZONE_M ? Type.ARRIVE : Type.STRAIGHT, remaining, remaining);
    }

    /** Sudut positif = searah jarum jam = ke kanan. */
    @NonNull
    static Type classify(double turnDeg) {
        double a = Math.abs(turnDeg);
        boolean right = turnDeg > 0;
        if (a >= 165) return Type.U_TURN;
        if (a >= 135) return right ? Type.SHARP_RIGHT : Type.SHARP_LEFT;
        if (a >= 60) return right ? Type.RIGHT : Type.LEFT;
        if (a >= MIN_TURN_DEG) return right ? Type.SLIGHT_RIGHT : Type.SLIGHT_LEFT;
        return Type.STRAIGHT;
    }

    /** Sudut belok di titik [i] menurut ruas tepat sebelum dan sesudahnya. */
    private static double localTurn(@NonNull List<double[]> route, int i) {
        double[] a = route.get(i - 1);
        double[] b = route.get(i);
        double[] c = route.get(i + 1);
        return GeoGeometryUtils.shortestAngleDelta(
                GeoGeometryUtils.initialBearingDeg(a[0], a[1], b[0], b[1]),
                GeoGeometryUtils.initialBearingDeg(b[0], b[1], c[0], c[1])
        );
    }

    /** Titik pada jarak [s] meter dari awal rute (dibatasi ke ujung-ujungnya). */
    @NonNull
    private static double[] pointAt(@NonNull List<double[]> route, @NonNull double[] cum, double s) {
        int n = route.size();
        if (s <= 0) return route.get(0);
        if (s >= cum[n - 1]) return route.get(n - 1);
        int i = 1;
        while (i < n - 1 && cum[i] < s) i++;
        double segLen = cum[i] - cum[i - 1];
        double t = segLen == 0 ? 0 : (s - cum[i - 1]) / segLen;
        double[] a = route.get(i - 1);
        double[] b = route.get(i);
        return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t};
    }

    /** Teks petunjuk singkat, mis. "Belok kanan" (jaraknya ditampilkan terpisah). */
    @NonNull
    public static String instruction(@NonNull Type type) {
        switch (type) {
            case SLIGHT_LEFT: return "Agak ke kiri";
            case SLIGHT_RIGHT: return "Agak ke kanan";
            case LEFT: return "Belok kiri";
            case RIGHT: return "Belok kanan";
            case SHARP_LEFT: return "Belok tajam ke kiri";
            case SHARP_RIGHT: return "Belok tajam ke kanan";
            case U_TURN: return "Putar balik";
            case ARRIVE: return "Tujuan di depan";
            case STRAIGHT:
            default: return "Lurus terus";
        }
    }
}
