package com.example.fp_cabs;

import com.example.fp_cabs.util.Formatters;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class FormattersTest {

    @Test
    public void rupiah_usesDotThousandsSeparator() {
        assertEquals("Rp0", Formatters.rupiah(0));
        assertEquals("Rp500", Formatters.rupiah(500));
        assertEquals("Rp60.000", Formatters.rupiah(60000));
        assertEquals("Rp1.250.000", Formatters.rupiah(1250000));
        assertEquals("-Rp15.000", Formatters.rupiah(-15000));
    }

    @Test
    public void distance_switchesUnitAndUsesDecimalComma() {
        assertEquals("0 m", Formatters.distance(0));
        assertEquals("850 m", Formatters.distance(850));
        assertEquals("1,0 km", Formatters.distance(1000));
        assertEquals("3,4 km", Formatters.distance(3400));
        assertEquals("152 km", Formatters.distance(152_000));
        assertEquals("1.250 km", Formatters.distance(1_250_000));
    }

    @Test
    public void duration_showsHoursAndMinutes() {
        assertEquals("0 mnt", Formatters.duration(0));
        assertEquals("45 mnt", Formatters.duration(45));
        assertEquals("1 jam", Formatters.duration(60));
        assertEquals("1 jam 20 mnt", Formatters.duration(80));
    }

    @Test
    public void transportMode_translatesKnownCodes() {
        assertEquals("Motor", Formatters.transportMode("motorcycle"));
        assertEquals("Mobil", Formatters.transportMode("drive"));
        assertEquals("Jalan kaki", Formatters.transportMode("walk"));
        assertEquals("Sepeda", Formatters.transportMode("bicycle"));
        assertEquals("Transportasi umum", Formatters.transportMode("transit"));
        assertEquals("", Formatters.transportMode(null));
        assertEquals("hoverboard", Formatters.transportMode("hoverboard"));
    }
}
