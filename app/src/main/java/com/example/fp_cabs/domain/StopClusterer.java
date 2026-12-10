package com.example.fp_cabs.domain;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Mengelompokkan pin destinasi yang berada di lokasi sama atau berdekatan di layar
 * sehingga angkanya tidak saling menimpa di peta.
 */
public final class StopClusterer {

    public static final class Item {
        public final int stopOrder;
        @NonNull
        public final String status;
        public final double lat;
        public final double lng;
        public final float screenX;
        public final float screenY;
        public final boolean hasScreenCoords;

        public Item(int stopOrder, @NonNull String status, double lat, double lng) {
            this(stopOrder, status, lat, lng, Float.NaN, Float.NaN, false);
        }

        public Item(
                int stopOrder,
                @NonNull String status,
                double lat,
                double lng,
                float screenX,
                float screenY
        ) {
            this(stopOrder, status, lat, lng, screenX, screenY,
                    !Float.isNaN(screenX) && !Float.isNaN(screenY));
        }

        private Item(
                int stopOrder,
                @NonNull String status,
                double lat,
                double lng,
                float screenX,
                float screenY,
                boolean hasScreenCoords
        ) {
            this.stopOrder = stopOrder;
            this.status = status;
            this.lat = lat;
            this.lng = lng;
            this.screenX = screenX;
            this.screenY = screenY;
            this.hasScreenCoords = hasScreenCoords;
        }
    }

    public static final class Cluster {
        @NonNull
        public final List<Item> items;
        public final double lat;
        public final double lng;
        @NonNull
        public final String key;

        Cluster(@NonNull List<Item> items) {
            List<Item> sorted = new ArrayList<>(items);
            sorted.sort(Comparator.comparingInt(a -> a.stopOrder));
            this.items = Collections.unmodifiableList(sorted);
            double sumLat = 0.0;
            double sumLng = 0.0;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < sorted.size(); i++) {
                Item it = sorted.get(i);
                sumLat += it.lat;
                sumLng += it.lng;
                if (i > 0) sb.append(',');
                sb.append(it.stopOrder).append(':').append(it.status);
            }
            this.lat = sumLat / sorted.size();
            this.lng = sumLng / sorted.size();
            this.key = sb.toString();
        }
    }

    private StopClusterer() {
    }

    @NonNull
    public static List<Cluster> cluster(
            @NonNull List<Item> items,
            float screenThresholdPx,
            double geoThresholdMeters
    ) {
        if (items.isEmpty()) {
            return Collections.emptyList();
        }
        boolean[] visited = new boolean[items.size()];
        List<Cluster> clusters = new ArrayList<>();

        for (int i = 0; i < items.size(); i++) {
            if (visited[i]) continue;
            visited[i] = true;
            List<Item> group = new ArrayList<>();
            group.add(items.get(i));

            // Expand connected proximity components so 3+ nearby stops stay in one cluster.
            int cursor = 0;
            while (cursor < group.size()) {
                Item anchor = group.get(cursor++);
                for (int j = 0; j < items.size(); j++) {
                    if (visited[j]) continue;
                    Item candidate = items.get(j);
                    if (isClose(anchor, candidate, screenThresholdPx, geoThresholdMeters)) {
                        visited[j] = true;
                        group.add(candidate);
                    }
                }
            }
            clusters.add(new Cluster(group));
        }
        return clusters;
    }

    private static boolean isClose(
            @NonNull Item a,
            @NonNull Item b,
            float screenThresholdPx,
            double geoThresholdMeters
    ) {
        double geoDist = GeoGeometryUtils.haversineDistanceMeters(a.lat, a.lng, b.lat, b.lng);
        if (geoDist <= geoThresholdMeters) {
            return true;
        }
        if (a.hasScreenCoords && b.hasScreenCoords && screenThresholdPx > 0f) {
            float dx = a.screenX - b.screenX;
            float dy = a.screenY - b.screenY;
            return Math.hypot(dx, dy) <= screenThresholdPx;
        }
        return false;
    }
}
