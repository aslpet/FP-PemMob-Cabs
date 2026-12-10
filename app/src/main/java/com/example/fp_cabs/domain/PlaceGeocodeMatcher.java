package com.example.fp_cabs.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.fp_cabs.model.GeocodedPlace;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Membersihkan query nama tempat dari kata kerja aktivitas dan memvalidasi kandidat geocoding
 * berdasarkan kecocokan kata pembeda nama, tipe hasil (POI/alamat vs pusat kota), serta jarak
 * dari kota tujuan.
 */
public final class PlaceGeocodeMatcher {
    private static final double MIN_ACCEPT_SCORE = 35.0;
    private static final double MAX_CITY_RADIUS_METERS = 75_000.0;
    private static final double MAX_REGIONAL_RADIUS_METERS = 180_000.0;

    private static final Pattern PARENS_PATTERN = Pattern.compile("\\s*\\([^)]*\\)");
    private static final Pattern FROM_TO_PATTERN = Pattern.compile(
            "^(?:perjalanan(?:\\s+\\w+)?|berangkat|pulang|naik\\s+\\w+)\\s+dari\\s+(.+?)\\s+(?:ke|menuju)\\s+(.+)$",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PREFIX_PATTERN = Pattern.compile(
            "^(?:sarapan(?:\\s+(?:pagi|sederhana))*|makan(?:\\s+(?:siang|malam|pagi|sederhana))*|" +
                    "kulineran|kuliner|ice\\s+skating|skating|jalan-jalan(?:\\s+santai)?|" +
                    "kunjungi|mengunjungi|wisata|berwisata|mampir|hangout|nongkrong|" +
                    "belanja|berbelanja|check[-\\s]?in|menginap|istirahat|berangkat|pulang|menuju)" +
                    "(?:\\s+(?:sederhana|santai|seru|hemat))?\\s+(?:di|ke|dari)\\s+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Set<String> GENERIC_WORDS = new HashSet<>(Arrays.asList(
            "soto", "ayam", "lamongan", "warung", "wr", "rumah", "makan", "rm", "depot", "kedai",
            "bakso", "nasi", "mie", "mi", "rawon", "sate", "gule", "gado", "kafe", "cafe",
            "kopi", "coffee", "resto", "restoran", "restaurant", "sentra", "wisata", "kuliner",
            "taman", "park", "pasar", "masjid", "gereja", "pura", "vihara", "hotel", "penginapan",
            "mall", "mal", "plaza", "square", "center", "centre", "jalan", "jl", "jln", "gang",
            "gg", "no", "kota", "kabupaten", "kab", "kecamatan", "kec", "kelurahan", "kel",
            "daerah", "kawasan", "area", "di", "ke", "dari", "dan", "yang", "untuk", "atau",
            "indonesia", "jawa", "timur", "tengah", "barat", "utara", "selatan", "jatim", "jateng",
            "jabar", "dki", "bali", "surabaya", "malang", "jakarta", "bandung", "yogyakarta",
            "jogja", "semarang", "solo", "surakarta", "denpasar", "medan", "makassar", "sby", "mlg"
    ));

    private PlaceGeocodeMatcher() {
    }

    /**
     * Menghapus awalan aktivitas ("Makan siang di ...", "Berangkat dari ...") dan catatan dalam
     * tanda kurung supaya geocoder menerima nama lokasi fisiknya saja.
     */
    @NonNull
    public static String cleanQuery(@Nullable String rawName, @Nullable String city) {
        if (rawName == null) return "";
        String cleaned = PARENS_PATTERN.matcher(rawName.trim()).replaceAll("").trim();
        if (cleaned.isEmpty()) return "";

        Matcher fromTo = FROM_TO_PATTERN.matcher(cleaned);
        if (fromTo.matches()) {
            String target = fromTo.group(2);
            if (target != null && !target.trim().isEmpty()) {
                cleaned = target.trim();
            }
        }

        Matcher prefix = PREFIX_PATTERN.matcher(cleaned);
        if (prefix.find()) {
            String rest = cleaned.substring(prefix.end()).trim();
            if (!rest.isEmpty()) {
                cleaned = rest;
            }
        }

        if (city != null && !city.trim().isEmpty()) {
            String lowerClean = cleaned.toLowerCase(Locale.ROOT);
            String lowerCity = city.trim().toLowerCase(Locale.ROOT);
            if (!lowerClean.contains(lowerCity)) {
                return cleaned + ", " + city.trim();
            }
        }
        return cleaned;
    }

