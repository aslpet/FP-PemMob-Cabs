package com.example.fp_cabs;

import com.example.fp_cabs.data.remote.ApiConfigManager;
import com.example.fp_cabs.data.remote.GeminiApiClient;
import com.example.fp_cabs.data.remote.TomTomApiClient;
import com.example.fp_cabs.domain.ItineraryScheduler;
import com.example.fp_cabs.model.GeocodedPlace;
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
    public void parseTomTomRouteJson_extractsDistanceDurationLegsAndDeduplicatedPolyline() throws Exception {
        String tomTomJson = "{\n" +
                "  \"routes\": [{\n" +
                "    \"summary\": {\n" +
                "      \"lengthInMeters\": 4200,\n" +
                "      \"travelTimeInSeconds\": 840\n" +
                "    },\n" +
                "    \"legs\": [\n" +
                "      {\n" +
                "        \"summary\": {\"lengthInMeters\": 2000, \"travelTimeInSeconds\": 400},\n" +
                "        \"points\": [\n" +
                "          {\"latitude\": -7.9666, \"longitude\": 112.6326},\n" +
                "          {\"latitude\": -7.9700, \"longitude\": 112.6350}\n" +
                "        ]\n" +
                "      },\n" +
                "      {\n" +
                "        \"summary\": {\"lengthInMeters\": 2200, \"travelTimeInSeconds\": 440},\n" +
                "        \"points\": [\n" +
                "          {\"latitude\": -7.9700, \"longitude\": 112.6350},\n" +
                "          {\"latitude\": -7.9750, \"longitude\": 112.6400}\n" +
                "        ]\n" +
                "      }\n" +
                "    ]\n" +
                "  }]\n" +
                "}";

        RouteResult result = TomTomApiClient.parseRouteJson(tomTomJson);
        assertEquals(4200, result.getTotalDistanceMeters());
        assertEquals(840, result.getTotalDurationSeconds());
        assertEquals(2, result.getLegs().size());
        assertEquals(2000, result.getLegs().get(0).getDistanceMeters());
        assertEquals(440, result.getLegs().get(1).getDurationSeconds());
        // Shared junction point (-7.9700, 112.6350) is deduplicated -> 3 points instead of 4
        assertEquals(3, result.getCoordinates().size());
        assertFalse(result.getEncodedPolyline().isEmpty());
    }

    @Test
    public void parseTomTomSearchResults_extractsPoiAndAddressFallback() {
        String searchJson = "{\n" +
                "  \"results\": [\n" +
                "    {\n" +
                "      \"poi\": {\"name\": \"Bakso President\"},\n" +
                "      \"address\": {\"freeformAddress\": \"Jl. Batanghari No.5, Malang\"},\n" +
                "      \"position\": {\"lat\": -7.9625, \"lon\": 112.6371}\n" +
                "    },\n" +
                "    {\n" +
                "      \"address\": {\"freeformAddress\": \"Alun-Alun Merdeka, Malang\"},\n" +
                "      \"position\": {\"lat\": -7.9826, \"lon\": 112.6308}\n" +
                "    }\n" +
                "  ]\n" +
                "}";

        List<GeocodedPlace> places = TomTomApiClient.parseSearchResults(searchJson);
        assertEquals(2, places.size());
        assertEquals("Bakso President", places.get(0).getName());
        assertEquals("Jl. Batanghari No.5, Malang", places.get(0).getFormattedAddress());
        assertEquals(-7.9625, places.get(0).getLat(), 0.0001);
        assertEquals("Alun-Alun Merdeka, Malang", places.get(1).getName());
    }

    @Test
    public void mapTransportMode_mapsAppModesToTomTomTravelModes() {
        assertEquals("car", TomTomApiClient.mapTransportMode("drive"));
        assertEquals("motorcycle", TomTomApiClient.mapTransportMode("motorcycle"));
        assertEquals("pedestrian", TomTomApiClient.mapTransportMode("walk"));
        assertEquals("bicycle", TomTomApiClient.mapTransportMode("bicycle"));
        assertEquals("bus", TomTomApiClient.mapTransportMode("transit"));
        assertEquals("motorcycle", TomTomApiClient.mapTransportMode("unknown"));
    }

    @Test
    public void apiConfigHelpers_resolveValueNormalizeUrlAndParseCsv() {
        assertEquals("https://remote.example", ApiConfigManager.resolveValue(" https://remote.example ", "https://local.example", "default"));
        assertEquals("https://local.example", ApiConfigManager.resolveValue("   ", " https://local.example ", "default"));
        assertEquals("default", ApiConfigManager.resolveValue("", null, "default"));

        assertEquals("https://proxy.example.workers.dev", ApiConfigManager.normalizeBaseUrl(" https://proxy.example.workers.dev/// "));
        assertEquals(Arrays.asList("gemini-3.1-flash-lite", "gemini-3.8-flash"),
                ApiConfigManager.parseCsvList("gemini-3.1-flash-lite, gemini-3.8-flash, gemini-3.1-flash-lite, "));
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
