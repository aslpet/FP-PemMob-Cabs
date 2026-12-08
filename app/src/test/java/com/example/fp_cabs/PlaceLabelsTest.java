package com.example.fp_cabs;

import com.example.fp_cabs.util.PlaceLabels;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class PlaceLabelsTest {

    @Test
    public void combinesAreaAndCity_andStripsKotaPrefix() {
        PlaceLabels.Place p = PlaceLabels.fromParts("Gubeng", null, "Kota Surabaya", "Jawa Timur", -7.26, 112.75);
        assertEquals("Gubeng, Surabaya", p.label);
        assertEquals("Surabaya", p.city);
    }

    @Test
    public void prefersLocality_andDropsDuplicateArea() {
        PlaceLabels.Place p = PlaceLabels.fromParts("Malang", "Malang", "Kabupaten Malang", "Jawa Timur", -7.98, 112.63);
        assertEquals("Malang", p.label);
        assertEquals("Malang", p.city);
    }

    @Test
    public void fallsBackToProvince_thenCoordinates() {
        assertEquals("Jawa Timur", PlaceLabels.fromParts(null, " ", null, "Jawa Timur", 0, 0).label);

        PlaceLabels.Place none = PlaceLabels.fromParts(null, null, null, null, -7.265, 112.752);
        assertEquals("-7.26500, 112.75200", none.label);
        assertNull(none.city);
    }
}
