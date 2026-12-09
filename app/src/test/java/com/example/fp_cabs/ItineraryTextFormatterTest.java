package com.example.fp_cabs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.fp_cabs.model.Itinerary;
import com.example.fp_cabs.model.ItineraryStop;
import com.example.fp_cabs.model.StopStatus;
import com.example.fp_cabs.util.ItineraryTextFormatter;

import org.junit.Test;

import java.util.Arrays;

public class ItineraryTextFormatterTest {

    private static ItineraryStop stop(String id, int day, int order, String name, String category, String time, long cost, String status) {
        ItineraryStop s = new ItineraryStop();
        s.setId(id);
        s.setDayNumber(day);
        s.setOrder(order);
        s.setName(name);
        s.setCategory(category);
        s.setStartTime(time);
        s.setEstimatedCost(cost);
        s.setStatus(status);
        return s;
    }

    private static Itinerary sample() {
        Itinerary it = new Itinerary();
        it.setTitle("Kuliner Surabaya");
        it.setCity("Surabaya");
        it.setStartDate("2026-12-12");
        it.setEndDate("2026-12-13");
        it.setTotalDays(2);
        it.setTransportMode("car");
        // Sengaja tidak berurutan: formatter harus mengurutkan per hari lalu per urutan.
        it.setStops(Arrays.asList(
                stop("c", 2, 1, "Pasar Atom", "Belanja", "10:00", 0, StopStatus.SKIPPED),
                stop("b", 1, 2, "Lontong Balap", "Kuliner", "09:30", 40_000, StopStatus.DONE),
                stop("a", 1, 1, "Rawon Setan", "Kuliner", "08:00", 70_000, StopStatus.DONE)
        ));
        return it;
    }

    @Test
    public void planListsStopsPerDayWithTimeCategoryAndCost() {
        String text = ItineraryTextFormatter.plan(sample());
        assertEquals(
                "Kuliner Surabaya\n" +
                        "12–13 Des 2026 · Surabaya · 2 hari · Mobil\n" +
                        "\n" +
                        "Hari 1\n" +
                        "08.00  Rawon Setan (Kuliner) · Rp70.000\n" +
                        "09.30  Lontong Balap (Kuliner) · Rp40.000\n" +
                        "\n" +
                        "Hari 2\n" +
                        "10.00  Pasar Atom (Belanja)\n" +
                        "\n" +
                        "Perkiraan biaya: Rp110.000\n" +
                        "\n" +
                        "Direncanakan dengan Cabs",
                text);
    }

    @Test
    public void planPrefersSavedBudgetAndShowsDistance() {
        Itinerary it = sample();
        it.setTotalEstimatedBudget(250_000);
        it.setTotalDistanceMeters(12_400);
        String text = ItineraryTextFormatter.plan(it);
        assertTrue(text.contains("Perkiraan biaya: Rp250.000\nJarak total: 12,4 km"));
    }

    @Test
    public void recapShowsVisitedPhotosAndTraveled() {
        String text = ItineraryTextFormatter.recap(sample(), 12, 8_400);
        assertTrue(text, text.contains("\n2/3 tempat dikunjungi · 12 foto · 8,4 km ditempuh\n"));
        assertTrue(text, text.contains("✓ Rawon Setan\n✓ Lontong Balap"));
        assertTrue(text, text.contains("• Pasar Atom (dilewati)"));
    }

    @Test
    public void emptyTitleAndNoExtrasStillReadable() {
        Itinerary it = new Itinerary();
        it.setTitle("  ");
        String text = ItineraryTextFormatter.recap(it, 0, 0);
        assertEquals("Rencana perjalanan\n1 hari · Motor\n0/0 tempat dikunjungi\n\nDirencanakan dengan Cabs", text);
    }
}
