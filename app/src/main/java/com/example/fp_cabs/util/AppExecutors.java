package com.example.fp_cabs.util;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shared thread pools for background network/database work and main-thread UI callbacks.
 */
public final class AppExecutors {
    private final ExecutorService ioExecutor;
    private final Handler mainHandler;

    public AppExecutors() {
        this.ioExecutor = Executors.newFixedThreadPool(4);
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    @NonNull
    public ExecutorService io() {
        return ioExecutor;
    }

    public void runOnMain(@NonNull Runnable runnable) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runnable.run();
        } else {
            mainHandler.post(runnable);
        }
    }
}
