package com.example.fp_cabs.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure Java geometry, polyline, angle smoothing, and time conversion utilities.
 */
public final class GeoGeometryUtils {
    private static final double EARTH_RADIUS_METERS = 6_371_000.0;
    private static final Gson GSON = new Gson();

    private GeoGeometryUtils() {}

    /**
     * Computes great-circle distance between two WGS84 coordinates in meters.
     */
    public static double haversineDistanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double rLat1 = Math.toRadians(lat1);
        double rLat2 = Math.toRadians(lat2);

        double a = Math.sin(dLat / 2.0) * Math.sin(dLat / 2.0)
                + Math.cos(rLat1) * Math.cos(rLat2)
                * Math.sin(dLng / 2.0) * Math.sin(dLng / 2.0);
        double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
        return EARTH_RADIUS_METERS * c;
    }

    /**
     * Computes minimum distance in meters from point P to line segment AB using local equirectangular projection.
     */
    public static double distancePointToSegmentMeters(
            double pLat,
            double pLng,
            double aLat,
            double aLng,
            double bLat,
            double bLng
    ) {
        double refLatRad = Math.toRadians((aLat + bLat) / 2.0);
        double metersPerDegLat = 111_132.92;
        double metersPerDegLng = 111_412.84 * Math.cos(refLatRad);

        double ax = 0.0;
        double ay = 0.0;
        double bx = (bLng - aLng) * metersPerDegLng;
        double by = (bLat - aLat) * metersPerDegLat;
        double px = (pLng - aLng) * metersPerDegLng;
        double py = (pLat - aLat) * metersPerDegLat;

        double abLenSq = bx * bx + by * by;
        if (abLenSq <= 1e-6) {
            return Math.hypot(px - ax, py - ay);
        }

        double t = ((px - ax) * bx + (py - ay) * by) / abLenSq;
        t = Math.max(0.0, Math.min(1.0, t));
        double projX = ax + t * bx;
        double projY = ay + t * by;
        return Math.hypot(px - projX, py - projY);
    }

    /**
     * Computes minimum distance in meters from a point to a polyline of [lat, lng] pairs.
     */
    public static double minDistanceToPolylineMeters(
            double lat,
            double lng,
            @NonNull List<double[]> polylinePoints
    ) {
        if (polylinePoints.isEmpty()) {
            return Double.MAX_VALUE;
        }
        if (polylinePoints.size() == 1) {
            double[] pt = polylinePoints.get(0);
            return haversineDistanceMeters(lat, lng, pt[0], pt[1]);
        }
        double minDist = Double.MAX_VALUE;
        for (int i = 0; i < polylinePoints.size() - 1; i++) {
            double[] a = polylinePoints.get(i);
            double[] b = polylinePoints.get(i + 1);
            double d = distancePointToSegmentMeters(lat, lng, a[0], a[1], b[0], b[1]);
            if (d < minDist) {
                minDist = d;
            }
        }
        return minDist;
    }

    /**
     * Initial bearing (great-circle) from point 1 to point 2, in degrees clockwise from true north [0, 360).
     */
    public static float initialBearingDeg(double lat1, double lng1, double lat2, double lng2) {
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double dLambda = Math.toRadians(lng2 - lng1);
        double y = Math.sin(dLambda) * Math.cos(phi2);
        double x = Math.cos(phi1) * Math.sin(phi2) - Math.sin(phi1) * Math.cos(phi2) * Math.cos(dLambda);
        double deg = Math.toDegrees(Math.atan2(y, x));
        return (float) ((deg + 360.0) % 360.0);
    }

    /**
     * Signed shortest angular difference from currentDeg to targetDeg in [-180, 180].
     */
    public static float shortestAngleDelta(float currentDeg, float targetDeg) {
        return ((targetDeg - currentDeg + 540f) % 360f) - 180f;
    }

    /**
     * Circular low-pass filter handling 359° <-> 0° wrap-around smoothly.
     */
    public static float smoothAzimuth(float currentDeg, float targetDeg, float alpha) {
        float delta = shortestAngleDelta(currentDeg, targetDeg);
        float raw = (currentDeg + alpha * delta) % 360f;
        return raw < 0f ? raw + 360f : raw;
    }

    /**
     * Parses stored JSON [[lng,lat], ...] into List of [lat, lng] pairs.
     */
    @NonNull
    public static List<double[]> parsePolylineJson(@Nullable String encodedPolyline) {
        List<double[]> result = new ArrayList<>();
        if (encodedPolyline == null || encodedPolyline.trim().isEmpty()) {
            return result;
        }
        try {
            JsonElement root = JsonParser.parseString(encodedPolyline);
            if (!root.isJsonArray()) {
                return result;
            }
            JsonArray arr = root.getAsJsonArray();
            for (JsonElement elem : arr) {
                if (elem.isJsonArray()) {
                    JsonArray pair = elem.getAsJsonArray();
                    if (pair.size() >= 2) {
                        double lng = pair.get(0).getAsDouble();
                        double lat = pair.get(1).getAsDouble();
                        result.add(new double[]{lat, lng});
                    }
                }
            }
        } catch (Exception ignored) {
            // Return empty list on malformed polyline JSON
        }
        return result;
    }

    /**
     * Serializes a list of [lat, lng] pairs into GeoJSON-order [[lng, lat], ...] string.
     */
    @NonNull
    public static String encodePolylineJson(@NonNull List<double[]> latLngPoints) {
        List<double[]> lngLatList = new ArrayList<>(latLngPoints.size());
        for (double[] pt : latLngPoints) {
            if (pt.length >= 2) {
                lngLatList.add(new double[]{pt[1], pt[0]});
            }
        }
        return GSON.toJson(lngLatList);
    }

    /**
     * Parses "HH:mm" into minutes since 00:00. Returns fallback 540 (09:00) on invalid input.
     */
    public static int parseTimeToMinutes(@Nullable String hhmm) {
        if (hhmm == null || hhmm.trim().isEmpty()) {
            return 9 * 60;
        }
        String[] parts = hhmm.trim().split(":");
        if (parts.length != 2) {
            return 9 * 60;
        }
        try {
            int h = Integer.parseInt(parts[0].trim());
            int m = Integer.parseInt(parts[1].trim());
            return Math.max(0, Math.min(23 * 60 + 59, h * 60 + m));
        } catch (NumberFormatException e) {
            return 9 * 60;
        }
    }

    /**
     * Formats minutes since 00:00 to "HH:mm" (wraps modulo 24h).
     */
    @NonNull
    public static String formatMinutesToTime(int totalMinutes) {
        int normalized = ((totalMinutes % 1440) + 1440) % 1440;
        int h = normalized / 60;
        int m = normalized % 60;
        return String.format(Locale.US, "%02d:%02d", h, m);
    }

    @NonNull
    public static String formatCardinalDirection(float azimuthDeg) {
        float norm = ((azimuthDeg % 360f) + 360f) % 360f;
        String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        int idx = Math.round(norm / 45f) % 8;
        return String.format(Locale.US, "%s %.0f°", dirs[idx], norm);
    }
}
