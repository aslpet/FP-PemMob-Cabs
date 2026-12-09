package com.example.fp_cabs;

import android.app.Application;

import androidx.annotation.NonNull;

import com.example.fp_cabs.data.local.AppLocalDatabase;
import com.example.fp_cabs.data.local.LocalPhotoStorage;
import com.example.fp_cabs.data.local.OnboardingPreferences;
import com.example.fp_cabs.data.local.ThemePreferenceManager;
import com.example.fp_cabs.data.local.TraveledDistanceStore;
import com.example.fp_cabs.data.remote.ApiConfigManager;
import com.example.fp_cabs.data.remote.GeminiApiClient;
import com.example.fp_cabs.data.remote.TomTomApiClient;
import com.example.fp_cabs.data.repository.AuthRepository;
import com.example.fp_cabs.data.repository.ItineraryRepository;
import com.example.fp_cabs.data.repository.PlacePhotoRepository;
import com.example.fp_cabs.data.repository.PhotoRepository;
import com.example.fp_cabs.domain.ItineraryScheduler;
import com.example.fp_cabs.sensor.CameraCaptureManager;
import com.example.fp_cabs.sensor.CompassSensorManager;
import com.example.fp_cabs.sensor.LocationTracker;
import com.example.fp_cabs.sensor.PlaceNameResolver;
import com.example.fp_cabs.util.AppExecutors;

import org.maplibre.android.MapLibre;

/**
 * Application class & Java Service Locator wiring repositories, sensors, and ViewModels.
 */
public class CabsApp extends Application {
    private AppExecutors executors;
    private ThemePreferenceManager themePreferenceManager;
    private OnboardingPreferences onboardingPreferences;
    private AuthRepository authRepository;
    private ItineraryRepository itineraryRepository;
    private PhotoRepository photoRepository;
    private ApiConfigManager apiConfigManager;
    private GeminiApiClient geminiApiClient;
    private TomTomApiClient tomTomApiClient;
    private ItineraryScheduler itineraryScheduler;
    private LocationTracker locationTracker;
    private PlaceNameResolver placeNameResolver;
    private CompassSensorManager compassSensorManager;
    private CameraCaptureManager cameraCaptureManager;
    private CabsViewModelFactory viewModelFactory;
    private PlacePhotoRepository placePhotoRepository;

    @Override
    public void onCreate() {
        super.onCreate();
        MapLibre.getInstance(this);

        executors = new AppExecutors();
        themePreferenceManager = new ThemePreferenceManager(this);
        onboardingPreferences = new OnboardingPreferences(this);
        authRepository = new AuthRepository(this);
        itineraryRepository = new ItineraryRepository(this);

        AppLocalDatabase localDb = AppLocalDatabase.getInstance(this);
        LocalPhotoStorage photoStorage = new LocalPhotoStorage(this);
        photoRepository = new PhotoRepository(
                localDb.tripPhotoDao(),
                photoStorage,
                itineraryRepository,
                executors
        );

        apiConfigManager = new ApiConfigManager(this);
        apiConfigManager.initialize();

        geminiApiClient = new GeminiApiClient(executors, apiConfigManager, authRepository);
        tomTomApiClient = new TomTomApiClient(apiConfigManager, authRepository);
        itineraryScheduler = new ItineraryScheduler(geminiApiClient, tomTomApiClient, executors);

        locationTracker = new LocationTracker(this);
        placeNameResolver = new PlaceNameResolver(this, executors);
        compassSensorManager = new CompassSensorManager(this);
        placePhotoRepository = new PlacePhotoRepository(this, executors);
        cameraCaptureManager = new CameraCaptureManager(this, photoRepository, executors);

        viewModelFactory = new CabsViewModelFactory(
                authRepository,
                itineraryRepository,
                photoRepository,
                themePreferenceManager,
                onboardingPreferences,
                geminiApiClient,
                tomTomApiClient,
                itineraryScheduler,
                locationTracker,
                placeNameResolver,
                compassSensorManager,
                new TraveledDistanceStore(this),
                executors
        );
    }

    @NonNull
    public CabsViewModelFactory getViewModelFactory() {
        return viewModelFactory;
    }

    @NonNull
    public CameraCaptureManager getCameraCaptureManager() {
        return cameraCaptureManager;
    }

    @NonNull
    public AuthRepository getAuthRepository() {
        return authRepository;
    }

    @NonNull
    public ApiConfigManager getApiConfigManager() {
        return apiConfigManager;
    }

    /** Foto tempat dari Wikipedia; dibaca langsung oleh komponen foto di UI. */
    @NonNull
    public PlacePhotoRepository getPlacePhotoRepository() {
        return placePhotoRepository;
    }
}
