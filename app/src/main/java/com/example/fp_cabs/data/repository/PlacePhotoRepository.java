package com.example.fp_cabs.data.repository;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.fp_cabs.domain.GeoGeometryUtils;
import com.example.fp_cabs.domain.PlacePhotoMatcher;
import com.example.fp_cabs.util.AppExecutors;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Foto tempat untuk kartu jadwal dan detail destinasi. Semua sumbernya gratis tanpa API key, jadi
 * tidak lewat proxy. Urutan pencarian:
 * <ol>
 *   <li>Artikel Wikipedia (id, lalu en) tentang tempat itu.</li>
 *   <li>File Wikimedia Commons yang namanya persis nama tempat.</li>
 *   <li>Openverse (gabungan foto berlisensi Creative Commons dari Flickr dan situs lain) dengan
 *       nama tempat.</li>
 *   <li>Kalau tempat makan dan fotonya tetap tidak ada: foto <em>ilustrasi hidangannya</em> dari
 *       Openverse (mis. foto lontong balap untuk "Lontong balap Pak Gendut"), ditandai di kredit.</li>
 * </ol>
 *
 * Hasil disimpan di SharedPreferences, termasuk "tidak ada foto", supaya sumber-sumber itu tidak
 * ditanya ulang setiap kali layar dibuka. Gambarnya sendiri di-cache oleh Coil.
 */
public final class PlacePhotoRepository {
    private static final String TAG = "PlacePhotoRepository";
    /** v2: hasil "tidak ada foto" dari versi yang hanya memakai Wikipedia tidak dipakai lagi. */
    private static final String PREFS = "place_photos_v2";
    private static final String CREDIT_SUFFIX = "|credit";
    private static final String NONE = "-";
    /** Wikimedia meminta User-Agent yang menjelaskan aplikasinya. */
    public static final String USER_AGENT = "CabsTravelPlanner/1.0 (Android; student project)";
    private static final String[] WIKIS = {"id.wikipedia.org", "en.wikipedia.org"};

    public interface Callback {
        /** @param url URL foto, atau null kalau tempat ini tidak punya foto yang cocok. */
        void onResult(@Nullable String url);
    }

    private final SharedPreferences prefs;
    private final AppExecutors executors;
    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build();
    private final Map<String, String> memory = new ConcurrentHashMap<>();
    private final Map<String, List<Callback>> inFlight = new ConcurrentHashMap<>();

