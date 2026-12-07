package com.example.fp_cabs.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/**
 * Menyimpan apakah layar perkenalan (onboarding) sudah pernah dilihat di perangkat ini.
 */
public final class OnboardingPreferences {
    private static final String PREFS_NAME = "cabs_preferences";
    private static final String KEY_ONBOARDING_SEEN = "onboarding_seen";

    private final SharedPreferences prefs;

    public OnboardingPreferences(@NonNull Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean isOnboardingSeen() {
        return prefs.getBoolean(KEY_ONBOARDING_SEEN, false);
    }

    public void markOnboardingSeen() {
        prefs.edit().putBoolean(KEY_ONBOARDING_SEEN, true).apply();
    }
}
