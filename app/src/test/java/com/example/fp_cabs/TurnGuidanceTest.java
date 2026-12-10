package com.example.fp_cabs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.example.fp_cabs.domain.TravelDistanceAccumulator;
import com.example.fp_cabs.domain.TurnGuidance;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class TurnGuidanceTest {
    // Sekitar Surabaya. 0,001° lintang ≈ 111 m.
    private static final double LAT = -7.25;
    private static final double LNG = 112.75;
    private static final double DEG_LAT_M = 111_195.0;

    private static List<double[]> route(double[]... pts) {
        return new ArrayList<>(Arrays.asList(pts));
    }

    @Test
    public void straightRouteSaysStraightWithRemainingDistance() {
        List<double[]> r = route(new double[]{LAT, LNG}, new double[]{LAT + 0.0025, LNG}, new double[]{LAT + 0.005, LNG});
        TurnGuidance.Maneuver m = TurnGuidance.next(r, LAT, LNG);
        assertNotNull(m);
        assertEquals(TurnGuidance.Type.STRAIGHT, m.type);
        assertEquals(0.005 * DEG_LAT_M, m.distanceMeters, 5.0);
    }

    @Test
    public void northThenEastIsARightTurnAtTheCorner() {
        List<double[]> r = route(new double[]{LAT, LNG}, new double[]{LAT + 0.003, LNG}, new double[]{LAT + 0.003, LNG + 0.002});
        TurnGuidance.Maneuver m = TurnGuidance.next(r, LAT + 0.001, LNG);
        assertNotNull(m);
        assertEquals(TurnGuidance.Type.RIGHT, m.type);
        assertEquals(0.002 * DEG_LAT_M, m.distanceMeters, 5.0);
    }

    @Test
    public void northThenWestIsALeftTurn() {
        List<double[]> r = route(new double[]{LAT, LNG}, new double[]{LAT + 0.003, LNG}, new double[]{LAT + 0.003, LNG - 0.002});
        TurnGuidance.Maneuver m = TurnGuidance.next(r, LAT, LNG);
        assertNotNull(m);
        assertEquals(TurnGuidance.Type.LEFT, m.type);
    }

    @Test
    public void gentleBendIsSlight() {
        // Arah 0° lalu ±45° ke kanan.
        List<double[]> r = route(new double[]{LAT, LNG}, new double[]{LAT + 0.003, LNG}, new double[]{LAT + 0.005, LNG + 0.002});
        TurnGuidance.Maneuver m = TurnGuidance.next(r, LAT, LNG);
        assertNotNull(m);
        assertEquals(TurnGuidance.Type.SLIGHT_RIGHT, m.type);
    }

    @Test
    public void manySmallSegmentsOfOneCurveReadAsOneTurn() {
        // Tikungan 90° ke kanan yang digambar dengan 9 ruas kecil (10° per titik, ±4 m per ruas).
        List<double[]> r = new ArrayList<>();
        r.add(new double[]{LAT, LNG});
        double lat = LAT + 0.002, lng = LNG;
        r.add(new double[]{lat, lng});
        for (int i = 1; i <= 9; i++) {
            double bearing = Math.toRadians(i * 10);
            lat += Math.cos(bearing) * 0.00004;
            lng += Math.sin(bearing) * 0.00004;
            r.add(new double[]{lat, lng});
        }
        r.add(new double[]{lat, lng + 0.002});
        TurnGuidance.Maneuver m = TurnGuidance.next(r, LAT, LNG);
        assertNotNull(m);
        assertEquals(TurnGuidance.Type.RIGHT, m.type);
    }

    @Test
    public void passedTurnIsNotRepeated() {
        List<double[]> r = route(new double[]{LAT, LNG}, new double[]{LAT + 0.003, LNG}, new double[]{LAT + 0.003, LNG + 0.003});
        // Sudah lewat tikungan, sedang menuju timur.
        TurnGuidance.Maneuver m = TurnGuidance.next(r, LAT + 0.003, LNG + 0.001);
        assertNotNull(m);
        assertEquals(TurnGuidance.Type.STRAIGHT, m.type);
    }

    @Test
    public void nearTheEndSaysArrive() {
        List<double[]> r = route(new double[]{LAT, LNG}, new double[]{LAT + 0.003, LNG});
        TurnGuidance.Maneuver m = TurnGuidance.next(r, LAT + 0.00285, LNG);
        assertNotNull(m);
        assertEquals(TurnGuidance.Type.ARRIVE, m.type);
    }

    @Test
    public void farFromRouteGivesNoGuidance() {
        List<double[]> r = route(new double[]{LAT, LNG}, new double[]{LAT + 0.003, LNG});
        assertNull(TurnGuidance.next(r, LAT + 0.001, LNG + 0.001)); // ±110 m ke samping
        assertNull(TurnGuidance.next(new ArrayList<>(), LAT, LNG));
    }

    // --- TravelDistanceAccumulator ---

    @Test
    public void accumulatorCountsRealMovement() {
        TravelDistanceAccumulator acc = new TravelDistanceAccumulator();
        double total = 0;
        long t = 0;
        // Jalan kaki 10 langkah × ±11 m ke utara, 10 detik per langkah.
        for (int i = 0; i <= 10; i++) {
            total += acc.accept(LAT + i * 0.0001, LNG, 5f, t);
            t += 10_000;
        }
        assertEquals(0.001 * DEG_LAT_M, total, 3.0);
    }

    @Test
    public void accumulatorIgnoresJitterAndBadAccuracy() {
        TravelDistanceAccumulator acc = new TravelDistanceAccumulator();
        double total = acc.accept(LAT, LNG, 5f, 0);
        // Diam di tempat, posisi bergoyang ±2 m.
        for (int i = 1; i <= 20; i++) {
            double wobble = (i % 2 == 0 ? 1 : -1) * 0.00002;
            total += acc.accept(LAT + wobble, LNG, 5f, i * 2_500L);
        }
        // Titik dengan akurasi buruk walau jauh.
        total += acc.accept(LAT + 0.01, LNG, 120f, 60_000);
        assertEquals(0.0, total, 0.001);
    }

    @Test
    public void accumulatorIgnoresTeleportJumps() {
        TravelDistanceAccumulator acc = new TravelDistanceAccumulator();
        acc.accept(LAT, LNG, 5f, 0);
        // Lompat ±11 km dalam 3 detik: pasti salah.
        assertEquals(0.0, acc.accept(LAT + 0.1, LNG, 5f, 3_000), 0.001);
        // Setelah itu penghitungan berlanjut dari posisi baru.
        double d = acc.accept(LAT + 0.1 + 0.0002, LNG, 5f, 13_000);
        assertEquals(0.0002 * DEG_LAT_M, d, 2.0);
    }

    @Test
    public void accumulatorIgnoresIndoorStationaryDrift() {
        TravelDistanceAccumulator acc = new TravelDistanceAccumulator();
        double total = acc.accept(LAT, LNG, 25f, 0);
        // Akurasi 25 m dengan goyangan ±15 m (< 0.85 * 25 = 21.25 m) harus diabaikan.
        for (int i = 1; i <= 10; i++) {
            double wobble = (i % 2 == 0 ? 1 : -1) * (15.0 / DEG_LAT_M);
            total += acc.accept(LAT + wobble, LNG, 25f, i * 5_000L);
        }
        assertEquals(0.0, total, 0.001);
    }
}
