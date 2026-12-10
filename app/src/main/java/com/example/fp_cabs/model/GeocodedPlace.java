package com.example.fp_cabs.model;

import androidx.annotation.NonNull;

/**
 * Result of a TomTom Geocoding or Autocomplete search.
 */
public final class GeocodedPlace {
    private final String name;
    private final String formattedAddress;
    private final double lat;
    private final double lng;
    private final String type;
    private final String entityType;
    private final String municipality;
    private final String countryCode;

    public GeocodedPlace(
            @NonNull String name,
            @NonNull String formattedAddress,
            double lat,
            double lng
    ) {
        this(name, formattedAddress, lat, lng, "", "", "", "");
    }

    public GeocodedPlace(
            @NonNull String name,
            @NonNull String formattedAddress,
            double lat,
            double lng,
            @NonNull String type,
            @NonNull String entityType,
            @NonNull String municipality,
            @NonNull String countryCode
    ) {
        this.name = name;
        this.formattedAddress = formattedAddress;
        this.lat = lat;
        this.lng = lng;
        this.type = type;
        this.entityType = entityType;
        this.municipality = municipality;
        this.countryCode = countryCode;
    }

    @NonNull
    public String getName() {
        return name;
    }

    @NonNull
    public String getFormattedAddress() {
        return formattedAddress;
    }

    public double getLat() {
        return lat;
    }

    public double getLng() {
        return lng;
    }

    @NonNull
    public String getType() {
        return type;
    }

    @NonNull
    public String getEntityType() {
        return entityType;
    }

    @NonNull
    public String getMunicipality() {
        return municipality;
    }

    @NonNull
    public String getCountryCode() {
        return countryCode;
    }
}
