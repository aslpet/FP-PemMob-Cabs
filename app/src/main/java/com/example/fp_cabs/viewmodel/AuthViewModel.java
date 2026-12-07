package com.example.fp_cabs.viewmodel;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.example.fp_cabs.data.local.OnboardingPreferences;
import com.example.fp_cabs.data.local.ThemePreferenceManager;
import com.example.fp_cabs.data.repository.AuthRepository;
import com.example.fp_cabs.data.repository.ItineraryRepository;
import com.example.fp_cabs.model.AuthUiState;
import com.example.fp_cabs.model.Itinerary;
import com.example.fp_cabs.model.ProfileStats;
import com.example.fp_cabs.model.UserProfile;
import com.example.fp_cabs.util.ResultCallback;

import java.util.List;

/**
 * Java ViewModel managing Firebase Authentication session, profile stats, and theme preference.
 */
public final class AuthViewModel extends ViewModel {
    private final AuthRepository authRepository;
    private final ItineraryRepository itineraryRepository;
    private final ThemePreferenceManager themePreferenceManager;
    private final OnboardingPreferences onboardingPreferences;
    private final MutableLiveData<AuthUiState> uiState;

    @Nullable
    private LiveData<List<Itinerary>> observedItineraries;
    private final Observer<List<Itinerary>> itineraryObserver = this::updateCountsFromItineraries;

    public AuthViewModel(
            @NonNull AuthRepository authRepository,
            @NonNull ItineraryRepository itineraryRepository,
            @NonNull ThemePreferenceManager themePreferenceManager,
            @NonNull OnboardingPreferences onboardingPreferences
    ) {
        this.authRepository = authRepository;
        this.itineraryRepository = itineraryRepository;
        this.themePreferenceManager = themePreferenceManager;
        this.onboardingPreferences = onboardingPreferences;

        UserProfile current = authRepository.getCurrentUserProfile();
        this.uiState = new MutableLiveData<>(new AuthUiState(
                current != null,
                false,
                authRepository.isFirebaseConfigured(),
                current,
                null,
                ProfileStats.EMPTY
        ));
        if (current != null) {
            attachItineraryObserver(current.getUid());
        }
    }

    @NonNull
    public LiveData<AuthUiState> getUiState() {
        return uiState;
    }

    @NonNull
    public LiveData<ThemePreferenceManager.ThemeMode> getThemeMode() {
        return themePreferenceManager.getThemeMode();
    }

    public void setThemeMode(@NonNull ThemePreferenceManager.ThemeMode mode) {
        themePreferenceManager.setThemeMode(mode);
    }

    public boolean isOnboardingSeen() {
        return onboardingPreferences.isOnboardingSeen();
    }

    public void markOnboardingSeen() {
        onboardingPreferences.markOnboardingSeen();
    }

    public void clearError() {
        AuthUiState current = uiState.getValue();
        if (current != null && current.getErrorMessage() != null) {
            uiState.setValue(current.withLoading(current.isLoading(), null));
        }
    }

    public void login(@NonNull String email, @NonNull String password) {
        String cleanEmail = email.trim();
        if (cleanEmail.isEmpty() || !cleanEmail.contains("@")) {
            postError("Masukkan alamat email yang valid.");
            return;
        }
        if (password.length() < 6) {
            postError("Password minimal 6 karakter.");
            return;
        }

        AuthUiState current = uiState.getValue();
        if (current != null) {
            uiState.setValue(current.withLoading(true, null));
        }

        authRepository.login(cleanEmail, password, new ResultCallback<>() {
            @Override
            public void onSuccess(@NonNull UserProfile profile) {
                attachItineraryObserver(profile.getUid());
                uiState.setValue(new AuthUiState(
                        true,
                        false,
                        authRepository.isFirebaseConfigured(),
                        profile,
                        null,
                        ProfileStats.EMPTY
                ));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                postError(errorMessage);
            }
        });
    }

    public void register(@NonNull String displayName, @NonNull String email, @NonNull String password) {
        String cleanName = displayName.trim();
        String cleanEmail = email.trim();
        if (cleanName.length() < 2) {
            postError("Nama minimal 2 karakter.");
            return;
        }
        if (cleanEmail.isEmpty() || !cleanEmail.contains("@")) {
            postError("Masukkan alamat email yang valid.");
            return;
        }
        if (password.length() < 6) {
            postError("Password minimal 6 karakter.");
            return;
        }

        AuthUiState current = uiState.getValue();
        if (current != null) {
            uiState.setValue(current.withLoading(true, null));
        }

        authRepository.register(cleanName, cleanEmail, password, new ResultCallback<>() {
            @Override
            public void onSuccess(@NonNull UserProfile profile) {
                attachItineraryObserver(profile.getUid());
                uiState.setValue(new AuthUiState(
                        true,
                        false,
                        authRepository.isFirebaseConfigured(),
                        profile,
                        null,
                        ProfileStats.EMPTY
                ));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                postError(errorMessage);
            }
        });
    }

    public void logout() {
        detachItineraryObserver();
        itineraryRepository.stopObserving();
        authRepository.logout();
        uiState.setValue(new AuthUiState(
                false,
                false,
                authRepository.isFirebaseConfigured(),
                null,
                null,
                ProfileStats.EMPTY
        ));
    }

    private void attachItineraryObserver(@NonNull String uid) {
        detachItineraryObserver();
        observedItineraries = itineraryRepository.observeItineraries(uid);
        observedItineraries.observeForever(itineraryObserver);
    }

    private void detachItineraryObserver() {
        if (observedItineraries != null) {
            observedItineraries.removeObserver(itineraryObserver);
            observedItineraries = null;
        }
    }

    private void updateCountsFromItineraries(@Nullable List<Itinerary> list) {
        AuthUiState current = uiState.getValue();
        if (current != null) {
            uiState.setValue(current.withStats(ProfileStats.from(list)));
        }
    }

    private void postError(@NonNull String message) {
        AuthUiState current = uiState.getValue();
        if (current != null) {
            uiState.setValue(current.withLoading(false, message));
        }
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        detachItineraryObserver();
    }
}
