package com.example.fp_cabs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.example.fp_cabs.data.remote.TomTomApiClient;
import com.example.fp_cabs.domain.PlaceGeocodeMatcher;
import com.example.fp_cabs.model.GeocodedPlace;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class PlaceGeocodeMatcherTest {

    private static final double SBY_LAT = -7.2575;
    private static final double SBY_LNG = 112.7521;

    @Test
    public void rejectsMismatchedPoiNamesLikeCakNanForCakHar() {
        GeocodedPlace wrongPoi = new GeocodedPlace(
                "Soto Ayam Lamongan Cak Nan",
                "Jl. Mohammad Noer, Surabaya",
                -7.2100, 112.7800,
                "POI", "", "Surabaya", "ID"
        );
        GeocodedPlace rightPoi = new GeocodedPlace(
                "Soto Ayam Lamongan Cak Har",
                "Jl. Dr. Ir. H. Soekarno, Surabaya",
                -7.2890, 112.7820,
                "POI", "", "Surabaya", "ID"
        );

        assertNull(PlaceGeocodeMatcher.selectBestPlace(
                Collections.singletonList(wrongPoi),
                "Soto Ayam Lamongan Cak Har",
                "Surabaya",
                SBY_LAT, SBY_LNG
        ));

        GeocodedPlace picked = PlaceGeocodeMatcher.selectBestPlace(
                Arrays.asList(wrongPoi, rightPoi),
                "Soto Ayam Lamongan Cak Har",
                "Surabaya",
                SBY_LAT, SBY_LNG
        );
        assertNotNull(picked);
        assertEquals("Soto Ayam Lamongan Cak Har", picked.getName());
    }

    @Test
    public void rejectsWrongDistrictNameWiratnoForGebang() {
        GeocodedPlace wrong = new GeocodedPlace(
                "Sentra Kuliner Wiratno",
                "Jl. Ngadi, Surabaya",
                -7.2500, 112.7400,
                "POI", "", "Surabaya", "ID"
        );
        assertNull(PlaceGeocodeMatcher.selectBestPlace(
                Collections.singletonList(wrong),
                "Sentra Kuliner Gebang",
                "Surabaya",
                SBY_LAT, SBY_LNG
        ));
    }

    @Test
    public void rejectsDistantOutlierAndCityCenterGeography() {
        GeocodedPlace farAway = new GeocodedPlace(
                "Ciputra World",
                "Jakarta Selatan",
                -6.2240, 106.8240,
                "POI", "", "Jakarta", "ID"
        );
        GeocodedPlace cityCenter = new GeocodedPlace(
                "Surabaya",
                "Surabaya, Jawa Timur",
                SBY_LAT, SBY_LNG,
                "Geography", "Municipality", "Surabaya", "ID"
        );

        assertNull(PlaceGeocodeMatcher.selectBestPlace(
                Arrays.asList(farAway, cityCenter),
                "Ciputra World Surabaya",
                "Surabaya",
                SBY_LAT, SBY_LNG
        ));
    }

    @Test
    public void cleanQueryStripsActivityAndTravelPrefixes() {
        assertEquals("Ciputra World Surabaya",
                PlaceGeocodeMatcher.cleanQuery("Ice skating di Ciputra World Surabaya", "Surabaya"));
        assertEquals("Ciputra World Surabaya",
                PlaceGeocodeMatcher.cleanQuery("Makan siang sederhana di Ciputra World Surabaya", "Surabaya"));
        assertEquals("Ciputra World, Surabaya",
                PlaceGeocodeMatcher.cleanQuery("Perjalanan motor dari Keputih ke Ciputra World", "Surabaya"));
    }

    @Test
    public void parsesPhotonAndNominatimResults() {
        String photon = "{\"features\":[{\"geometry\":{\"coordinates\":[112.701,-7.291]},\"properties\":{\"name\":\"Ciputra World Surabaya\",\"street\":\"Jl. Mayjen Sungkono\",\"city\":\"Surabaya\",\"countrycode\":\"id\",\"type\":\"house\"}}]}";
        List<GeocodedPlace> photonPlaces = TomTomApiClient.parsePhotonResults(photon);
        assertEquals(1, photonPlaces.size());
        assertEquals("Ciputra World Surabaya", photonPlaces.get(0).getName());
        assertEquals(-7.291, photonPlaces.get(0).getLat(), 0.0001);

        String nominatim = "[{\"lat\":\"-7.289\",\"lon\":\"112.782\",\"name\":\"Soto Ayam Cak Har\",\"display_name\":\"Soto Ayam Cak Har, Surabaya, Indonesia\",\"category\":\"amenity\",\"type\":\"restaurant\",\"address\":{\"city\":\"Surabaya\",\"country_code\":\"id\"}}]";
        List<GeocodedPlace> nomPlaces = TomTomApiClient.parseNominatimResults(nominatim);
        assertEquals(1, nomPlaces.size());
        assertEquals("Soto Ayam Cak Har", nomPlaces.get(0).getName());
        assertEquals("ID", nomPlaces.get(0).getCountryCode());
    }

    @Test
    public void matchesIndonesianSpellingVariantsAndSingleTypo() {
        double jktLat = -6.1754;
        double jktLng = 106.8272;
        GeocodedPlace surapati = new GeocodedPlace(
                "Taman Surapati",
                "Jl. Taman Suropati, Menteng, Jakarta Pusat",
                -6.1994, 106.8326,
                "POI", "", "Jakarta", "ID"
        );
        GeocodedPlace pickedSuropati = PlaceGeocodeMatcher.selectBestPlace(
                Collections.singletonList(surapati),
                "Taman Suropati",
                "Jakarta Pusat",
                jktLat, jktLng
        );
        assertNotNull(pickedSuropati);
        assertEquals("Taman Surapati", pickedSuropati.getName());

        GeocodedPlace cikini = new GeocodedPlace(
                "Kedai Cikini",
                "Jl. Cikini Raya, Jakarta Pusat",
                -6.1895, 106.8388,
                "POI", "", "Jakarta", "ID"
        );
        GeocodedPlace pickedTjikini = PlaceGeocodeMatcher.selectBestPlace(
                Collections.singletonList(cikini),
                "Kedai Tjikini",
                "Jakarta Pusat",
                jktLat, jktLng
        );
        assertNotNull(pickedTjikini);
        assertEquals("Kedai Cikini", pickedTjikini.getName());

        assertEquals("Jakarta", PlaceGeocodeMatcher.stripIndonesianSubRegion("Jakarta Pusat"));
        assertEquals("Surabaya", PlaceGeocodeMatcher.stripIndonesianSubRegion("Kota Surabaya Timur"));
    }
}
