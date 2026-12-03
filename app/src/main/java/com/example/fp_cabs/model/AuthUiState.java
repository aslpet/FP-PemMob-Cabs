package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Immutable UI state snapshot for Authentication and Profile screens.
 */
public final class AuthUiState {
    private final boolean isLoggedIn;
    private final boolean isLoading;
    private final boolean isFirebaseConfigured;
    @Nullable
    private final UserProfile userProfile;
    @Nullable
    private final String errorMessage;
    private final int savedCount;
    private final int finishedCount;

    public AuthUiState(
            boolean isLoggedIn,
            boolean isLoading,
            boolean isFirebaseConfigured,
            @Nullable UserProfile userProfile,
            @Nullable String errorMessage,
            int savedCount,
            int finishedCount
    ) {
        this.isLoggedIn = isLoggedIn;
        this.isLoading = isLoading;
        this.isFirebaseConfigured = isFirebaseConfigured;
        this.userProfile = userProfile;
        this.errorMessage = errorMessage;
        this.savedCount = savedCount;
        this.finishedCount = finishedCount;
    }

    public boolean isLoggedIn() {
        return isLoggedIn;
    }

    public boolean isLoading() {
        return isLoading;
    }

    public boolean isFirebaseConfigured() {
        return isFirebaseConfigured;
    }

    @Nullable
    public UserProfile getUserProfile() {
        return userProfile;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }

    public int getSavedCount() {
        return savedCount;
    }

    public int getFinishedCount() {
        return finishedCount;
    }

    @NonNull
    public AuthUiState withLoading(boolean loading, @Nullable String error) {
        return new AuthUiState(
                isLoggedIn,
                loading,
                isFirebaseConfigured,
                userProfile,
                error,
                savedCount,
                finishedCount
        );
    }

    @NonNull
    public AuthUiState withCounts(int saved, int finished) {
        return new AuthUiState(
                isLoggedIn,
                isLoading,
                isFirebaseConfigured,
                userProfile,
                errorMessage,
                saved,
                finished
        );
    }
}
