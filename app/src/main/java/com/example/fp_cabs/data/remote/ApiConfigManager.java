package com.example.fp_cabs.data.remote;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.fp_cabs.BuildConfig;
import com.example.fp_cabs.R;
import com.google.firebase.FirebaseApp;
import com.google.firebase.remoteconfig.ConfigUpdate;
import com.google.firebase.remoteconfig.ConfigUpdateListener;
import com.google.firebase.remoteconfig.FirebaseRemoteConfig;
import com.google.firebase.remoteconfig.FirebaseRemoteConfigException;
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Manages dynamic API endpoints, model selection, and client map keys via Firebase Remote Config
 * with real-time update support and optional local BuildConfig fallback.
 */
public final class ApiConfigManager {
    private static final String TAG = "ApiConfigManager";

    public static final String KEY_PROXY_BASE_URL = "proxy_base_url";
    public static final String KEY_GEMINI_MODEL = "gemini_model";
    public static final String KEY_GEMINI_FALLBACK_MODELS = "gemini_fallback_models";
    public static final String KEY_TOMTOM_MAP_API_KEY = "tomtom_map_api_key";
    public static final String KEY_TOMTOM_MAP_STYLE_VERSION = "tomtom_map_style_version";

    public static final String DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite";
    public static final String DEFAULT_GEMINI_FALLBACK_MODELS = "gemini-3.1-flash-lite,gemini-3.8-flash";
    public static final String DEFAULT_TOMTOM_MAP_STYLE_VERSION = "22.*";

    public static final class ApiConfigSnapshot {
        private final String proxyBaseUrl;
        private final String geminiModel;
        private final List<String> geminiFallbackModels;
        private final String tomTomMapApiKey;
        private final String tomTomMapStyleVersion;
        private final boolean remoteLoaded;

        public ApiConfigSnapshot(
                @NonNull String proxyBaseUrl,
                @NonNull String geminiModel,
                @NonNull List<String> geminiFallbackModels,
                @NonNull String tomTomMapApiKey,
                @NonNull String tomTomMapStyleVersion,
                boolean remoteLoaded
        ) {
            this.proxyBaseUrl = proxyBaseUrl;
            this.geminiModel = geminiModel;
            this.geminiFallbackModels = Collections.unmodifiableList(new ArrayList<>(geminiFallbackModels));
            this.tomTomMapApiKey = tomTomMapApiKey;
            this.tomTomMapStyleVersion = tomTomMapStyleVersion;
            this.remoteLoaded = remoteLoaded;
        }

        @NonNull
        public String getProxyBaseUrl() {
            return proxyBaseUrl;
        }

        @NonNull
        public String getGeminiModel() {
            return geminiModel;
        }

        @NonNull
        public List<String> getGeminiFallbackModels() {
            return geminiFallbackModels;
        }

        @NonNull
        public String getTomTomMapApiKey() {
            return tomTomMapApiKey;
        }

        @NonNull
        public String getTomTomMapStyleVersion() {
            return tomTomMapStyleVersion;
        }

        public boolean isRemoteLoaded() {
            return remoteLoaded;
        }
    }

    private final Context appContext;
    private final MutableLiveData<ApiConfigSnapshot> configLiveData;
    private final CountDownLatch initialFetchLatch = new CountDownLatch(1);
    private volatile ApiConfigSnapshot currentSnapshot;

    public ApiConfigManager(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.currentSnapshot = buildFallbackSnapshot(false);
        this.configLiveData = new MutableLiveData<>(this.currentSnapshot);
    }

    public void initialize() {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            refreshFallbackSnapshot(false);
            initialFetchLatch.countDown();
            return;
        }

        FirebaseRemoteConfig remoteConfig = FirebaseRemoteConfig.getInstance();
        long minFetchInterval = BuildConfig.DEBUG ? 0L : 300L;
        FirebaseRemoteConfigSettings settings = new FirebaseRemoteConfigSettings.Builder()
                .setMinimumFetchIntervalInSeconds(minFetchInterval)
                .build();

        remoteConfig.setConfigSettingsAsync(settings);
        remoteConfig.setDefaultsAsync(R.xml.remote_config_defaults);
        refreshFromRemoteConfig(remoteConfig, false);

        remoteConfig.fetchAndActivate().addOnCompleteListener(task -> {
            refreshFromRemoteConfig(remoteConfig, task.isSuccessful());
            initialFetchLatch.countDown();
        });

