package com.example.fp_cabs;

import static org.junit.Assert.assertEquals;

import com.example.fp_cabs.domain.PlaceCategory;

import org.junit.Test;

public class PlaceCategoryTest {

    @Test
    public void exactLabelsMapToTheirCategory() {
        for (PlaceCategory c : PlaceCategory.values()) {
            assertEquals(c, PlaceCategory.classify(c.label, ""));
        }
    }

    @Test
    public void freeTextCategoriesFromOlderItineraries() {
        assertEquals(PlaceCategory.FOOD, PlaceCategory.classify("Wisata Kuliner", "X"));
        assertEquals(PlaceCategory.NATURE, PlaceCategory.classify("Pantai", "X"));
        assertEquals(PlaceCategory.CULTURE, PlaceCategory.classify("Museum Sejarah", "X"));
        assertEquals(PlaceCategory.CAFE, PlaceCategory.classify("Coffee shop", "X"));
        assertEquals(PlaceCategory.ENTERTAINMENT, PlaceCategory.classify("Taman Bermain", "X"));
    }

    @Test
    public void genericCategoryFallsBackToPlaceName() {
        assertEquals(PlaceCategory.TRANSPORT, PlaceCategory.classify("Wisata", "Bandara Internasional Juanda"));
        assertEquals(PlaceCategory.FOOD, PlaceCategory.classify("Wisata", "Rawon Setan Embong Malang"));
        assertEquals(PlaceCategory.SHOPPING, PlaceCategory.classify("", "Pusat Oleh-Oleh Bu Rudy"));
        assertEquals(PlaceCategory.ATTRACTION, PlaceCategory.classify(null, "Tunjungan"));
    }

    @Test
    public void keywordMustBeAWholeWord() {
        // "bar" tidak boleh cocok dengan "barat".
        assertEquals(PlaceCategory.ATTRACTION, PlaceCategory.classify("Wisata", "Alun-alun Barat"));
    }
}
