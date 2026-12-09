package com.example.fp_cabs.domain;

import static org.junit.Assert.assertFalse;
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
}
