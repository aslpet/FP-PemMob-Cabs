package com.example.fp_cabs.data.remote;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.fp_cabs.BuildConfig;
import com.example.fp_cabs.domain.GeoGeometryUtils;
import com.example.fp_cabs.model.GeocodedPlace;
import com.example.fp_cabs.model.RouteResult;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * OkHttp + Gson client for Geoapify Geocoding, Autocomplete, and Routing APIs.
 */
public final class GeoapifyApiClient {
    private static final String GEOCODE_URL = "https://api.geoapify.com/v1/geocode/search";
    private static final String AUTOCOMPLETE_URL = "https://api.geoapify.com/v1/geocode/autocomplete";
    private static final String ROUTING_URL = "https://api.geoapify.com/v1/routing";

    private final OkHttpClient client;

    public GeoapifyApiClient() {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .build();
    }

    public boolean hasApiKey() {
        return BuildConfig.GEOAPIFY_API_KEY != null && !BuildConfig.GEOAPIFY_API_KEY.trim().isEmpty();
    }

    @Nullable
    public GeocodedPlace geocodePlace(
            @NonNull String query,
            @Nullable Double biasLat,
            @Nullable Double biasLng
    ) throws IOException {
        if (!hasApiKey()) {
            throw new IOException("GEOAPIFY_API_KEY belum diisi di local.properties.");
        }
        StringBuilder url = new StringBuilder(GEOCODE_URL)
                .append("?text=").append(encode(query))
                .append("&limit=1&lang=id")
                .append("&apiKey=").append(encode(BuildConfig.GEOAPIFY_API_KEY.trim()));
        if (biasLat != null && biasLng != null) {
            url.append("&bias=proximity:")
                    .append(String.format(Locale.US, "%.6f,%.6f", biasLng, biasLat));
        }

        String raw = executeGet(url.toString());
        List<GeocodedPlace> places = parseGeocodingFeatures(raw);
        return places.isEmpty() ? null : places.get(0);
    }

    @NonNull
    public List<GeocodedPlace> autocompletePlaces(
            @NonNull String input,
            @Nullable Double biasLat,
            @Nullable Double biasLng
    ) throws IOException {
        if (!hasApiKey()) {
            throw new IOException("GEOAPIFY_API_KEY belum diisi di local.properties.");
        }
        StringBuilder url = new StringBuilder(AUTOCOMPLETE_URL)
                .append("?text=").append(encode(input))
                .append("&limit=5&lang=id")
                .append("&apiKey=").append(encode(BuildConfig.GEOAPIFY_API_KEY.trim()));
        if (biasLat != null && biasLng != null) {
            url.append("&bias=proximity:")
                    .append(String.format(Locale.US, "%.6f,%.6f", biasLng, biasLat));
        }
        String raw = executeGet(url.toString());
        return parseGeocodingFeatures(raw);
    }

    @NonNull
    public RouteResult fetchRoute(
            @NonNull List<double[]> latLngWaypoints,
            @NonNull String transportMode
    ) throws IOException {
        if (!hasApiKey()) {
            throw new IOException("GEOAPIFY_API_KEY belum diisi di local.properties.");
        }
        if (latLngWaypoints.size() < 2) {
            return new RouteResult(0, 0, "[]", latLngWaypoints, null);
        }

        String mode = mapTransportMode(transportMode);
        try {
            return executeRoutingRequest(latLngWaypoints, mode);
        } catch (IOException e) {
            if ("transit".equals(mode)) {
                return executeRoutingRequest(latLngWaypoints, "drive");
            }
            throw e;
        }
    }

    @NonNull
    private RouteResult executeRoutingRequest(
            @NonNull List<double[]> latLngWaypoints,
            @NonNull String mode
    ) throws IOException {
        StringBuilder wp = new StringBuilder();
        for (int i = 0; i < latLngWaypoints.size(); i++) {
            double[] pt = latLngWaypoints.get(i);
            if (i > 0) wp.append("|");
            wp.append(String.format(Locale.US, "%.6f,%.6f", pt[0], pt[1]));
        }

        String url = ROUTING_URL
                + "?waypoints=" + encode(wp.toString())
                + "&mode=" + encode(mode)
                + "&apiKey=" + encode(BuildConfig.GEOAPIFY_API_KEY.trim());

        String raw = executeGet(url);
        return parseRouteGeoJson(raw);
    }

