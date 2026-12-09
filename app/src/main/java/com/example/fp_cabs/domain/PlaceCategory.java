package com.example.fp_cabs.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * Kelompok kategori tempat untuk ikon & warna di UI.
 *
 * <p>Field {@code category} di {@code ItineraryStop} berisi teks bebas dari Gemini (itinerary lama
 * bisa berisi apa saja, mis. "Wisata Kuliner", "Pantai"). {@link #classify} memetakannya ke salah
 * satu kelompok, dengan cadangan memeriksa nama tempat kalau kategorinya tidak dikenali.
 */
public enum PlaceCategory {
    FOOD("Kuliner"),
    CAFE("Kafe"),
    NATURE("Alam"),
    CULTURE("Budaya"),
    SHOPPING("Belanja"),
    ENTERTAINMENT("Hiburan"),
    LODGING("Penginapan"),
    TRANSPORT("Transportasi"),
    ATTRACTION("Wisata");

    /** Nama kategori yang diminta dari Gemini; sama dengan isi prompt di GeminiApiClient. */
    @NonNull
    public final String label;

    PlaceCategory(@NonNull String label) {
        this.label = label;
    }

    /** Daftar label untuk prompt: "Kuliner, Kafe, ..., Wisata". */
    @NonNull
    public static String promptList() {
        StringBuilder sb = new StringBuilder();
        for (PlaceCategory c : values()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(c.label);
        }
        return sb.toString();
    }

    // Urutan penting: yang lebih spesifik dicek dulu (mis. "kafe" sebelum "kuliner/makan",
    // "bandara" sebelum yang lain, "pantai" sebelum "wisata").
    private static final Object[][] KEYWORDS = {
            {TRANSPORT, new String[]{"transport", "transportasi", "bandara", "airport", "stasiun", "station", "terminal",
                    "pelabuhan", "harbor", "harbour", "bus", "kereta", "mrt", "lrt", "krl"}},
            {LODGING, new String[]{"penginapan", "hotel", "hostel", "villa", "resort", "homestay",
                    "guest house", "guesthouse", "inap", "lodging"}},
            {CAFE, new String[]{"kafe", "cafe", "café", "kopi", "coffee", "kedai kopi", "tea house",
                    "dessert", "bakery", "roti", "es krim", "gelato"}},
            {FOOD, new String[]{"kuliner", "makan", "food", "restoran", "restaurant", "rumah makan",
                    "warung", "depot", "sate", "bakso", "soto", "rawon", "nasi", "mie", "seafood",
                    "lontong", "pecel", "angkringan", "street food", "jajan"}},
            {NATURE, new String[]{"alam", "nature", "pantai", "beach", "gunung", "mountain", "taman",
                    "park", "danau", "lake", "air terjun", "waterfall", "kebun", "hutan", "bukit",
                    "pulau", "goa", "gua", "telaga", "sungai"}},
            {CULTURE, new String[]{"budaya", "culture", "museum", "sejarah", "history", "heritage",
                    "candi", "temple", "keraton", "kraton", "masjid", "mosque", "gereja", "church",
                    "klenteng", "pura", "monumen", "monument", "galeri", "gallery", "religi",
                    "benteng", "makam", "tugu", "seni", "art"}},
            {SHOPPING, new String[]{"belanja", "shopping", "mall", "pasar", "market", "plaza",
                    "butik", "boutique", "outlet", "toko", "store", "square", "oleh", "souvenir"}},
            {ENTERTAINMENT, new String[]{"hiburan", "entertainment", "bioskop", "cinema", "karaoke",
                    "taman bermain", "theme park", "kebun binatang", "zoo", "aquarium", "akuarium",
                    "waterpark", "konser", "bar", "club", "rekreasi"}},
            {ATTRACTION, new String[]{"wisata", "attraction", "landmark", "spot", "tour"}},
    };

    /**
     * @param category isi field category (boleh null/kosong)
     * @param name     nama tempat, dipakai kalau kategori tidak dikenali
     */
    @NonNull
    public static PlaceCategory classify(@Nullable String category, @Nullable String name) {
        PlaceCategory fromCategory = match(category);
        if (fromCategory != null && fromCategory != ATTRACTION) return fromCategory;
        // "Wisata" terlalu umum: nama tempat sering lebih jelas ("Pantai Kuta", "Rawon Setan").
        PlaceCategory fromName = match(name);
        if (fromName != null) return fromName;
        return ATTRACTION;
    }

    @Nullable
    private static PlaceCategory match(@Nullable String text) {
        if (text == null) return null;
        String t = text.trim().toLowerCase(Locale.ROOT);
        if (t.isEmpty()) return null;
        // Label resmi (yang diminta di prompt) langsung dikenali.
        for (PlaceCategory c : values()) {
            if (t.equals(c.label.toLowerCase(Locale.ROOT))) return c;
        }
        // "taman bermain" harus jadi hiburan, bukan alam.
        if (t.contains("taman bermain") || t.contains("theme park")) return ENTERTAINMENT;
        for (Object[] row : KEYWORDS) {
            for (String kw : (String[]) row[1]) {
                if (containsWord(t, kw)) return (PlaceCategory) row[0];
            }
        }
        return null;
    }

    /** Cocok kalau kata kunci berdiri sendiri (bukan potongan kata lain, mis. "bar" di "barat"). */
    private static boolean containsWord(@NonNull String text, @NonNull String keyword) {
        int from = 0;
        while (true) {
            int i = text.indexOf(keyword, from);
            if (i < 0) return false;
            int end = i + keyword.length();
            boolean startOk = i == 0 || !Character.isLetterOrDigit(text.charAt(i - 1));
            boolean endOk = end == text.length() || !Character.isLetterOrDigit(text.charAt(end));
            if (startOk && endOk) return true;
            from = i + 1;
        }
    }
}
