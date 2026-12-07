package com.example.fp_cabs;

import com.example.fp_cabs.domain.TripNavigationEngine;
import com.example.fp_cabs.model.Itinerary;
import com.example.fp_cabs.model.ItineraryStatus;
import com.example.fp_cabs.model.ItineraryStop;
import com.example.fp_cabs.model.StopStatus;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TripNavigationEngineTest {

    @Test
    public void evaluateLocation_triggersArrivalLateAndSustainedOffRouteWithCooldown() {
        TripNavigationEngine engine = new TripNavigationEngine();
        ItineraryStop stop = new ItineraryStop();
        stop.setId("stop_1");
        stop.setLat(-7.2500);
        stop.setLng(112.7500);
        stop.setStartTime("09:00");

        List<double[]> polyline = Arrays.asList(
                new double[]{-7.2600, 112.7500},
                new double[]{-7.2500, 112.7500}
        );

        // User is ~150m off-route east of polyline, and 20 minutes late (now 09:10 + ETA 10 = 09:20 > 09:15)
        double offLng = 112.7500 + (150.0 / 110_500.0);
        TripNavigationEngine.LocationEvalResult t0 = engine.evaluateLocation(
                -7.2550, offLng, stop, polyline, 10, 9 * 60 + 10, 1000L
        );
        assertFalse(t0.arrivedTriggered);
        assertFalse("Off-route should not trigger immediately", t0.offRouteTriggered);
        assertTrue("Running late > 15m should trigger once", t0.runningLateTriggered);

        // 11 seconds later: sustained off-route triggers, late does not re-trigger
        TripNavigationEngine.LocationEvalResult t11 = engine.evaluateLocation(
                -7.2550, offLng, stop, polyline, 10, 9 * 60 + 11, 12_000L
        );
        assertTrue(t11.offRouteTriggered);
        assertFalse(t11.runningLateTriggered);

        // Within 20s cooldown: off-route suppressed
        TripNavigationEngine.LocationEvalResult t25 = engine.evaluateLocation(
                -7.2550, offLng, stop, polyline, 10, 9 * 60 + 12, 25_000L
        );
        assertFalse(t25.offRouteTriggered);

        // Inside 40m arrival radius
        TripNavigationEngine.LocationEvalResult arrived = engine.evaluateLocation(
                -7.2500, 112.7500, stop, Collections.emptyList(), 0, 9 * 60 + 15, 30_000L
        );
        assertTrue(arrived.arrivedTriggered);
    }

    @Test
    public void shiftRemainingStops_onlyShiftsActiveAndUpcomingInSameDay() {
        ItineraryStop done = new ItineraryStop();
        done.setDayNumber(1);
        done.setStatus(StopStatus.DONE);
        done.setStartTime("08:00");
        done.setEndTime("09:00");

        ItineraryStop active = new ItineraryStop();
        active.setDayNumber(1);
        active.setStatus(StopStatus.ACTIVE);
        active.setStartTime("09:30");
        active.setEndTime("10:30");

        ItineraryStop day2 = new ItineraryStop();
        day2.setDayNumber(2);
        day2.setStatus(StopStatus.UPCOMING);
        day2.setStartTime("09:00");
        day2.setEndTime("10:00");

        TripNavigationEngine.shiftRemainingStops(Arrays.asList(done, active, day2), 1, 20);

        assertEquals("08:00", done.getStartTime());
        assertEquals("09:50", active.getStartTime());
        assertEquals("10:50", active.getEndTime());
        assertEquals("09:00", day2.getStartTime());
    }

    @Test
    public void multiDayProgression_emitsDayCompletedThenTripCompleted() {
        TripNavigationEngine engine = new TripNavigationEngine();
        Itinerary itin = new Itinerary();
        itin.setTotalDays(2);
        itin.setCurrentDayNumber(1);
        itin.setStatus(ItineraryStatus.IN_PROGRESS);

        ItineraryStop d1s1 = new ItineraryStop();
        d1s1.setId("d1s1");
        d1s1.setDayNumber(1);
        d1s1.setOrder(1);
        d1s1.setStatus(StopStatus.ACTIVE);

        ItineraryStop d2s1 = new ItineraryStop();
        d2s1.setId("d2s1");
        d2s1.setDayNumber(2);
        d2s1.setOrder(1);
        d2s1.setStatus(StopStatus.UPCOMING);

        itin.setStops(Arrays.asList(d1s1, d2s1));

        TripNavigationEngine.AdvanceOutcome out1 =
                engine.resolveActiveStopAndAdvance(itin, StopStatus.DONE, 1000L);
        assertEquals(TripNavigationEngine.AdvanceOutcome.DAY_COMPLETED, out1);
        assertEquals(StopStatus.DONE, d1s1.getStatus());

        engine.moveToNextDay(itin);
        assertEquals(2, itin.getCurrentDayNumber());
        assertEquals(StopStatus.ACTIVE, d2s1.getStatus());

        TripNavigationEngine.AdvanceOutcome out2 =
                engine.resolveActiveStopAndAdvance(itin, StopStatus.DONE, 2000L);
        assertEquals(TripNavigationEngine.AdvanceOutcome.TRIP_COMPLETED, out2);
        assertEquals(ItineraryStatus.FINISHED, itin.getStatus());
        assertNotNull(itin.getFinishedAt());
    }

    private static ItineraryStop lateStop(String id) {
        ItineraryStop stop = new ItineraryStop();
        stop.setId(id);
        stop.setLat(-7.2500);
        stop.setLng(112.7500);
        stop.setStartTime("09:00");
        return stop;
    }

    @Test
    public void evaluateLocation_lateOnlyWhenDayIsScheduledToday() {
        TripNavigationEngine engine = new TripNavigationEngine();
        // 09:30 + ETA 10 = 09:40, 40 minutes behind a 09:00 stop; user is far from the stop.
        int now = 9 * 60 + 30;

        TripNavigationEngine.LocationEvalResult notToday = engine.evaluateLocation(
                -7.30, 112.75, lateStop("a"), Collections.emptyList(), 10, now, 1000L, Boolean.FALSE);
        assertFalse(notToday.runningLateTriggered);
        assertEquals(0, notToday.lateMinutes);

        TripNavigationEngine.LocationEvalResult today = engine.evaluateLocation(
                -7.30, 112.75, lateStop("b"), Collections.emptyList(), 10, now, 1000L, Boolean.TRUE);
        assertTrue(today.runningLateTriggered);
        assertEquals(40, today.lateMinutes);
    }

    @Test
    public void evaluateLocation_unknownDateIgnoresImplausibleDelay() {
        TripNavigationEngine engine = new TripNavigationEngine();
        // 40 minutes late with unknown date: still a real delay.
        assertTrue(engine.evaluateLocation(-7.30, 112.75, lateStop("a"), Collections.emptyList(),
                10, 9 * 60 + 30, 1000L, null).runningLateTriggered);
        // 6+ hours late with unknown date: treated as testing off-schedule.
        assertFalse(engine.evaluateLocation(-7.30, 112.75, lateStop("b"), Collections.emptyList(),
                10, 15 * 60, 1000L, null).runningLateTriggered);
    }

    @Test
    public void isDayScheduledOn_comparesStartDatePlusDayOffset() {
        Calendar now = Calendar.getInstance();
        now.set(2026, Calendar.DECEMBER, 8, 10, 0, 0);

        assertEquals(Boolean.TRUE, TripNavigationEngine.isDayScheduledOn("2026-12-08", 1, now));
        assertEquals(Boolean.TRUE, TripNavigationEngine.isDayScheduledOn("2026-12-07", 2, now));
        assertEquals(Boolean.TRUE, TripNavigationEngine.isDayScheduledOn("2026-12-31", 1,
                withDate(now, 2026, Calendar.DECEMBER, 31)));
        assertEquals(Boolean.TRUE, TripNavigationEngine.isDayScheduledOn("2026-12-31", 2,
                withDate(now, 2027, Calendar.JANUARY, 1)));
        assertEquals(Boolean.FALSE, TripNavigationEngine.isDayScheduledOn("2026-12-08", 2, now));
        assertEquals(Boolean.FALSE, TripNavigationEngine.isDayScheduledOn("2026-12-20", 1, now));
        assertNull(TripNavigationEngine.isDayScheduledOn("", 1, now));
        assertNull(TripNavigationEngine.isDayScheduledOn("besok", 1, now));
        assertNull(TripNavigationEngine.isDayScheduledOn(null, 1, now));
    }

    private static Calendar withDate(Calendar base, int year, int month, int day) {
        Calendar c = (Calendar) base.clone();
        c.set(year, month, day);
        return c;
    }
}
