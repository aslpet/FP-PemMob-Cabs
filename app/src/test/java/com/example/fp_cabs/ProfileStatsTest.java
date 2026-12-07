package com.example.fp_cabs;

import com.example.fp_cabs.model.Itinerary;
import com.example.fp_cabs.model.ItineraryStatus;
import com.example.fp_cabs.model.ProfileStats;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class ProfileStatsTest {

    private static Itinerary trip(String status, String city, int photos) {
        Itinerary it = new Itinerary();
        it.setStatus(status);
        it.setCity(city);
        it.setPhotoCount(photos);
        return it;
    }

    @Test
    public void emptyOrNullList_returnsEmpty() {
        assertSame(ProfileStats.EMPTY, ProfileStats.from(null));
        assertSame(ProfileStats.EMPTY, ProfileStats.from(Collections.emptyList()));
    }

    @Test
    public void countsCitiesAndPhotosOnlyFromFinishedTrips() {
        ProfileStats stats = ProfileStats.from(Arrays.asList(
                trip(ItineraryStatus.FINISHED, "Surabaya", 5),
                trip(ItineraryStatus.FINISHED, " surabaya ", 2),
                trip(ItineraryStatus.FINISHED, "Malang", 0),
                trip(ItineraryStatus.SAVED, "Jakarta", 9),
                trip(ItineraryStatus.IN_PROGRESS, "Bandung", 3)
        ));
        assertEquals(2, stats.getSavedCount());
        assertEquals(3, stats.getFinishedCount());
        assertEquals(2, stats.getCitiesVisited());
        assertEquals(7, stats.getPhotoCount());
    }
}
