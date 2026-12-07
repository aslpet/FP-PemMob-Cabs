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
    @NonNull
    private final ProfileStats stats;

    public AuthUiState(
            boolean isLoggedIn,
            boolean isLoading,
            boolean isFirebaseConfigured,
            @Nullable UserProfile userProfile,
            @Nullable String errorMessage,
            @NonNull ProfileStats stats
    ) {
        this.isLoggedIn = isLoggedIn;
        this.isLoading = isLoading;
        this.isFirebaseConfigured = isFirebaseConfigured;
        this.userProfile = userProfile;
        this.errorMessage = errorMessage;
        this.stats = stats;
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

    @NonNull
    public ProfileStats getStats() {
        return stats;
    }

    public int getSavedCount() {
        return stats.getSavedCount();
    }

    public int getFinishedCount() {
        return stats.getFinishedCount();
    }

    @NonNull
    public AuthUiState withLoading(boolean loading, @Nullable String error) {
        return new AuthUiState(
                isLoggedIn,
                loading,
                isFirebaseConfigured,
                userProfile,
                error,
                stats
        );
    }

    @NonNull
    public AuthUiState withStats(@NonNull ProfileStats newStats) {
        return new AuthUiState(
                isLoggedIn,
                isLoading,
                isFirebaseConfigured,
                userProfile,
                errorMessage,
                newStats
        );
    }
}
