package com.example.fp_cabs.util;

import androidx.annotation.NonNull;

/**
 * Generic callback for asynchronous operations across repositories and services.
 */
public interface ResultCallback<T> {
    void onSuccess(@NonNull T result);
    void onError(@NonNull String errorMessage);
}
