package com.example.fp_cabs.util;

import androidx.annotation.Nullable;

/**
 * Wrapper for events exposed via LiveData so dialogs and navigation fire once per event.
 */
public final class OneTimeEvent<T> {
    private final T content;
    private boolean hasBeenHandled = false;

    public OneTimeEvent(@Nullable T content) {
        this.content = content;
    }

    @Nullable
    public synchronized T getContentIfNotHandled() {
        if (hasBeenHandled) {
            return null;
        }
        hasBeenHandled = true;
        return content;
    }

    @Nullable
    public T peekContent() {
        return content;
    }
}
