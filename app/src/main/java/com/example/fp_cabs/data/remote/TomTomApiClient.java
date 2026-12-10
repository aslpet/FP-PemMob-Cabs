package com.example.fp_cabs.data.remote;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.fp_cabs.data.repository.AuthRepository;
import com.example.fp_cabs.domain.GeoGeometryUtils;
import com.example.fp_cabs.domain.PlaceGeocodeMatcher;
import com.example.fp_cabs.model.GeocodedPlace;
import com.example.fp_cabs.model.RouteResult;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * OkHttp + Gson client for TomTom Search v2 and Routing v1 APIs via Cloudflare Worker Proxy.
 */
public final class TomTomApiClient {
    private static final String OSM_USER_AGENT = "CabsTravelPlanner/1.0 (Android; student project)";

    private final OkHttpClient client;
    private final ApiConfigManager apiConfigManager;
    private final AuthRepository authRepository;

    public TomTomApiClient(
            @NonNull ApiConfigManager apiConfigManager,
            @NonNull AuthRepository authRepository
    ) {
        this.apiConfigManager = apiConfigManager;
        this.authRepository = authRepository;
        this.client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .build();
    }

    @Nullable
    public GeocodedPlace geocodePlace(
            @NonNull String query,
            @Nullable Double biasLat,
            @Nullable Double biasLng
    ) throws IOException {
        List<GeocodedPlace> places = searchPlaces(query, biasLat, biasLng, 1);
        return places.isEmpty() ? null : places.get(0);
    }

    @NonNull
    public List<GeocodedPlace> searchPlaces(
            @NonNull String query,
            @Nullable Double biasLat,
            @Nullable Double biasLng,
            int limit
    ) throws IOException {
        int safeLimit = Math.min(10, Math.max(1, limit));
        HttpUrl.Builder urlBuilder = requireProxyBuilder("tomtom/search")
                .addQueryParameter("q", query)
                .addQueryParameter("limit", String.valueOf(safeLimit))
                .addQueryParameter("typeahead", "false")
                .addQueryParameter("language", "id-ID");

        if (biasLat != null && biasLng != null) {
            urlBuilder.addQueryParameter("lat", String.format(Locale.US, "%.6f", biasLat));
            urlBuilder.addQueryParameter("lon", String.format(Locale.US, "%.6f", biasLng));
        }

        String raw = executeAuthenticatedGet(urlBuilder.build());
        return parseSearchResults(raw);
    }

    /**
     * Geocode kota tujuan tanpa bias posisi user/emulator agar pusat kota tidak melenceng.
     */
    @Nullable
    public GeocodedPlace geocodeCity(@NonNull String city) throws IOException {
        String trimmed = city.trim();
        if (trimmed.isEmpty()) return null;
        List<GeocodedPlace> candidates = searchPlaces(trimmed, null, null, 5);
        GeocodedPlace best = PlaceGeocodeMatcher.selectBestCity(candidates, trimmed);
        if (best != null && "ID".equalsIgnoreCase(best.getCountryCode())) {
            return best;
        }
        List<GeocodedPlace> idCandidates = searchPlaces(trimmed + ", Indonesia", null, null, 5);
        GeocodedPlace idBest = PlaceGeocodeMatcher.selectBestCity(idCandidates, trimmed);
        return idBest != null ? idBest : best;
    }

