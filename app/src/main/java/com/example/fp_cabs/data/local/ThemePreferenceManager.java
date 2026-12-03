package com.example.fp_cabs.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

/**
 * Persists and exposes the user's selected theme mode (System, Light, Dark).
 */
public final class ThemePreferenceManager {
    public enum ThemeMode {
        SYSTEM,
        LIGHT,
        DARK
    }

    private static final String PREFS_NAME = "cabs_preferences";
    private static final String KEY_THEME_MODE = "theme_mode";

    private final SharedPreferences prefs;
    private final MutableLiveData<ThemeMode> themeModeLiveData;

    public ThemePreferenceManager(@NonNull Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.themeModeLiveData = new MutableLiveData<>(loadThemeMode());
    }

    @NonNull
    public LiveData<ThemeMode> getThemeMode() {
        return themeModeLiveData;
    }

    @NonNull
    public ThemeMode getCurrentThemeMode() {
        ThemeMode value = themeModeLiveData.getValue();
        return value != null ? value : ThemeMode.SYSTEM;
    }

    public void setThemeMode(@NonNull ThemeMode mode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name()).apply();
        themeModeLiveData.setValue(mode);
    }

    @NonNull
    private ThemeMode loadThemeMode() {
        String raw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name());
        if (raw == null) {
            return ThemeMode.SYSTEM;
        }
        try {
            return ThemeMode.valueOf(raw);
        } catch (IllegalArgumentException ignored) {
            return ThemeMode.SYSTEM;
        }
    }
}
