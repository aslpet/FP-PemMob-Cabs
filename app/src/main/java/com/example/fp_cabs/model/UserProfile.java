package com.example.fp_cabs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * User profile stored in Firestore users/{uid}.
 */
public class UserProfile {
    private String uid = "";
    private String displayName = "";
    private String email = "";
    private long createdAt = 0L;

    public UserProfile() {
    }

    public UserProfile(@NonNull String uid, @NonNull String displayName, @NonNull String email, long createdAt) {
        this.uid = uid;
        this.displayName = displayName;
        this.email = email;
        this.createdAt = createdAt;
    }

    @NonNull
    public String getUid() {
        return uid != null ? uid : "";
    }

    public void setUid(@Nullable String uid) {
        this.uid = uid != null ? uid : "";
    }

    @NonNull
    public String getDisplayName() {
        return displayName != null ? displayName : "";
    }

    public void setDisplayName(@Nullable String displayName) {
        this.displayName = displayName != null ? displayName : "";
    }

    @NonNull
    public String getEmail() {
        return email != null ? email : "";
    }

    public void setEmail(@Nullable String email) {
        this.email = email != null ? email : "";
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }
}
