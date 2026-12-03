package com.example.fp_cabs.model;

import androidx.annotation.NonNull;

/**
 * Result of a Geoapify Geocoding or Autocomplete search.
 */
public final class GeocodedPlace {
    private final String name;
    private final String formattedAddress;
    private final double lat;
    private final double lng;

    public GeocodedPlace(
            @NonNull String name,
            @NonNull String formattedAddress,
            double lat,
            double lng
    ) {
        this.name = name;
        this.formattedAddress = formattedAddress;
        this.lat = lat;
        this.lng = lng;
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
}