    /**
     * Geocode dua lapis dengan validasi nama & radius:
     * 1) TomTom Search (limit=8) -> saring dengan PlaceGeocodeMatcher
     * 2) Fallback OpenStreetMap (Photon -> Nominatim) jika TomTom tidak punya kecocokan valid.
     */
    @Nullable
    public GeocodedPlace geocodeVerifiedPlace(
            @NonNull String query,
            @NonNull String expectedName,
            @NonNull String city,
            @Nullable Double cityLat,
            @Nullable Double cityLng
    ) throws IOException {
        String trimmed = query.trim();
        if (trimmed.isEmpty()) return null;

        try {
            List<GeocodedPlace> tomTomCandidates = searchPlaces(trimmed, cityLat, cityLng, 8);
            GeocodedPlace matched = PlaceGeocodeMatcher.selectBestPlace(
                    tomTomCandidates, expectedName, city, cityLat, cityLng
            );
            if (matched != null) {
                return matched;
            }
        } catch (Exception ignored) {
        }

        try {
            List<GeocodedPlace> photonCandidates = searchPhoton(trimmed, cityLat, cityLng);
            GeocodedPlace matched = PlaceGeocodeMatcher.selectBestPlace(
                    photonCandidates, expectedName, city, cityLat, cityLng
            );
            if (matched != null) {
                return matched;
            }
        } catch (Exception ignored) {
        }

        try {
            List<GeocodedPlace> nominatimCandidates = searchNominatim(trimmed);
            return PlaceGeocodeMatcher.selectBestPlace(
                    nominatimCandidates, expectedName, city, cityLat, cityLng
            );
        } catch (Exception ignored) {
            return null;
        }
    }

