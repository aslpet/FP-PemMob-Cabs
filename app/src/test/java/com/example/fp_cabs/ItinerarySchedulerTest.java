package com.example.fp_cabs;

import com.example.fp_cabs.data.remote.GeminiApiClient;
import com.example.fp_cabs.data.remote.GeoapifyApiClient;
import com.example.fp_cabs.domain.ItineraryScheduler;
import com.example.fp_cabs.model.Itinerary;
import com.example.fp_cabs.model.ItineraryStop;
import com.example.fp_cabs.model.RouteResult;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class ItinerarySchedulerTest {

    @Test
    public void parseGeminiJson_singleAndMultiDay_withOptionalNotes() throws Exception {
        String json = "```json\n" +
                "{\n" +
                "  \"title\": \"Jelajah Malang 2 Hari\",\n" +
                "  \"city\": \"Malang\",\n" +
                "  \"startDate\": \"2026-12-14\",\n" +
                "  \"endDate\": \"2026-12-15\",\n" +
                "  \"totalDays\": 2,\n" +
                "  \"transportMode\": \"motor\",\n" +
                "  \"totalEstimatedBudget\": 300000,\n" +
                "  \"stops\": [\n" +
                "    {\"dayNumber\": 1, \"order\": 1, \"name\": \"Alun-Alun Malang\", \"searchQuery\": \"Alun-Alun Malang\", \"category\": \"Taman\", \"startTime\": \"09:00\", \"endTime\": \"10:00\", \"durationMinutes\": 60, \"estimatedCost\": 0, \"notes\": \"Spot foto pagi\"},\n" +
                "    {\"dayNumber\": 2, \"order\": 1, \"name\": \"Bakso President\", \"searchQuery\": \"Bakso President Malang\", \"category\": \"Kuliner\", \"startTime\": \"11:00\", \"endTime\": \"12:00\", \"durationMinutes\": 60, \"estimatedCost\": 45000, \"notes\": \"\"}\n" +
                "  ]\n" +
                "}\n```";

        Itinerary itin = GeminiApiClient.parseItineraryJson(json);
        assertEquals("Jelajah Malang 2 Hari", itin.getTitle());
        assertEquals(2, itin.getTotalDays());
        assertEquals("motorcycle", itin.getTransportMode());
        assertEquals(2, itin.getStops().size());
        assertEquals("Spot foto pagi", itin.getStops().get(0).getNotes());
        assertEquals("", itin.getStops().get(1).getNotes());
    }

    @Test
    public void parseGeoapifyRouteGeoJson_extractsDistanceDurationAndPolyline() throws Exception {
        String geoJson = "{\n" +
                "  \"type\": \"FeatureCollection\",\n" +
                "  \"features\": [{\n" +
                "    \"type\": \"Feature\",\n" +
                "    \"properties\": {\n" +
                "      \"distance\": 4200,\n" +
                "      \"time\": 840,\n" +
                "      \"legs\": [{\"distance\": 4200, \"time\": 840}]\n" +
                "    },\n" +
                "    \"geometry\": {\n" +
                "      \"type\": \"MultiLineString\",\n" +
                "      \"coordinates\": [[[112.7378, -7.2345], [112.7412, -7.2410]]]\n" +
                "    }\n" +
                "  }]\n" +
                "}";

        RouteResult result = GeoapifyApiClient.parseRouteGeoJson(geoJson);
        assertEquals(4200, result.getTotalDistanceMeters());
        assertEquals(840, result.getTotalDurationSeconds());
        assertEquals(1, result.getLegs().size());
        assertEquals(2, result.getCoordinates().size());
        assertFalse(result.getEncodedPolyline().isEmpty());
    }

    @Test
    public void normalizeDaySchedule_shiftsOverlappingTimesForward() {
        ItineraryStop stop1 = new ItineraryStop();
        stop1.setOrder(1);
        stop1.setStartTime("09:00");
        stop1.setEndTime("10:00");
        stop1.setDurationMinutes(60);

        ItineraryStop stop2 = new ItineraryStop();
        stop2.setOrder(2);
        stop2.setStartTime("10:05"); // impossible because travel takes 25 min + 5 min buffer = 10:30
        stop2.setEndTime("11:05");
        stop2.setDurationMinutes(60);
        stop2.setTravelDurationFromPrevMin(25);

        List<ItineraryStop> stops = Arrays.asList(stop1, stop2);
        ItineraryScheduler.normalizeDaySchedule(stops);

        assertEquals("10:30", stop2.getStartTime());
        assertEquals("11:30", stop2.getEndTime());
    }
}
