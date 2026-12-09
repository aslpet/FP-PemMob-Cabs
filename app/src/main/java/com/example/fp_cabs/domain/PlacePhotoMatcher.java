package com.example.fp_cabs.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Memutuskan apakah artikel Wikipedia memang membahas tempat yang sama dengan sebuah destinasi,
 * supaya foto yang tampil tidak salah tempat. Lebih baik tanpa foto daripada foto tempat lain.
 *
 * Aturan: semua kata penting di judul artikel harus ada di nama destinasi (atau sebaliknya; judul
 * boleh punya satu kata lebih kalau minimal dua kata sama), dan
 * kata yang sama itu harus memuat minimal satu kata yang bukan kata umum ("pasar", "taman",
 * "bakso", ...). Jadi "Pasar Atom" cocok dengan artikel "Pasar Atom", tapi tidak dengan artikel "Pasar".
 */
public final class PlacePhotoMatcher {

    /** Jarak maksimum artikel (kalau punya koordinat) dari destinasi. */
    public static final double MAX_DISTANCE_METERS = 5_000;

    private static final Set<String> STOPWORDS = new HashSet<>(Arrays.asList(
            "di", "dan", "ke", "yang", "the", "of", "and", "at", "in", "jl", "jalan"
    ));

    /** Kata umum yang sendirian tidak cukup untuk menganggap judul dan nama sama tempatnya. */
    private static final Set<String> GENERIC = new HashSet<>(Arrays.asList(
            "pasar", "taman", "masjid", "gereja", "klenteng", "vihara", "pura", "candi", "museum",
            "pantai", "gunung", "bukit", "danau", "air", "terjun", "kebun", "raya", "alun", "monumen",
            "tugu", "jembatan", "stasiun", "terminal", "bandara", "hotel", "mall", "plaza", "pusat",
            "perbelanjaan", "restoran", "rumah", "makan", "warung", "kafe", "cafe", "kedai", "depot",
            "kampung", "desa", "kota", "kabupaten", "wisata", "kawasan", "bakso", "sate", "soto",
            "rawon", "lontong", "balap", "nasi", "mie", "es", "krim", "pecel", "rujak", "kuliner",
            "jajanan", "oleh", "toko", "galeri", "teater", "gedung", "benteng", "kolam", "renang",
            "park", "beach", "market", "mosque", "church", "temple", "square", "station", "museum",
            "lama", "baru", "besar", "kecil", "utara", "selatan", "timur", "barat", "tengah",
            "indonesia", "jawa", "surabaya", "malang", "jakarta", "bandung", "yogyakarta", "bali"
    ));

    private PlacePhotoMatcher() {
    }

    public static boolean titleMatches(@NonNull String articleTitle, @NonNull String placeName) {
        Set<String> title = significantTokens(stripParenthetical(articleTitle));
        Set<String> name = significantTokens(placeName);
        if (title.isEmpty() || name.isEmpty()) return false;

        Set<String> shared = new HashSet<>(title);
        shared.retainAll(name);
        boolean nested = name.containsAll(title) || title.containsAll(name);
        // Judul resmi kadang punya satu kata tambahan ("Masjid Nasional Al-Akbar").
        boolean nearlyNested = shared.size() >= 2 && shared.size() >= title.size() - 1;
        if (!nested && !nearlyNested) return false;

        for (String token : shared) {
            if (!GENERIC.contains(token)) return true;
        }
        return false;
    }

    /**
     * Aturan ketat untuk nama file Wikimedia Commons ("File:Rawon Setan.jpg"), yang jauh lebih
     * beragam isinya: SEMUA kata di nama file (tanpa angka & ekstensi) harus ada di nama destinasi.
     * Jadi "File:2019 Mazda2 Hatchback, Pasar Atom.jpg" ditolak untuk destinasi "Pasar Atom".
     */
    public static boolean fileTitleMatches(@NonNull String fileTitle, @NonNull String placeName) {
        String bare = fileTitle.replaceFirst("(?i)^file:", "").replaceFirst("\\.[A-Za-z0-9]{2,5}$", "");
        Set<String> title = new LinkedHashSet<>();
        for (String token : significantTokens(stripParenthetical(bare))) {
            if (!token.matches("\\d+")) title.add(token);
        }
        Set<String> name = significantTokens(placeName);
        if (title.isEmpty() || !name.containsAll(title)) return false;
        for (String token : title) {
            if (!GENERIC.contains(token)) return true;
        }
        return false;
    }

