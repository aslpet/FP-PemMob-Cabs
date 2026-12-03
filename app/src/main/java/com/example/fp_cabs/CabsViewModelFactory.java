package com.example.fp_cabs;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.example.fp_cabs.data.local.ThemePreferenceManager;
import com.example.fp_cabs.data.remote.GeminiApiClient;
import com.example.fp_cabs.data.remote.GeoapifyApiClient;
import com.example.fp_cabs.data.repository.AuthRepository;
import com.example.fp_cabs.data.repository.ItineraryRepository;
import com.example.fp_cabs.data.repository.PhotoRepository;
import com.example.fp_cabs.domain.ItineraryScheduler;
import com.example.fp_cabs.sensor.CompassSensorManager;
import com.example.fp_cabs.sensor.LocationTracker;
import com.example.fp_cabs.util.AppExecutors;
import com.example.fp_cabs.viewmodel.ActiveTripViewModel;
import com.example.fp_cabs.viewmodel.AlbumViewModel;
import com.example.fp_cabs.viewmodel.AuthViewModel;
import com.example.fp_cabs.viewmodel.ChatPlannerViewModel;
import com.example.fp_cabs.viewmodel.PreviewViewModel;

/**
 * ViewModelProvider.Factory constructing Java ViewModels with required dependencies.
 */
public final class CabsViewModelFactory implements ViewModelProvider.Factory {
    private final AuthRepository authRepository;
    private final ItineraryRepository itineraryRepository;
    private final PhotoRepository photoRepository;
    private final ThemePreferenceManager themePreferenceManager;
    private final GeminiApiClient geminiApiClient;
    private final GeoapifyApiClient geoapifyApiClient;
    private final ItineraryScheduler itineraryScheduler;
    private final LocationTracker locationTracker;
    private final CompassSensorManager compassSensorManager;
    private final AppExecutors executors;

    public CabsViewModelFactory(
            @NonNull AuthRepository authRepository,
            @NonNull ItineraryRepository itineraryRepository,
            @NonNull PhotoRepository photoRepository,
            @NonNull ThemePreferenceManager themePreferenceManager,
            @NonNull GeminiApiClient geminiApiClient,
            @NonNull GeoapifyApiClient geoapifyApiClient,
            @NonNull ItineraryScheduler itineraryScheduler,
            @NonNull LocationTracker locationTracker,
            @NonNull CompassSensorManager compassSensorManager,
            @NonNull AppExecutors executors
    ) {
        this.authRepository = authRepository;
        this.itineraryRepository = itineraryRepository;
        this.photoRepository = photoRepository;
        this.themePreferenceManager = themePreferenceManager;
        this.geminiApiClient = geminiApiClient;
        this.geoapifyApiClient = geoapifyApiClient;
        this.itineraryScheduler = itineraryScheduler;
        this.locationTracker = locationTracker;
        this.compassSensorManager = compassSensorManager;
        this.executors = executors;
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(AuthViewModel.class)) {
            return (T) new AuthViewModel(authRepository, itineraryRepository, themePreferenceManager);
        }
        if (modelClass.isAssignableFrom(ChatPlannerViewModel.class)) {
            return (T) new ChatPlannerViewModel(geminiApiClient, itineraryScheduler, itineraryRepository, locationTracker);
        }
        if (modelClass.isAssignableFrom(PreviewViewModel.class)) {
            return (T) new PreviewViewModel(authRepository, itineraryRepository, geoapifyApiClient, itineraryScheduler, executors);
        }
        if (modelClass.isAssignableFrom(ActiveTripViewModel.class)) {
            return (T) new ActiveTripViewModel(
                    authRepository,
                    itineraryRepository,
                    photoRepository,
                    locationTracker,
                    compassSensorManager,
                    geoapifyApiClient,
                    geminiApiClient,
                    executors
            );
        }
        if (modelClass.isAssignableFrom(AlbumViewModel.class)) {
            return (T) new AlbumViewModel(authRepository, itineraryRepository, photoRepository, executors);
        }
        throw new IllegalArgumentException("Unknown ViewModel class: " + modelClass.getName());
    }
}