    @Nullable
    public static GeocodedPlace selectBestCity(
            @NonNull List<GeocodedPlace> candidates,
            @NonNull String cityQuery
    ) {
        if (candidates.isEmpty()) return null;
        List<String> queryTokens = tokenize(cityQuery);
        GeocodedPlace best = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (GeocodedPlace c : candidates) {
            if (c.getLat() == 0.0 && c.getLng() == 0.0) continue;
            double score = 0.0;
            String type = c.getType().toLowerCase(Locale.ROOT);
            if ("geography".equals(type)) {
                score += 40.0;
            } else if ("street".equals(type) || "cross street".equals(type)) {
                score += 5.0;
            }
            if ("ID".equalsIgnoreCase(c.getCountryCode())) {
                score += 25.0;
            }
            String combined = (c.getName() + " " + c.getFormattedAddress() + " " + c.getMunicipality())
                    .toLowerCase(Locale.ROOT);
            for (String tok : queryTokens) {
                if (combined.contains(tok)) {
                    score += 20.0;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = c;
            }
        }
        return best;
    }

    @Nullable
    public static GeocodedPlace selectBestPlace(
            @NonNull List<GeocodedPlace> candidates,
            @NonNull String expectedName,
            @Nullable String city,
            @Nullable Double cityLat,
            @Nullable Double cityLng
    ) {
        GeocodedPlace best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (GeocodedPlace c : candidates) {
            double score = scorePlaceCandidate(c, expectedName, city, cityLat, cityLng);
            if (score >= MIN_ACCEPT_SCORE && score > bestScore) {
                bestScore = score;
                best = c;
            }
        }
        return best;
    }

    /**
     * Menghitung skor kecocokan kandidat (mengembalikan nilai negatif jika kandidat harus ditolak).
     */
    public static double scorePlaceCandidate(
            @NonNull GeocodedPlace candidate,
            @NonNull String expectedName,
            @Nullable String city,
            @Nullable Double cityLat,
            @Nullable Double cityLng
    ) {
        if (candidate.getLat() == 0.0 && candidate.getLng() == 0.0) {
            return -1.0;
        }

        String candidateText = normalizeText(
                candidate.getName() + " " + candidate.getFormattedAddress() + " " + candidate.getMunicipality()
        );
        String candidateNameNorm = normalizeText(candidate.getName());
        String expectedClean = cleanQuery(expectedName, null);
        String expectedNorm = normalizeText(expectedClean);

        List<String> allExpectedTokens = tokenize(expectedClean);
        List<String> distinctive = extractDistinctiveTokens(allExpectedTokens, city);

        if (cityLat != null && cityLng != null) {
            double dist = GeoGeometryUtils.haversineDistanceMeters(
                    cityLat, cityLng, candidate.getLat(), candidate.getLng()
            );
            boolean mentionsMunicipality = !candidate.getMunicipality().isEmpty()
                    && expectedNorm.contains(normalizeText(candidate.getMunicipality()));
            double limit = mentionsMunicipality ? MAX_REGIONAL_RADIUS_METERS : MAX_CITY_RADIUS_METERS;
            if (dist > limit) {
                return -1.0;
            }
        }

        String type = candidate.getType().toLowerCase(Locale.ROOT);
        String entityType = candidate.getEntityType().toLowerCase(Locale.ROOT);
        if ("geography".equals(type)) {
            boolean isCityCenter = "municipality".equals(entityType)
                    || "countrysubdivision".equals(entityType)
                    || "country".equals(entityType);
            if (isCityCenter && !distinctive.isEmpty()) {
                return -1.0;
            }
        }

        // Cek kecocokan kata kunci pembeda (mencegah "Cak Har" cocok ke "Cak Nan", "Gebang" ke "Wiratno").
        List<String> candidateTokens = tokenize(candidateText);
        int matchedDistinctive = 0;
        if (!distinctive.isEmpty()) {
            for (String tok : distinctive) {
                if (containsTokenFuzzy(candidateText, candidateTokens, tok)) {
                    matchedDistinctive++;
                }
            }
            double ratio = (double) matchedDistinctive / distinctive.size();
            String lastDistinctive = distinctive.get(distinctive.size() - 1);
            boolean lastMatched = containsTokenFuzzy(candidateText, candidateTokens, lastDistinctive);
            if (ratio < 0.5) {
                return -1.0;
            }
            if (!lastMatched && ratio < 0.75) {
                return -1.0;
            }
        }

        double score = 0.0;
        if (!distinctive.isEmpty()) {
            score += 60.0 * ((double) matchedDistinctive / distinctive.size());
        } else {
            int matchedAll = 0;
            for (String tok : allExpectedTokens) {
                if (containsTokenFuzzy(candidateText, candidateTokens, tok)) {
                    matchedAll++;
                }
            }
            if (!allExpectedTokens.isEmpty() && matchedAll == 0) {
                return -1.0;
            }
            score += allExpectedTokens.isEmpty() ? 20.0 : 45.0 * ((double) matchedAll / allExpectedTokens.size());
        }

        if ("poi".equals(type)) {
            score += 25.0;
        } else if ("point address".equals(type) || "address range".equals(type)) {
            score += 15.0;
        } else if ("street".equals(type) || "cross street".equals(type)) {
            score += 8.0;
        } else if ("geography".equals(type)) {
            score += 4.0;
        }

        if (!expectedNorm.isEmpty() && candidateNameNorm.contains(expectedNorm)) {
            score += 25.0;
        }

        if (city != null && !city.trim().isEmpty()) {
            for (String cityTok : tokenize(city)) {
                if (containsToken(candidateText, cityTok)) {
                    score += 8.0;
                    break;
                }
            }
        }

        if (cityLat != null && cityLng != null) {
            double distKm = GeoGeometryUtils.haversineDistanceMeters(
                    cityLat, cityLng, candidate.getLat(), candidate.getLng()
            ) / 1000.0;
            score += Math.max(0.0, 15.0 - distKm * 0.3);
        }

        return score;
    }

    /** Memeriksa apakah nama stop cocok dengan label titik awal GPS. */
    public static boolean matchesStartLabel(@Nullable String stopName, @Nullable String startLabel) {
        if (stopName == null || startLabel == null) return false;
        String cleanStop = normalizeText(cleanQuery(stopName, null));
        String cleanStart = normalizeText(startLabel);
        if (cleanStop.isEmpty() || cleanStart.isEmpty()) return false;
        String lowerRaw = stopName.toLowerCase(Locale.ROOT);
        boolean isStartOrReturn = lowerRaw.contains("berangkat") || lowerRaw.contains("pulang")
                || lowerRaw.contains("titik awal") || lowerRaw.contains("lokasi");
        if (!isStartOrReturn && !cleanStop.equals(cleanStart)) {
            return false;
        }
        List<String> startTokens = extractDistinctiveTokens(tokenize(cleanStart), null);
        if (startTokens.isEmpty()) {
            startTokens = tokenize(cleanStart);
        }
        int hits = 0;
        for (String tok : startTokens) {
            if (containsToken(cleanStop, tok)) {
                hits++;
            }
        }
        return !startTokens.isEmpty() && hits > 0 && (double) hits / startTokens.size() >= 0.5;
    }

    @NonNull
    static List<String> extractDistinctiveTokens(@NonNull List<String> tokens, @Nullable String city) {
        Set<String> cityTokens = city != null ? new HashSet<>(tokenize(city)) : new HashSet<>();
        List<String> result = new ArrayList<>();
        for (String tok : tokens) {
            if (tok.length() <= 1) continue;
            if (GENERIC_WORDS.contains(tok) || cityTokens.contains(tok)) continue;
            result.add(tok);
        }
        return result;
    }

    @NonNull
    static List<String> tokenize(@Nullable String input) {
        String norm = normalizeText(input);
        if (norm.isEmpty()) return new ArrayList<>();
        String[] parts = norm.split("\\s+");
        List<String> out = new ArrayList<>();
        for (String p : parts) {
            if (!p.isEmpty()) out.add(p);
        }
        return out;
    }

    @NonNull
    static String normalizeText(@Nullable String input) {
        if (input == null) return "";
        return input.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
    }

    private static boolean containsToken(@NonNull String normalizedHaystack, @NonNull String token) {
        if (normalizedHaystack.isEmpty() || token.isEmpty()) return false;
        String padded = " " + normalizedHaystack + " ";
        return padded.contains(" " + token + " ");
    }

    private static boolean containsTokenFuzzy(
            @NonNull String normalizedHaystack,
            @NonNull List<String> haystackTokens,
            @NonNull String token
    ) {
        if (containsToken(normalizedHaystack, token)) {
            return true;
        }
        String normTok = normalizeIndonesianSpelling(token);
        for (String cand : haystackTokens) {
            String normCand = normalizeIndonesianSpelling(cand);
            if (normCand.equals(normTok)) {
                return true;
            }
            if (normTok.length() >= 5 && normCand.length() >= 5
                    && Math.abs(normTok.length() - normCand.length()) <= 1
                    && editDistanceAtMostOne(normTok, normCand)) {
                return true;
            }
        }
        return false;
    }

    @NonNull
    private static String normalizeIndonesianSpelling(@NonNull String token) {
        return token.replace("oe", "u")
                .replace("dj", "j")
                .replace("tj", "c");
    }

    private static boolean editDistanceAtMostOne(@NonNull String a, @NonNull String b) {
        int lenA = a.length();
        int lenB = b.length();
        if (Math.abs(lenA - lenB) > 1) return false;
        if (lenA == lenB) {
            int diffs = 0;
            for (int i = 0; i < lenA; i++) {
                if (a.charAt(i) != b.charAt(i) && ++diffs > 1) return false;
            }
            return true;
        }
        String shorter = lenA < lenB ? a : b;
        String longer = lenA < lenB ? b : a;
        int i = 0, j = 0;
        boolean skipped = false;
        while (i < shorter.length() && j < longer.length()) {
            if (shorter.charAt(i) == longer.charAt(j)) {
                i++;
                j++;
            } else if (!skipped) {
                skipped = true;
                j++;
            } else {
                return false;
            }
        }
        return true;
    }

    /** Menghapus embel-embel arah/administratif kota (mis. "Jakarta Pusat" -> "Jakarta"). */
    @NonNull
    public static String stripIndonesianSubRegion(@Nullable String city) {
        if (city == null) return "";
        String cleaned = city.trim()
                .replaceFirst("(?i)^(?:kota|kabupaten|kab\\.?)\\s+", "")
                .replaceFirst("(?i)\\s+(?:pusat|selatan|utara|timur|barat)$", "")
                .trim();
        return cleaned.isEmpty() ? city.trim() : cleaned;
    }
}
