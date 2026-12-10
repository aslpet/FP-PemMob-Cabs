package com.example.fp_cabs;

import static org.junit.Assert.assertEquals;

import com.example.fp_cabs.domain.StopClusterer;
import com.example.fp_cabs.model.StopStatus;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class StopClustererTest {

    @Test
    public void groupsCoLocatedAndNearbyScreenStopsWhileKeepingDistantStopsSeparate() {
        List<StopClusterer.Item> items = Arrays.asList(
                new StopClusterer.Item(1, StopStatus.DONE, -7.2910, 112.7010, 100f, 100f),
                new StopClusterer.Item(2, StopStatus.ACTIVE, -7.2911, 112.7011, 112f, 105f),
                new StopClusterer.Item(3, StopStatus.UPCOMING, -7.2910, 112.7010, 118f, 108f),
                new StopClusterer.Item(4, StopStatus.UPCOMING, -7.2575, 112.7521, 500f, 500f)
        );

        List<StopClusterer.Cluster> clusters = StopClusterer.cluster(items, 42f, 50.0);
        assertEquals(2, clusters.size());
        assertEquals(3, clusters.get(0).items.size());
        assertEquals("1:DONE,2:ACTIVE,3:UPCOMING", clusters.get(0).key);
        assertEquals(1, clusters.get(1).items.size());
        assertEquals(4, clusters.get(1).items.get(0).stopOrder);
    }
}