    /**
     * Nama hidangan, dicocokkan ke nama tempat makan untuk foto ilustrasi kalau foto tempatnya
     * sendiri tidak ada. Frasa dua kata diletakkan lebih dulu supaya "lontong balap" menang atas "lontong".
     */
    private static final List<String> DISHES = Arrays.asList(
            "lontong balap", "lontong kupang", "lontong mie", "rujak cingur", "tahu tek", "tahu campur",
            "nasi goreng", "nasi pecel", "nasi campur", "nasi kuning", "nasi uduk", "nasi padang",
            "nasi krawu", "nasi bebek", "soto ayam", "soto daging", "soto betawi", "soto madura",
            "sate ayam", "sate kambing", "sate klopo", "sate padang", "mie ayam", "bakmi", "mie goreng",
            "bebek goreng", "ayam goreng", "ayam bakar", "ayam geprek", "ikan bakar", "es campur",
            "es krim", "es teler", "kue lapis", "pisang goreng", "martabak manis",
            "rawon", "soto", "sate", "bakso", "pecel", "rujak", "gudeg", "siomay", "batagor", "martabak",
            "gado gado", "ketoprak", "tahu", "tempe", "seafood", "kopi", "rendang", "gulai", "sop",
            "dimsum", "ramen", "sushi", "pizza", "burger", "roti", "kue", "donat", "bebek", "ayam"
    );

    /** Kata yang boleh menyertai nama hidangan di judul foto ilustrasi. */
    private static final Set<String> DISH_TITLE_EXTRAS = new HashSet<>(Arrays.asList(
            "indonesia", "indonesian", "jawa", "java", "timur", "east", "surabaya", "malang", "jakarta",
            "bandung", "yogyakarta", "jogja", "semarang", "solo", "bali", "madura", "khas", "food",
            "makanan", "dish", "street", "special", "spesial", "porsi", "sepiring", "semangkuk"
    ));

    /** Hidangan pertama yang disebut di nama tempat ("Lontong balap Pak Gendut" → "lontong balap"). */
    @Nullable
    public static String dishOf(@NonNull String placeName) {
        String padded = " " + String.join(" ", significantTokens(placeName)) + " ";
        for (String dish : DISHES) {
            if (padded.contains(" " + dish + " ")) return dish;
        }
        return null;
    }

    /**
     * Judul foto cocok sebagai ilustrasi [dish]: memuat semua kata hidangan, dan kata lainnya hanya
     * kata dari nama tempat atau kata pelengkap umum. "Lontong Balap" lolos; "Bumbu lontong balap"
     * dan "Soto Ayam #mataikan" tidak.
     */
    public static boolean dishTitleMatches(@NonNull String imageTitle, @NonNull String dish, @NonNull String placeName) {
        String bare = imageTitle.replaceFirst("(?i)^file:", "").replaceFirst("\\.[A-Za-z0-9]{2,5}$", "");
        Set<String> title = new LinkedHashSet<>();
        for (String token : significantTokens(stripParenthetical(bare))) {
            if (!token.matches("\\d+")) title.add(token);
        }
        Set<String> dishTokens = significantTokens(dish);
        if (dishTokens.isEmpty() || !title.containsAll(dishTokens)) return false;
        Set<String> allowed = new HashSet<>(dishTokens);
        allowed.addAll(significantTokens(placeName));
        allowed.addAll(DISH_TITLE_EXTRAS);
        return allowed.containsAll(title);
    }

    /** Huruf kecil, tanpa aksen/tanda baca, tanpa kata sambung. Urutan dipertahankan. */
    @NonNull
    static Set<String> significantTokens(@NonNull String text) {
        String folded = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
        Set<String> out = new LinkedHashSet<>();
        if (folded.isEmpty()) return out;
        for (String token : folded.split(" ")) {
            if (token.length() >= 2 && !STOPWORDS.contains(token)) out.add(token);
        }
        return out;
    }

    /** "Pasar Atom (Surabaya)" → "Pasar Atom". */
    @NonNull
    static String stripParenthetical(@NonNull String title) {
        return title.replaceAll("\\s*\\(.*?\\)\\s*", " ").trim();
    }
}
