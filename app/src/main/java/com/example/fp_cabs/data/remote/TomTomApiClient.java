package com.example.fp_cabs.data.remote;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.fp_cabs.data.repository.AuthRepository;
import com.example.fp_cabs.domain.GeoGeometryUtils;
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
        HttpUrl.Builder urlBuilder = requireProxyBuilder("tomtom/search")
                .addQueryParameter("q", query)
                .addQueryParameter("limit", "1")
                .addQueryParameter("typeahead", "false")
                .addQueryParameter("language", "id-ID");

        if (biasLat != null && biasLng != null) {
            urlBuilder.addQueryParameter("lat", String.format(Locale.US, "%.6f", biasLat));
            urlBuilder.addQueryParameter("lon", String.format(Locale.US, "%.6f", biasLng));
        }

        String raw = executeAuthenticatedGet(urlBuilder.build());
        List<GeocodedPlace> places = parseSearchResults(raw);
        return places.isEmpty() ? null : places.get(0);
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

                String freeform = "";
                if (item.has("address") && item.get("address").isJsonObject()) {
                    JsonObject addr = item.getAsJsonObject("address");
                    if (addr.has("freeformAddress") && !addr.get("freeformAddress").isJsonNull()) {
                        freeform = addr.get("freeformAddress").getAsString();
                    }
                }

                String name = "";
                if (item.has("poi") && item.get("poi").isJsonObject()) {
                    JsonObject poi = item.getAsJsonObject("poi");
                    if (poi.has("name") && !poi.get("name").isJsonNull()) {
                        name = poi.get("name").getAsString();
                    }
                }
                if (name.trim().isEmpty()) {
                    name = freeform;
                }
                if (freeform.trim().isEmpty()) {
                    freeform = name;
                }

                results.add(new GeocodedPlace(name, freeform, lat, lng));
            }
        } catch (Exception ignored) {
        }
        return results;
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