    @NonNull
    private List<GeocodedPlace> searchPhoton(
            @NonNull String query,
            @Nullable Double biasLat,
            @Nullable Double biasLng
    ) {
        try {
            HttpUrl.Builder builder = HttpUrl.parse("https://photon.komoot.io/api/").newBuilder()
                    .addQueryParameter("q", query)
                    .addQueryParameter("limit", "6");
            if (biasLat != null && biasLng != null) {
                builder.addQueryParameter("lat", String.format(Locale.US, "%.6f", biasLat));
                builder.addQueryParameter("lon", String.format(Locale.US, "%.6f", biasLng));
            }
            Request req = new Request.Builder()
                    .url(builder.build())
                    .header("User-Agent", OSM_USER_AGENT)
                    .get()
                    .build();
            try (Response res = client.newCall(req).execute()) {
                if (!res.isSuccessful() || res.body() == null) {
                    return new ArrayList<>();
                }
                return parsePhotonResults(res.body().string());
            }
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    @NonNull
    private List<GeocodedPlace> searchNominatim(@NonNull String query) {
        try {
            HttpUrl url = HttpUrl.parse("https://nominatim.openstreetmap.org/search").newBuilder()
                    .addQueryParameter("q", query)
                    .addQueryParameter("format", "jsonv2")
                    .addQueryParameter("limit", "6")
                    .addQueryParameter("addressdetails", "1")
                    .addQueryParameter("accept-language", "id")
                    .build();
            Request req = new Request.Builder()
                    .url(url)
                    .header("User-Agent", OSM_USER_AGENT)
                    .get()
                    .build();
            try (Response res = client.newCall(req).execute()) {
                if (!res.isSuccessful() || res.body() == null) {
                    return new ArrayList<>();
                }
                return parseNominatimResults(res.body().string());
            }
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    @NonNull
    public List<GeocodedPlace> autocompletePlaces(
            @NonNull String input,
            @Nullable Double biasLat,
            @Nullable Double biasLng
    ) throws IOException {
        HttpUrl.Builder urlBuilder = requireProxyBuilder("tomtom/search")
                .addQueryParameter("q", input)
                .addQueryParameter("limit", "5")
                .addQueryParameter("typeahead", "true")
                .addQueryParameter("language", "id-ID");

        if (biasLat != null && biasLng != null) {
            urlBuilder.addQueryParameter("lat", String.format(Locale.US, "%.6f", biasLat));
            urlBuilder.addQueryParameter("lon", String.format(Locale.US, "%.6f", biasLng));
        }

        String raw = executeAuthenticatedGet(urlBuilder.build());
        return parseSearchResults(raw);
    }

    @NonNull
    public RouteResult fetchRoute(
            @NonNull List<double[]> latLngWaypoints,
            @NonNull String transportMode
    ) throws IOException {
        if (latLngWaypoints.size() < 2) {
            return new RouteResult(0, 0, "[]", latLngWaypoints, null);
        }

        String mode = mapTransportMode(transportMode);
        try {
            return executeRoutingRequest(latLngWaypoints, mode);
        } catch (IOException e) {
            if ("bus".equals(mode)) {
                return executeRoutingRequest(latLngWaypoints, "car");
            }
            throw e;
        }
    }

    @NonNull
    private RouteResult executeRoutingRequest(
            @NonNull List<double[]> latLngWaypoints,
            @NonNull String travelMode
    ) throws IOException {
        StringBuilder locations = new StringBuilder();
        for (int i = 0; i < latLngWaypoints.size(); i++) {
            double[] pt = latLngWaypoints.get(i);
            if (i > 0) {
                locations.append(":");
            }
            locations.append(String.format(Locale.US, "%.6f,%.6f", pt[0], pt[1]));
        }

        HttpUrl url = requireProxyBuilder("tomtom/route")
                .addQueryParameter("locations", locations.toString())
                .addQueryParameter("travelMode", travelMode)
                .build();

        String raw = executeAuthenticatedGet(url);
        return parseRouteJson(raw);
    }

    @NonNull
    private HttpUrl.Builder requireProxyBuilder(@NonNull String pathSegments) throws IOException {
        String baseUrl = apiConfigManager.getProxyBaseUrl();
        if (baseUrl.isEmpty()) {
            apiConfigManager.ensureLoadedBlocking(5000L);
            baseUrl = apiConfigManager.getProxyBaseUrl();
        }
        if (baseUrl.isEmpty()) {
            throw new IOException("proxy_base_url belum dikonfigurasi di Firebase Remote Config.");
        }
        HttpUrl parsed = HttpUrl.parse(baseUrl);
        if (parsed == null) {
            throw new IOException("Format proxy_base_url tidak valid.");
        }
        return parsed.newBuilder().addPathSegments(pathSegments);
    }

    @NonNull
    private String executeAuthenticatedGet(@NonNull HttpUrl url) throws IOException {
        String token = authRepository.getIdTokenBlocking(false, 10L);
        if (token == null || token.trim().isEmpty()) {
            throw new IOException("Sesi login diperlukan untuk mengakses layanan peta TomTom.");
        }

        for (int attempt = 0; attempt < 2; attempt++) {
            Request request = new Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer " + token)
                    .get()
                    .build();

            try (Response response = client.newCall(request).execute()) {
                String body = response.body() != null ? response.body().string() : "";
                if (response.code() == 401 && attempt == 0) {
                    String refreshed = authRepository.getIdTokenBlocking(true, 10L);
                    if (refreshed != null && !refreshed.trim().isEmpty()) {
                        token = refreshed;
                        continue;
                    }
                }
                if (response.code() == 429 && attempt == 0) {
                    try {
                        Thread.sleep(350L);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                    continue;
                }
                if (!response.isSuccessful()) {
                    throw new IOException("TomTom HTTP " + response.code() + ": " + body);
                }
                return body;
            }
        }
        throw new IOException("Gagal menghubungi TomTom API.");
    }

    @NonNull
    public static List<GeocodedPlace> parseSearchResults(@NonNull String rawJson) {
        List<GeocodedPlace> results = new ArrayList<>();
        try {
            JsonObject root = JsonParser.parseString(rawJson).getAsJsonObject();
            JsonArray arr = root.getAsJsonArray("results");
            if (arr == null) {
                return results;
            }

            for (JsonElement el : arr) {
                if (!el.isJsonObject()) continue;
                JsonObject item = el.getAsJsonObject();
                JsonObject pos = item.getAsJsonObject("position");
                if (pos == null || !pos.has("lat") || !pos.has("lon")) continue;

                double lat = pos.get("lat").getAsDouble();
                double lng = pos.get("lon").getAsDouble();

                String type = getStringField(item, "type");
                String entityType = getStringField(item, "entityType");

                String freeform = "";
                String municipality = "";
                String countryCode = "";
                if (item.has("address") && item.get("address").isJsonObject()) {
                    JsonObject addr = item.getAsJsonObject("address");
                    freeform = getStringField(addr, "freeformAddress");
                    municipality = getStringField(addr, "municipality");
                    countryCode = getStringField(addr, "countryCode");
                }

                String name = "";
                if (item.has("poi") && item.get("poi").isJsonObject()) {
                    JsonObject poi = item.getAsJsonObject("poi");
                    name = getStringField(poi, "name");
                }
                if (name.trim().isEmpty()) {
                    name = freeform;
                }
                if (freeform.trim().isEmpty()) {
                    freeform = name;
                }

                results.add(new GeocodedPlace(name, freeform, lat, lng, type, entityType, municipality, countryCode));
            }
        } catch (Exception ignored) {
        }
        return results;
    }

    @NonNull
    public static List<GeocodedPlace> parsePhotonResults(@NonNull String rawJson) {
        List<GeocodedPlace> results = new ArrayList<>();
        try {
            JsonObject root = JsonParser.parseString(rawJson).getAsJsonObject();
            JsonArray features = root.getAsJsonArray("features");
            if (features == null) return results;

            for (JsonElement el : features) {
                if (!el.isJsonObject()) continue;
                JsonObject feat = el.getAsJsonObject();
                JsonObject geom = feat.getAsJsonObject("geometry");
                if (geom == null || !geom.has("coordinates") || !geom.get("coordinates").isJsonArray()) continue;
                JsonArray coords = geom.getAsJsonArray("coordinates");
                if (coords.size() < 2) continue;
                double lng = coords.get(0).getAsDouble();
                double lat = coords.get(1).getAsDouble();

                JsonObject props = feat.has("properties") && feat.get("properties").isJsonObject()
                        ? feat.getAsJsonObject("properties")
                        : new JsonObject();
                String name = getStringField(props, "name");
                String street = getStringField(props, "street");
                String district = getStringField(props, "district");
                String city = getStringField(props, "city");
                String state = getStringField(props, "state");
                String osmType = getStringField(props, "type");
                String countryCode = getStringField(props, "countrycode").toUpperCase(Locale.ROOT);

                List<String> addrParts = new ArrayList<>();
                if (!street.isEmpty()) addrParts.add(street);
                if (!district.isEmpty()) addrParts.add(district);
                if (!city.isEmpty()) addrParts.add(city);
                if (!state.isEmpty()) addrParts.add(state);
                String address = String.join(", ", addrParts);
                if (name.isEmpty()) name = address;
                if (address.isEmpty()) address = name;

                String mappedType = "city".equalsIgnoreCase(osmType) || "state".equalsIgnoreCase(osmType)
                        ? "Geography"
                        : "POI";
                results.add(new GeocodedPlace(name, address, lat, lng, mappedType, osmType, city, countryCode));
            }
        } catch (Exception ignored) {
        }
        return results;
    }

    @NonNull
    public static List<GeocodedPlace> parseNominatimResults(@NonNull String rawJson) {
        List<GeocodedPlace> results = new ArrayList<>();
        try {
            JsonArray arr = JsonParser.parseString(rawJson).getAsJsonArray();
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) continue;
                JsonObject item = el.getAsJsonObject();
                if (!item.has("lat") || !item.has("lon")) continue;
                double lat = Double.parseDouble(item.get("lat").getAsString());
                double lng = Double.parseDouble(item.get("lon").getAsString());

                String displayName = getStringField(item, "display_name");
                String name = getStringField(item, "name");
                if (name.isEmpty()) {
                    int comma = displayName.indexOf(',');
                    name = comma > 0 ? displayName.substring(0, comma).trim() : displayName;
                }
                String category = getStringField(item, "category");
                String osmType = getStringField(item, "type");
                String municipality = "";
                String countryCode = "";
                if (item.has("address") && item.get("address").isJsonObject()) {
                    JsonObject addr = item.getAsJsonObject("address");
                    municipality = getStringField(addr, "city");
                    if (municipality.isEmpty()) municipality = getStringField(addr, "town");
                    if (municipality.isEmpty()) municipality = getStringField(addr, "county");
                    countryCode = getStringField(addr, "country_code").toUpperCase(Locale.ROOT);
                }

                boolean isBoundary = "boundary".equalsIgnoreCase(category)
                        || "administrative".equalsIgnoreCase(osmType);
                String mappedType = isBoundary ? "Geography" : "POI";
                results.add(new GeocodedPlace(name, displayName, lat, lng, mappedType, osmType, municipality, countryCode));
            }
        } catch (Exception ignored) {
        }
        return results;
    }

    @NonNull
    private static String getStringField(@NonNull JsonObject obj, @NonNull String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return "";
        }
        return obj.get(key).getAsString().trim();
    }

    @NonNull
    public static RouteResult parseRouteJson(@NonNull String rawJson) throws IOException {
        try {
            JsonObject root = JsonParser.parseString(rawJson).getAsJsonObject();
            JsonArray routes = root.getAsJsonArray("routes");
            if (routes == null || routes.size() == 0) {
                throw new IOException("Rute tidak ditemukan oleh TomTom.");
            }
            JsonObject route = routes.get(0).getAsJsonObject();
            JsonObject summary = route.getAsJsonObject("summary");

            int totalDist = summary != null && summary.has("lengthInMeters")
                    ? summary.get("lengthInMeters").getAsInt()
                    : 0;
            int totalTime = summary != null && summary.has("travelTimeInSeconds")
                    ? summary.get("travelTimeInSeconds").getAsInt()
                    : 0;

            List<RouteResult.LegInfo> legs = new ArrayList<>();
            List<double[]> latLngPoints = new ArrayList<>();

            if (route.has("legs") && route.get("legs").isJsonArray()) {
                for (JsonElement legEl : route.getAsJsonArray("legs")) {
                    if (!legEl.isJsonObject()) continue;
                    JsonObject legObj = legEl.getAsJsonObject();

                    int legDist = 0;
                    int legTime = 0;
                    if (legObj.has("summary") && legObj.get("summary").isJsonObject()) {
                        JsonObject legSum = legObj.getAsJsonObject("summary");
                        if (legSum.has("lengthInMeters")) {
                            legDist = legSum.get("lengthInMeters").getAsInt();
                        }
                        if (legSum.has("travelTimeInSeconds")) {
                            legTime = legSum.get("travelTimeInSeconds").getAsInt();
                        }
                    }
                    legs.add(new RouteResult.LegInfo(legDist, legTime));

                    if (legObj.has("points") && legObj.get("points").isJsonArray()) {
                        for (JsonElement ptEl : legObj.getAsJsonArray("points")) {
                            if (!ptEl.isJsonObject()) continue;
                            JsonObject pt = ptEl.getAsJsonObject();
                            if (!pt.has("latitude") || !pt.has("longitude")) continue;
                            double lat = pt.get("latitude").getAsDouble();
                            double lng = pt.get("longitude").getAsDouble();
                            if (!isSameAsLastPoint(latLngPoints, lat, lng)) {
                                latLngPoints.add(new double[]{lat, lng});
                            }
                        }
                    }
                }
            }

            String encoded = GeoGeometryUtils.encodePolylineJson(latLngPoints);
            return new RouteResult(totalDist, totalTime, encoded, latLngPoints, legs);
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Gagal memparsing rute TomTom.", e);
        }
    }

    private static boolean isSameAsLastPoint(
            @NonNull List<double[]> points,
            double lat,
            double lng
    ) {
        if (points.isEmpty()) {
            return false;
        }
        double[] last = points.get(points.size() - 1);
        return Math.abs(last[0] - lat) < 1e-7 && Math.abs(last[1] - lng) < 1e-7;
    }

    @NonNull
    public static String mapTransportMode(@NonNull String rawMode) {
        switch (rawMode.trim().toLowerCase(Locale.US)) {
            case "drive":
            case "car":
                return "car";
            case "walk":
            case "walking":
                return "pedestrian";
            case "bicycle":
            case "bike":
                return "bicycle";
            case "transit":
            case "public_transport":
                return "bus";
            case "motorcycle":
            case "motor":
            default:
                return "motorcycle";
        }
    }
}