    public PlacePhotoRepository(@NonNull Context context, @NonNull AppExecutors executors) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.executors = executors;
    }

    @NonNull
    public static String keyFor(@NonNull String name, double lat, double lng) {
        return name.trim().toLowerCase(Locale.ROOT) + "|"
                + String.format(Locale.ROOT, "%.3f,%.3f", lat, lng);
    }

    /**
     * Hasil yang sudah diketahui tanpa ke jaringan: URL, "" (sudah dicek, tidak ada foto),
     * atau null (belum pernah dicek).
     */
    @Nullable
    public String peek(@NonNull String name, double lat, double lng) {
        String key = keyFor(name, lat, lng);
        String cached = memory.get(key);
        if (cached == null) {
            cached = prefs.getString(key, null);
            if (cached != null) memory.put(key, cached);
        }
        if (cached == null) return null;
        return NONE.equals(cached) ? "" : cached;
    }

    /**
     * Kredit foto yang sudah ditemukan ("Foto: Nama · CC BY 2.0 · Flickr"), atau null kalau tidak
     * perlu/tidak ada. Foto ilustrasi hidangan diawali "Ilustrasi".
     */
    @Nullable
    public String peekCredit(@NonNull String name, double lat, double lng) {
        String credit = prefs.getString(keyFor(name, lat, lng) + CREDIT_SUFFIX, null);
        return credit == null || credit.isEmpty() ? null : credit;
    }

    /** Cari foto di background; [callback] dipanggil di main thread. */
    public void find(@NonNull String name, double lat, double lng, @NonNull Callback callback) {
        String known = peek(name, lat, lng);
        if (known != null) {
            callback.onResult(known.isEmpty() ? null : known);
            return;
        }
        String key = keyFor(name, lat, lng);
        List<Callback> waiting = inFlight.get(key);
        if (waiting != null) {
            waiting.add(callback);
            return;
        }
        List<Callback> list = new ArrayList<>();
        list.add(callback);
        inFlight.put(key, list);

        executors.io().execute(() -> {
            String url = null;
            String credit = null;
            boolean reachable = true;
            try {
                for (String wiki : WIKIS) {
                    url = lookup(wiki, name, lat, lng);
                    if (url != null) break;
                }
                if (url == null) url = lookupCommons(name);
                if (url != null) {
                    credit = "Foto: Wikimedia";
                } else {
                    String[] found = lookupOpenverse(name, name, null);
                    if (found == null) {
                        String dish = PlacePhotoMatcher.dishOf(name);
                        if (dish != null) found = lookupOpenverse(dish, name, dish);
                    }
                    if (found != null) {
                        url = found[0];
                        credit = found[1];
                    }
                }
            } catch (Exception e) {
                // Jaringan bermasalah: jangan simpan "tidak ada foto", coba lagi lain kali.
                reachable = false;
                Log.w(TAG, "Photo lookup failed for " + name + ": " + e.getMessage());
            }
            if (reachable) {
                String stored = url != null ? url : NONE;
                memory.put(key, stored);
                prefs.edit()
                        .putString(key, stored)
                        .putString(key + CREDIT_SUFFIX, credit != null ? credit : "")
                        .apply();
            }
            String result = url;
            executors.runOnMain(() -> {
                List<Callback> done = inFlight.remove(key);
                if (done != null) {
                    for (Callback c : done) c.onResult(result);
                }
            });
        });
    }

    @Nullable
    private String lookup(@NonNull String host, @NonNull String name, double lat, double lng) throws Exception {
        HttpUrl url = new HttpUrl.Builder()
                .scheme("https")
                .host(host)
                .addPathSegments("w/api.php")
                .addQueryParameter("action", "query")
                .addQueryParameter("format", "json")
                .addQueryParameter("formatversion", "2")
                .addQueryParameter("generator", "search")
                .addQueryParameter("gsrsearch", name)
                .addQueryParameter("gsrnamespace", "0")
                .addQueryParameter("gsrlimit", "5")
                .addQueryParameter("prop", "pageimages|coordinates")
                .addQueryParameter("piprop", "thumbnail")
                .addQueryParameter("pithumbsize", "640")
                .addQueryParameter("redirects", "1")
                .build();
        Request request = new Request.Builder().url(url).header("User-Agent", USER_AGENT).build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IllegalStateException("HTTP " + response.code());
            }
            JsonObject root = JsonParser.parseString(response.body().string()).getAsJsonObject();
            JsonObject query = root.has("query") ? root.getAsJsonObject("query") : null;
            if (query == null || !query.has("pages")) return null;

            JsonArray pages = query.getAsJsonArray("pages");
            JsonObject best = null;
            int bestIndex = Integer.MAX_VALUE;
            for (JsonElement el : pages) {
                JsonObject page = el.getAsJsonObject();
                if (!page.has("thumbnail") || !page.has("title")) continue;
                if (!PlacePhotoMatcher.titleMatches(page.get("title").getAsString(), name)) continue;
                if (!closeEnough(page, lat, lng)) continue;
                int index = page.has("index") ? page.get("index").getAsInt() : Integer.MAX_VALUE - 1;
                if (index < bestIndex) {
                    best = page;
                    bestIndex = index;
                }
            }
            if (best == null) return null;
            return best.getAsJsonObject("thumbnail").get("source").getAsString();
        }
    }

    /**
     * Cadangan: foto di Wikimedia Commons yang nama filenya persis nama tempat (mis. "Rawon Setan.jpg").
     * Banyak tempat makan punya foto di sini walau tidak punya artikel.
     */
    @Nullable
    private String lookupCommons(@NonNull String name) throws Exception {
        HttpUrl url = new HttpUrl.Builder()
                .scheme("https")
                .host("commons.wikimedia.org")
                .addPathSegments("w/api.php")
                .addQueryParameter("action", "query")
                .addQueryParameter("format", "json")
                .addQueryParameter("formatversion", "2")
                .addQueryParameter("generator", "search")
                .addQueryParameter("gsrsearch", name)
                .addQueryParameter("gsrnamespace", "6")
                .addQueryParameter("gsrlimit", "8")
                .addQueryParameter("prop", "imageinfo")
                .addQueryParameter("iiprop", "url|mime")
                .addQueryParameter("iiurlwidth", "640")
                .build();
        Request request = new Request.Builder().url(url).header("User-Agent", USER_AGENT).build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IllegalStateException("HTTP " + response.code());
            }
            JsonObject root = JsonParser.parseString(response.body().string()).getAsJsonObject();
            JsonObject query = root.has("query") ? root.getAsJsonObject("query") : null;
            if (query == null || !query.has("pages")) return null;
            String best = null;
            int bestIndex = Integer.MAX_VALUE;
            for (JsonElement el : query.getAsJsonArray("pages")) {
                JsonObject page = el.getAsJsonObject();
                if (!page.has("title") || !page.has("imageinfo")) continue;
                if (!PlacePhotoMatcher.fileTitleMatches(page.get("title").getAsString(), name)) continue;
                JsonArray infos = page.getAsJsonArray("imageinfo");
                if (infos.isEmpty()) continue;
                JsonObject info = infos.get(0).getAsJsonObject();
                String mime = info.has("mime") ? info.get("mime").getAsString() : "";
                if (!mime.equals("image/jpeg") && !mime.equals("image/png") && !mime.equals("image/webp")) continue;
                String thumb = info.has("thumburl") ? info.get("thumburl").getAsString()
                        : info.has("url") ? info.get("url").getAsString() : null;
                int index = page.has("index") ? page.get("index").getAsInt() : Integer.MAX_VALUE - 1;
                if (thumb != null && index < bestIndex) {
                    best = thumb;
                    bestIndex = index;
                }
            }
            return best;
        }
    }

    /**
     * Cari di Openverse. Tanpa [dish]: judul foto harus memenuhi aturan ketat nama tempat. Dengan
     * [dish]: judul harus menyebut hidangan itu (lihat {@link PlacePhotoMatcher#dishTitleMatches}).
     *
     * @return {url thumbnail, kredit}, atau null.
     */
    @Nullable
    private String[] lookupOpenverse(@NonNull String query, @NonNull String placeName, @Nullable String dish)
            throws Exception {
        HttpUrl url = new HttpUrl.Builder()
                .scheme("https")
                .host("api.openverse.org")
                .addPathSegments("v1/images/")
                .addQueryParameter("q", query)
                .addQueryParameter("page_size", "20")
                .addQueryParameter("mature", "false")
                .build();
        Request request = new Request.Builder().url(url).header("User-Agent", USER_AGENT).build();
        try (Response response = client.newCall(request).execute()) {
            if (response.code() == 429) {
                // Batas permintaan anonim habis: anggap gagal jaringan supaya dicoba lagi nanti.
                throw new IllegalStateException("Openverse rate limited");
            }
            if (!response.isSuccessful() || response.body() == null) {
                throw new IllegalStateException("HTTP " + response.code());
            }
            JsonObject root = JsonParser.parseString(response.body().string()).getAsJsonObject();
            if (!root.has("results")) return null;
            for (JsonElement el : root.getAsJsonArray("results")) {
                JsonObject item = el.getAsJsonObject();
                String title = stringOf(item, "title");
                String thumb = imageUrlOf(item);
                if (title == null || thumb == null) continue;
                boolean matches = dish == null
                        ? PlacePhotoMatcher.fileTitleMatches(title, placeName)
                        : PlacePhotoMatcher.dishTitleMatches(title, dish, placeName);
                if (!matches) continue;
                return new String[]{thumb, creditOf(item, dish != null)};
            }
            return null;
        }
    }

    /**
     * URL gambar yang bisa langsung dimuat. Thumbnail Openverse kadang gagal (HTTP 424), jadi foto
     * Wikimedia dibuat thumbnail-nya langsung dari Commons dan foto Flickr dipakai apa adanya
     * (ukurannya sudah wajar).
     */
    @Nullable
    private static String imageUrlOf(@NonNull JsonObject item) {
        String original = stringOf(item, "url");
        if (original != null) {
            String lower = original.toLowerCase(Locale.ROOT);
            boolean raster = lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                    || lower.endsWith(".png") || lower.endsWith(".webp");
            String commons = "upload.wikimedia.org/wikipedia/commons/";
            int at = original.indexOf(commons);
            if (at >= 0) {
                if (!raster || original.contains("/thumb/")) return null;
                // Commons tidak membuat thumbnail yang lebih besar dari aslinya.
                if (item.has("width") && !item.get("width").isJsonNull()
                        && item.get("width").getAsInt() <= 960) {
                    return original;
                }
                String path = original.substring(at + commons.length()); // c/c0/Nama.jpg
                String file = path.substring(path.lastIndexOf('/') + 1);
                return original.substring(0, at) + commons + "thumb/" + path + "/960px-" + file;
            }
            if (original.contains("staticflickr.com") && raster) return original;
        }
        return stringOf(item, "thumbnail");
    }

    /** "Ilustrasi · Foto: Nama · CC BY 2.0 · Flickr" (bagian yang kosong dilewati). */
    @NonNull
    private static String creditOf(@NonNull JsonObject item, boolean illustration) {
        StringBuilder sb = new StringBuilder();
        if (illustration) sb.append("Ilustrasi · ");
        String creator = stringOf(item, "creator");
        sb.append("Foto: ").append(creator != null ? creator : "tanpa nama");
        String license = stringOf(item, "license");
        if (license != null) {
            sb.append(" · ");
            if (license.equalsIgnoreCase("cc0") || license.equalsIgnoreCase("pdm")) {
                sb.append(license.toUpperCase(Locale.ROOT));
            } else {
                sb.append("CC ").append(license.toUpperCase(Locale.ROOT));
                String version = stringOf(item, "license_version");
                if (version != null) sb.append(' ').append(version);
            }
        }
        String source = stringOf(item, "source");
        if (source != null) {
            sb.append(" · ").append(Character.toUpperCase(source.charAt(0))).append(source.substring(1));
        }
        return sb.toString();
    }

    @Nullable
    private static String stringOf(@NonNull JsonObject obj, @NonNull String field) {
        if (!obj.has(field) || obj.get(field).isJsonNull()) return null;
        String value = obj.get(field).getAsString().trim();
        return value.isEmpty() ? null : value;
    }

    /** Artikel yang punya koordinat harus dekat destinasi; yang tidak punya dinilai dari judul saja. */
    private static boolean closeEnough(@NonNull JsonObject page, double lat, double lng) {
        if (!page.has("coordinates") || (lat == 0.0 && lng == 0.0)) return true;
        JsonArray coords = page.getAsJsonArray("coordinates");
        if (coords.isEmpty()) return true;
        JsonObject c = coords.get(0).getAsJsonObject();
        double distance = GeoGeometryUtils.haversineDistanceMeters(
                lat, lng, c.get("lat").getAsDouble(), c.get("lon").getAsDouble());
        return distance <= PlacePhotoMatcher.MAX_DISTANCE_METERS;
    }
}
