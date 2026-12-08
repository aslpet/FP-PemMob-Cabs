package com.example.fp_cabs.sensor;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.fp_cabs.util.AppExecutors;
import com.example.fp_cabs.util.PlaceLabels;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Mengubah koordinat GPS menjadi nama tempat ("Gubeng, Surabaya") memakai Geocoder bawaan
 * Android, jadi tidak lewat proxy maupun Gemini. Kalau gagal atau lebih dari
 * {@link #TIMEOUT_MS}, hasilnya berupa koordinat. Callback selalu dipanggil tepat sekali di main thread.
 */
public final class PlaceNameResolver {
    public interface Callback {
        void onResolved(@NonNull PlaceLabels.Place place);
    }

    private static final long TIMEOUT_MS = 4_000L;

    private final Context appContext;
    private final AppExecutors executors;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public PlaceNameResolver(@NonNull Context context, @NonNull AppExecutors executors) {
        this.appContext = context.getApplicationContext();
        this.executors = executors;
    }

    public void resolve(double lat, double lng, @NonNull Callback callback) {
        AtomicBoolean done = new AtomicBoolean(false);
        PlaceLabels.Place fallback = PlaceLabels.fromParts(null, null, null, null, lat, lng);

        Runnable timeout = () -> {
            if (done.compareAndSet(false, true)) {
                callback.onResolved(fallback);
            }
        };
        mainHandler.postDelayed(timeout, TIMEOUT_MS);

        if (!Geocoder.isPresent()) {
            mainHandler.removeCallbacks(timeout);
            timeout.run();
            return;
        }

        Geocoder geocoder = new Geocoder(appContext, new Locale("id", "ID"));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(lat, lng, 1, new Geocoder.GeocodeListener() {
                @Override
                public void onGeocode(@NonNull List<Address> addresses) {
                    deliver(addresses, lat, lng, fallback, done, timeout, callback);
                }

                @Override
                public void onError(@Nullable String errorMessage) {
                    deliver(null, lat, lng, fallback, done, timeout, callback);
                }
            });
        } else {
            executors.io().execute(() -> {
                List<Address> addresses = null;
                try {
                    addresses = geocoder.getFromLocation(lat, lng, 1);
                } catch (Exception ignored) {
                    // Jaringan mati atau layanan geocoder tidak tersedia: pakai koordinat.
                }
                deliver(addresses, lat, lng, fallback, done, timeout, callback);
            });
        }
    }

    private void deliver(
            @Nullable List<Address> addresses,
            double lat,
            double lng,
            @NonNull PlaceLabels.Place fallback,
            @NonNull AtomicBoolean done,
            @NonNull Runnable timeout,
            @NonNull Callback callback
    ) {
        PlaceLabels.Place place = fallback;
        if (addresses != null && !addresses.isEmpty()) {
            Address a = addresses.get(0);
            place = PlaceLabels.fromParts(a.getSubLocality(), a.getLocality(), a.getSubAdminArea(), a.getAdminArea(), lat, lng);
        }
        PlaceLabels.Place result = place;
        executors.runOnMain(() -> {
            if (done.compareAndSet(false, true)) {
                mainHandler.removeCallbacks(timeout);
                callback.onResolved(result);
            }
        });
    }
}
