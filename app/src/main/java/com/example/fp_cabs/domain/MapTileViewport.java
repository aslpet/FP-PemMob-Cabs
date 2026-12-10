package com.example.fp_cabs.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Bingkai peta mini (Web Mercator) yang memuat semua titik perjalanan: mengubah koordinat menjadi
 * posisi piksel dan menentukan potongan peta (tile) mana yang menutupi bingkai itu. Rute dan tile
 * memakai proyeksi yang sama, jadi garis rute jatuh tepat di jalannya.
 */
public final class MapTileViewport {
    /** Lintang terjauh yang bisa digambar proyeksi Web Mercator. */
    private static final double MAX_LAT = 85.05112878;
    /** Lebar satu tile di layar (dp) saat digambar pada zoom aslinya. */
    private static final double TILE_DP = 256.0;
    /** Zoom terdekat, supaya satu tempat saja tidak diperbesar sampai kehilangan konteks. */
    private static final double MAX_ZOOM = 15.5;

    /** Satu potongan peta: alamat z/x/y. */
    public static final class Tile {
        public final int z;
        public final int x;
        public final int y;

        public Tile(int z, int x, int y) {
            this.z = z;
            this.x = x;
            this.y = y;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Tile)) return false;
            Tile t = (Tile) o;
            return z == t.z && x == t.x && y == t.y;
        }

        @Override
        public int hashCode() {
            return (z * 31 + x) * 31 + y;
        }

        @NonNull
        @Override
        public String toString() {
            return z + "/" + x + "/" + y;
        }
    }

    private final double width;
    private final double height;
    private final double density;
    /** Lebar seluruh dunia dalam piksel layar pada skala bingkai ini. */
    private final double worldPx;
    /** Posisi sudut kiri atas bingkai, dalam koordinat dunia 0..1. */
    private final double left;
    private final double top;

    private MapTileViewport(double width, double height, double density, double worldPx, double left, double top) {
        this.width = width;
        this.height = height;
        this.density = density;
        this.worldPx = worldPx;
        this.left = left;
        this.top = top;
    }

    /**
     * @param lngLats   titik {lng, lat} yang harus terlihat
     * @param paddingPx jarak minimum titik ke tepi bingkai
     * @return bingkai, atau null kalau tidak ada titik atau ukurannya belum diketahui
     */
    @Nullable
    public static MapTileViewport fit(
            @NonNull List<double[]> lngLats, double width, double height, double paddingPx, double density) {
        if (lngLats.isEmpty() || width <= 0 || height <= 0 || density <= 0) return null;
        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (double[] p : lngLats) {
            double x = worldX(p[0]);
            double y = worldY(p[1]);
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }
        // Bingkai yang sangat kecil tetap diberi ruang untuk isinya.
        double usableW = Math.max(width - paddingPx * 2, width * 0.3);
        double usableH = Math.max(height - paddingPx * 2, height * 0.3);
        double worldPx = TILE_DP * density * Math.pow(2, MAX_ZOOM);
        if (maxX > minX) worldPx = Math.min(worldPx, usableW / (maxX - minX));
        if (maxY > minY) worldPx = Math.min(worldPx, usableH / (maxY - minY));
        double left = (minX + maxX) / 2 - width / worldPx / 2;
        double top = (minY + maxY) / 2 - height / worldPx / 2;
        return new MapTileViewport(width, height, density, worldPx, left, top);
    }

    public float xOf(double lng) {
        return (float) ((worldX(lng) - left) * worldPx);
    }

    public float yOf(double lat) {
        return (float) ((worldY(lat) - top) * worldPx);
    }

    /** Zoom tile untuk skala bingkai ini: satu tile paling lebar {@link #TILE_DP}, jadi labelnya tidak membesar. */
    public int tileZoom() {
        double exact = Math.log(worldPx / (TILE_DP * density)) / Math.log(2);
        return Math.max(0, (int) Math.ceil(exact - 1e-6));
    }

    /** Semua tile yang menutupi bingkai, dari kiri atas. */
    @NonNull
    public List<Tile> tiles() {
        int z = tileZoom();
        int count = 1 << z;
        int x0 = (int) Math.floor(left * count);
        int x1 = (int) Math.ceil((left + width / worldPx) * count) - 1;
        int y0 = Math.max(0, (int) Math.floor(top * count));
        int y1 = Math.min(count - 1, (int) Math.ceil((top + height / worldPx) * count) - 1);
        List<Tile> result = new ArrayList<>();
        for (int y = y0; y <= y1; y++) {
            for (int x = Math.max(0, x0); x <= Math.min(count - 1, x1); x++) {
                result.add(new Tile(z, x, y));
            }
        }
        return result;
    }

    /** Sisi kiri tile di bingkai ini; tile dari zoom lain pun tetap jatuh di tempat yang benar. */
    public float tileLeft(@NonNull Tile tile) {
        return (float) ((tile.x / Math.pow(2, tile.z) - left) * worldPx);
    }

    public float tileTop(@NonNull Tile tile) {
        return (float) ((tile.y / Math.pow(2, tile.z) - top) * worldPx);
    }

    public float tileSize(@NonNull Tile tile) {
        return (float) (worldPx / Math.pow(2, tile.z));
    }

    private static double worldX(double lng) {
        return (lng + 180.0) / 360.0;
    }

    private static double worldY(double lat) {
        double rad = Math.toRadians(Math.max(-MAX_LAT, Math.min(MAX_LAT, lat)));
        return (1 - Math.log(Math.tan(rad) + 1 / Math.cos(rad)) / Math.PI) / 2;
    }
}