        remoteConfig.addOnConfigUpdateListener(new ConfigUpdateListener() {
            @Override
            public void onUpdate(@NonNull ConfigUpdate configUpdate) {
                remoteConfig.activate().addOnCompleteListener(task ->
                        refreshFromRemoteConfig(remoteConfig, true));
            }

            @Override
            public void onError(@NonNull FirebaseRemoteConfigException error) {
                Log.w(TAG, "Remote Config real-time listener error: " + error.getMessage());
            }
        });
    }

    public void ensureLoadedBlocking(long timeoutMs) {
        if (initialFetchLatch.getCount() == 0L) {
            return;
        }
        try {
            initialFetchLatch.await(Math.max(100L, timeoutMs), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @NonNull
    public LiveData<ApiConfigSnapshot> getConfigLiveData() {
        return configLiveData;
    }

    @NonNull
    public ApiConfigSnapshot getSnapshot() {
        return currentSnapshot;
    }

    @NonNull
    public String getProxyBaseUrl() {
        return currentSnapshot.getProxyBaseUrl();
    }

    @NonNull
    public String getGeminiModel() {
        return currentSnapshot.getGeminiModel();
    }

    @NonNull
    public List<String> getGeminiFallbackModels() {
        return currentSnapshot.getGeminiFallbackModels();
    }

    @NonNull
    public String getTomTomMapApiKey() {
        return currentSnapshot.getTomTomMapApiKey();
    }

    @NonNull
    public String getTomTomMapStyleVersion() {
        return currentSnapshot.getTomTomMapStyleVersion();
    }

    @NonNull
    public String getStringParam(@NonNull String key, @NonNull String fallback) {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            return fallback;
        }
        String val = FirebaseRemoteConfig.getInstance().getString(key);
        return (val != null && !val.trim().isEmpty()) ? val.trim() : fallback;
    }

    private void refreshFallbackSnapshot(boolean remoteLoaded) {
        ApiConfigSnapshot next = buildFallbackSnapshot(remoteLoaded);
        currentSnapshot = next;
        configLiveData.postValue(next);
    }

    private void refreshFromRemoteConfig(@NonNull FirebaseRemoteConfig remoteConfig, boolean remoteLoaded) {
        String proxyUrl = normalizeBaseUrl(resolveValue(
                remoteConfig.getString(KEY_PROXY_BASE_URL),
                BuildConfig.PROXY_BASE_URL,
                ""
        ));
        String geminiModel = resolveValue(
                remoteConfig.getString(KEY_GEMINI_MODEL),
                null,
                DEFAULT_GEMINI_MODEL
        );
        String fallbackCsv = resolveValue(
                remoteConfig.getString(KEY_GEMINI_FALLBACK_MODELS),
                null,
                DEFAULT_GEMINI_FALLBACK_MODELS
        );
        String tomTomMapKey = resolveValue(
                remoteConfig.getString(KEY_TOMTOM_MAP_API_KEY),
                BuildConfig.TOMTOM_MAP_API_KEY,
                ""
        );
        String styleVersion = resolveValue(
                remoteConfig.getString(KEY_TOMTOM_MAP_STYLE_VERSION),
                null,
                DEFAULT_TOMTOM_MAP_STYLE_VERSION
        );

        ApiConfigSnapshot next = new ApiConfigSnapshot(
                proxyUrl,
                geminiModel,
                parseCsvList(fallbackCsv),
                tomTomMapKey,
                styleVersion,
                remoteLoaded
        );
        currentSnapshot = next;
        configLiveData.postValue(next);
    }

    @NonNull
    private ApiConfigSnapshot buildFallbackSnapshot(boolean remoteLoaded) {
        return new ApiConfigSnapshot(
                normalizeBaseUrl(BuildConfig.PROXY_BASE_URL),
                DEFAULT_GEMINI_MODEL,
                parseCsvList(DEFAULT_GEMINI_FALLBACK_MODELS),
                resolveValue(null, BuildConfig.TOMTOM_MAP_API_KEY, ""),
                DEFAULT_TOMTOM_MAP_STYLE_VERSION,
                remoteLoaded
        );
    }

    @NonNull
    public static String resolveValue(
            @Nullable String remoteValue,
            @Nullable String localFallback,
            @NonNull String defaultValue
    ) {
        if (remoteValue != null && !remoteValue.trim().isEmpty()) {
            return remoteValue.trim();
        }
        if (localFallback != null && !localFallback.trim().isEmpty()) {
            return localFallback.trim();
        }
        return defaultValue;
    }

    @NonNull
    public static String normalizeBaseUrl(@Nullable String rawUrl) {
        if (rawUrl == null) {
            return "";
        }
        String trimmed = rawUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    @NonNull
    public static List<String> parseCsvList(@Nullable String rawCsv) {
        List<String> items = new ArrayList<>();
        if (rawCsv == null || rawCsv.trim().isEmpty()) {
            return items;
        }
        for (String part : rawCsv.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty() && !items.contains(trimmed)) {
                items.add(trimmed);
            }
        }
        return items;
    }
}
