package com.example.fp_cabs;

import com.example.fp_cabs.domain.GeoGeometryUtils;
import com.example.fp_cabs.domain.TripNavigationEngine;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GeoGeometryUtilsTest {

    @Test
    public void initialBearing_pointsToCardinalDirections() {
        double lat = -7.25;
        double lng = 112.75;
        assertEquals(0f, GeoGeometryUtils.initialBearingDeg(lat, lng, lat + 0.01, lng), 0.5f);
        assertEquals(90f, GeoGeometryUtils.initialBearingDeg(lat, lng, lat, lng + 0.01), 0.5f);
        assertEquals(180f, GeoGeometryUtils.initialBearingDeg(lat, lng, lat - 0.01, lng), 0.5f);
        assertEquals(270f, GeoGeometryUtils.initialBearingDeg(lat, lng, lat, lng - 0.01), 0.5f);
    }

    @Test
    public void haversineDistance_matchesKnownSurabayaDistance() {
        // Two points ~1000m apart along latitude
        double d = GeoGeometryUtils.haversineDistanceMeters(-7.2500, 112.7500, -7.2590, 112.7500);
        assertTrue("Expected ~1000m, got " + d, d > 990.0 && d < 1015.0);
    }

    @Test
    public void arrivalBoundary_39_9mArrived_40_1mNotArrived() {
        double baseLat = -7.2500;
        double baseLng = 112.7500;
        // 1 degree lat ~= 111,194.9m -> 39.9m ~= 0.0003588 deg, 40.1m ~= 0.0003606 deg
        double nearLat = baseLat + (39.9 / 111_194.9);
        double farLat = baseLat + (40.1 / 111_194.9);

        double nearDist = GeoGeometryUtils.haversineDistanceMeters(baseLat, baseLng, nearLat, baseLng);
        double farDist = GeoGeometryUtils.haversineDistanceMeters(baseLat, baseLng, farLat, baseLng);

        assertTrue(nearDist <= TripNavigationEngine.ARRIVAL_RADIUS_METERS);
        assertFalse(farDist <= TripNavigationEngine.ARRIVAL_RADIUS_METERS);
    }

    @Test
    public void pointToSegment_detectsOffRouteOver80Meters() {
        List<double[]> polyline = Arrays.asList(
                new double[]{-7.2500, 112.7500},
                new double[]{-7.2500, 112.7600}
        );

        // ~50m north of segment
        double onRouteDist = GeoGeometryUtils.minDistanceToPolylineMeters(
                -7.2500 + (50.0 / 111_132.92), 112.7550, polyline
        );
        assertTrue(onRouteDist <= TripNavigationEngine.OFF_ROUTE_THRESHOLD_METERS);

        // ~120m north of segment
        double offRouteDist = GeoGeometryUtils.minDistanceToPolylineMeters(
                -7.2500 + (120.0 / 111_132.92), 112.7550, polyline
        );
        assertTrue(offRouteDist > TripNavigationEngine.OFF_ROUTE_THRESHOLD_METERS);
    }

    @Test
    public void circularSmoothing_crossesNorthBoundaryWithoutSpinningBack() {
        // Moving from 359° toward 1° should step clockwise over 0°, not backward toward 180°
        float smoothed = GeoGeometryUtils.smoothAzimuth(359f, 1f, 0.5f);
        assertEquals(0f, smoothed, 0.01f);

        // Moving from 1° toward 359° should step counter-clockwise over 0°
        float smoothedBack = GeoGeometryUtils.smoothAzimuth(1f, 359f, 0.5f);
        assertEquals(0f, smoothedBack, 0.01f);
    }
}