    @NonNull
    private String executeGet(@NonNull String url) throws IOException {
        Request request = new Request.Builder().url(url).get().build();
        try (Response response = client.newCall(request).execute()) {
            String body = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                throw new IOException("Geoapify HTTP " + response.code() + ": " + body);
            }
            return body;
        }
    }

    @NonNull
    public static List<GeocodedPlace> parseGeocodingFeatures(@NonNull String rawJson) {
        List<GeocodedPlace> results = new ArrayList<>();
        try {
            JsonObject root = JsonParser.parseString(rawJson).getAsJsonObject();
            JsonArray features = root.getAsJsonArray("features");
            if (features == null) return results;

            for (JsonElement el : features) {
                JsonObject feat = el.getAsJsonObject();
                JsonObject props = feat.getAsJsonObject("properties");
                JsonObject geom = feat.getAsJsonObject("geometry");
                if (props == null || geom == null) continue;

                JsonArray coords = geom.getAsJsonArray("coordinates");
                if (coords == null || coords.size() < 2) continue;

                double lng = coords.get(0).getAsDouble();
                double lat = coords.get(1).getAsDouble();
                String formatted = props.has("formatted") ? props.get("formatted").getAsString() : "";
                String name = props.has("name") && !props.get("name").getAsString().isEmpty()
                        ? props.get("name").getAsString()
                        : formatted;
                results.add(new GeocodedPlace(name, formatted, lat, lng));
            }
        } catch (Exception ignored) {
        }
        return results;
    }

    @NonNull
    public static RouteResult parseRouteGeoJson(@NonNull String rawJson) throws IOException {
        try {
            JsonObject root = JsonParser.parseString(rawJson).getAsJsonObject();
            JsonArray features = root.getAsJsonArray("features");
            if (features == null || features.size() == 0) {
                throw new IOException("Rute tidak ditemukan oleh Geoapify.");
            }
            JsonObject feat = features.get(0).getAsJsonObject();
            JsonObject props = feat.getAsJsonObject("properties");
            JsonObject geom = feat.getAsJsonObject("geometry");

            int totalDist = props != null && props.has("distance") ? props.get("distance").getAsInt() : 0;
            int totalTime = props != null && props.has("time") ? props.get("time").getAsInt() : 0;

            List<RouteResult.LegInfo> legs = new ArrayList<>();
            if (props != null && props.has("legs") && props.get("legs").isJsonArray()) {
                for (JsonElement legEl : props.getAsJsonArray("legs")) {
                    JsonObject legObj = legEl.getAsJsonObject();
                    int legDist = legObj.has("distance") ? legObj.get("distance").getAsInt() : 0;
                    int legTime = legObj.has("time") ? legObj.get("time").getAsInt() : 0;
                    legs.add(new RouteResult.LegInfo(legDist, legTime));
                }
            }

            List<double[]> latLngPoints = new ArrayList<>();
            if (geom != null && geom.has("coordinates")) {
                String geomType = geom.has("type") ? geom.get("type").getAsString() : "";
                JsonArray coords = geom.getAsJsonArray("coordinates");
                if ("MultiLineString".equals(geomType)) {
                    for (JsonElement lineEl : coords) {
                        extractCoordinateRing(lineEl.getAsJsonArray(), latLngPoints);
                    }
                } else if ("LineString".equals(geomType)) {
                    extractCoordinateRing(coords, latLngPoints);
                }
            }

            String encoded = GeoGeometryUtils.encodePolylineJson(latLngPoints);
            return new RouteResult(totalDist, totalTime, encoded, latLngPoints, legs);
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Gagal memparsing rute Geoapify.", e);
        }
    }

    private static void extractCoordinateRing(
            @NonNull JsonArray lineArray,
            @NonNull List<double[]> outLatLng
    ) {
        for (JsonElement ptEl : lineArray) {
            if (!ptEl.isJsonArray()) continue;
            JsonArray pair = ptEl.getAsJsonArray();
            if (pair.size() >= 2) {
                double lng = pair.get(0).getAsDouble();
                double lat = pair.get(1).getAsDouble();
                outLatLng.add(new double[]{lat, lng});
            }
        }
    }

    @NonNull
    public static String mapTransportMode(@NonNull String rawMode) {
        switch (rawMode.trim().toLowerCase(Locale.US)) {
            case "drive":
            case "car":
                return "drive";
            case "walk":
                return "walk";
            case "bicycle":
                return "bicycle";
            case "transit":
                return "transit";
            case "motorcycle":
            default:
                return "motorcycle";
        }
    }

    @NonNull
    private static String encode(@NonNull String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
