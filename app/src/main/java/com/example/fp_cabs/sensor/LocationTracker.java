package com.example.fp_cabs.sensor;

import android.annotation.SuppressLint;
import android.content.Context;
import android.location.Location;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.fp_cabs.util.ResultCallback;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

/**
 * Hardware Sensor 1: GPS tracker using FusedLocationProviderClient.
 */
public final class LocationTracker {
    public interface LocationUpdateListener {
        void onLocationUpdated(@NonNull Location location);
    }

    private final FusedLocationProviderClient fusedClient;
    private final LocationRequest locationRequest;

    @Nullable
    private LocationCallback activeCallback;

    public LocationTracker(@NonNull Context context) {
        this.fusedClient = LocationServices.getFusedLocationProviderClient(context.getApplicationContext());
        this.locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2500L)
                .setMinUpdateIntervalMillis(1500L)
                .setMinUpdateDistanceMeters(3f)
                .build();
    }

    @SuppressLint("MissingPermission")
    public void getCurrentLocationOnce(@NonNull ResultCallback<Location> callback) {
        try {
            fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                    .addOnSuccessListener(location -> {
                        if (location != null) {
                            callback.onSuccess(location);
                        } else {
                            fusedClient.getLastLocation()
                                    .addOnSuccessListener(last -> {
                                        if (last != null) {
                                            callback.onSuccess(last);
                                        } else {
                                            callback.onError("Lokasi GPS belum tersedia. Pastikan GPS aktif.");
                                        }
                                    })
                                    .addOnFailureListener(e -> callback.onError("Gagal mengambil lokasi GPS."));
                        }
                    })
                    .addOnFailureListener(e -> callback.onError("Gagal mengambil lokasi GPS."));
        } catch (SecurityException se) {
            callback.onError("Izin lokasi belum diberikan.");
        }
    }

    @SuppressLint("MissingPermission")
    public void startTracking(@NonNull LocationUpdateListener listener) {
        stopTracking();
        activeCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult result) {
                Location last = result.getLastLocation();
                if (last != null) {
                    listener.onLocationUpdated(last);
                }
            }
        };
        try {
            fusedClient.requestLocationUpdates(locationRequest, activeCallback, Looper.getMainLooper());
        } catch (SecurityException ignored) {
            activeCallback = null;
        }
    }

    public void stopTracking() {
        if (activeCallback != null) {
            fusedClient.removeLocationUpdates(activeCallback);
            activeCallback = null;
        }
    }
}
