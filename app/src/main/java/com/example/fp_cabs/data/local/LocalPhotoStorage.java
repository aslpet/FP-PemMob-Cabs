package com.example.fp_cabs.data.local;

import android.content.Context;

import androidx.annotation.NonNull;

import java.io.File;

/**
 * Manages private local JPEG storage under filesDir/trip_photos/{uid}/{itineraryId}/.
 */
public final class LocalPhotoStorage {
    private final File rootDir;

    public LocalPhotoStorage(@NonNull Context context) {
        this.rootDir = new File(context.getApplicationContext().getFilesDir(), "trip_photos");
    }

    @NonNull
    public File createOutputPhotoFile(@NonNull String uid, @NonNull String itineraryId) {
        File dir = getItineraryDir(uid, itineraryId);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        String fileName = "photo_" + System.currentTimeMillis() + ".jpg";
        return new File(dir, fileName);
    }

    public boolean fileExists(@NonNull String filePath) {
        if (filePath.isEmpty()) {
            return false;
        }
        File file = new File(filePath);
        return file.exists() && file.length() > 0;
    }

    public boolean deleteFile(@NonNull String filePath) {
        if (filePath.isEmpty()) {
            return false;
        }
        File file = new File(filePath);
        return !file.exists() || file.delete();
    }

    public void deleteItineraryFolder(@NonNull String uid, @NonNull String itineraryId) {
        File dir = getItineraryDir(uid, itineraryId);
        deleteRecursively(dir);
    }

    @NonNull
    private File getItineraryDir(@NonNull String uid, @NonNull String itineraryId) {
        String safeUid = sanitizeSegment(uid);
        String safeItin = sanitizeSegment(itineraryId);
        return new File(new File(rootDir, safeUid), safeItin);
    }

    @NonNull
    private String sanitizeSegment(@NonNull String segment) {
        String trimmed = segment.trim();
        if (trimmed.isEmpty()) {
            return "default";
        }
        return trimmed.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private void deleteRecursively(@NonNull File file) {
        if (!file.exists()) {
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}
