package com.example.fp_cabs.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PlacePhotoMatcherTest {

    @Test
    public void exactAndParentheticalTitlesMatch() {
        assertTrue(PlacePhotoMatcher.titleMatches("Pasar Atom", "Pasar Atom"));
        assertTrue(PlacePhotoMatcher.titleMatches("Tugu Pahlawan (Surabaya)", "Tugu Pahlawan"));
        assertTrue(PlacePhotoMatcher.titleMatches("Masjid Nasional Al-Akbar", "Masjid Al-Akbar Surabaya"));
    }

    @Test
    public void genericOnlyTitlesAreRejected() {
        // Artikel umum tentang "pasar" atau "rawon" bukan foto tempat yang dimaksud.
        assertFalse(PlacePhotoMatcher.titleMatches("Pasar", "Pasar Atom"));
        assertFalse(PlacePhotoMatcher.titleMatches("Rawon", "Rawon Setan"));
        assertFalse(PlacePhotoMatcher.titleMatches("Lontong balap", "Lontong Balap Pak Gendut"));
    }

    @Test
    public void unrelatedTitlesAreRejected() {
        assertFalse(PlacePhotoMatcher.titleMatches("Pasar Turi", "Pasar Atom"));
        assertFalse(PlacePhotoMatcher.titleMatches("Gedung Grahadi", "Pasar Genteng"));
        assertFalse(PlacePhotoMatcher.titleMatches("", "Pasar Atom"));
    }

    @Test
    public void commonsFileTitlesUseStrictRule() {
        assertTrue(PlacePhotoMatcher.fileTitleMatches("File:Rawon Setan.jpg", "Rawon Setan"));
        assertTrue(PlacePhotoMatcher.fileTitleMatches("File:Rawon Setan II.jpg", "Rawon Setan II"));
        assertFalse(PlacePhotoMatcher.fileTitleMatches(
                "File:2019 Mazda2 Hatchback (rear), Pasar Atom, North Surabaya.jpg", "Pasar Atom"));
        assertFalse(PlacePhotoMatcher.fileTitleMatches("File:Bumbu Rawon.jpg", "Rawon Setan"));
        assertFalse(PlacePhotoMatcher.fileTitleMatches("File:Pasar Genteng te Soerabaja, KITLV 5294.tiff", "Pasar Genteng"));
    }

    @Test
    public void dishIsTakenFromPlaceName() {
        assertEquals("lontong balap", PlacePhotoMatcher.dishOf("Lontong balap Pak Gendut"));
        assertEquals("rawon", PlacePhotoMatcher.dishOf("Rawon Setan"));
        assertEquals("soto ayam", PlacePhotoMatcher.dishOf("Soto Ayam Ambengan Pak Sadi"));
        assertNull(PlacePhotoMatcher.dishOf("Pasar Atom"));
        assertNull(PlacePhotoMatcher.dishOf("Tugu Pahlawan"));
    }

    @Test
    public void dishIllustrationTitlesAreStrict() {
        String place = "Lontong balap Pak Gendut";
        assertTrue(PlacePhotoMatcher.dishTitleMatches("Lontong Balap", "lontong balap", place));
        assertTrue(PlacePhotoMatcher.dishTitleMatches("20170125 105849283 Lontong balap", "lontong balap", place));
        assertTrue(PlacePhotoMatcher.dishTitleMatches("Lontong Balap khas Surabaya", "lontong balap", place));
        assertFalse(PlacePhotoMatcher.dishTitleMatches("BUMBU LONTONG BALAP", "lontong balap", place));
        assertFalse(PlacePhotoMatcher.dishTitleMatches("Lontong Mie", "lontong balap", place));
        assertTrue(PlacePhotoMatcher.dishTitleMatches("Soto Ayam Ambengan", "soto ayam", "Soto Ayam Ambengan Pak Sadi"));
        assertFalse(PlacePhotoMatcher.dishTitleMatches("Soto Ayam Ambengan #mataikan", "soto ayam", "Soto Ayam Ambengan Pak Sadi"));
    }
}
