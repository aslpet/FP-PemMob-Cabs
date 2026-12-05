package com.example.fp_cabs.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.fp_cabs.model.UserProfile;
import com.example.fp_cabs.util.ResultCallback;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GetTokenResult;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Handles Firebase Email/Password authentication and user profile persistence.
 */
public final class AuthRepository {
    private static final String MSG_FIREBASE_MISSING =
            "Firebase belum dikonfigurasi. Tambahkan app/google-services.json terlebih dahulu.";

    private final Context appContext;

    public AuthRepository(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
    }

    public boolean isFirebaseConfigured() {
        return !FirebaseApp.getApps(appContext).isEmpty();
    }

    @Nullable
    private FirebaseAuth getAuthOrNull() {
        if (!isFirebaseConfigured()) {
            return null;
        }
        return FirebaseAuth.getInstance();
    }

    @Nullable
    private FirebaseFirestore getFirestoreOrNull() {
        if (!isFirebaseConfigured()) {
            return null;
        }
        return FirebaseFirestore.getInstance();
    }

    public boolean isLoggedIn() {
        FirebaseAuth auth = getAuthOrNull();
        return auth != null && auth.getCurrentUser() != null;
    }

    @Nullable
    public String getCurrentUserId() {
        FirebaseAuth auth = getAuthOrNull();
        FirebaseUser user = auth != null ? auth.getCurrentUser() : null;
        return user != null ? user.getUid() : null;
    }

    @Nullable
    public UserProfile getCurrentUserProfile() {
        FirebaseAuth auth = getAuthOrNull();
        FirebaseUser user = auth != null ? auth.getCurrentUser() : null;
        if (user == null) {
            return null;
        }
        String name = user.getDisplayName() != null ? user.getDisplayName() : "";
        String email = user.getEmail() != null ? user.getEmail() : "";
        if (name.isEmpty() && email.contains("@")) {
            name = email.substring(0, email.indexOf('@'));
        }
        return new UserProfile(user.getUid(), name, email, 0L);
    }

    public void login(
            @NonNull String email,
            @NonNull String password,
            @NonNull ResultCallback<UserProfile> callback
    ) {
        FirebaseAuth auth = getAuthOrNull();
        if (auth == null) {
            callback.onError(MSG_FIREBASE_MISSING);
            return;
        }
        auth.signInWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener(authResult -> {
                    UserProfile profile = getCurrentUserProfile();
                    if (profile != null) {
                        callback.onSuccess(profile);
                    } else {
                        callback.onError("Gagal membaca data akun setelah login.");
                    }
                })
                .addOnFailureListener(e -> callback.onError(mapFirebaseError(e)));
    }

    public void register(
            @NonNull String displayName,
            @NonNull String email,
            @NonNull String password,
            @NonNull ResultCallback<UserProfile> callback
    ) {
        FirebaseAuth auth = getAuthOrNull();
        if (auth == null) {
            callback.onError(MSG_FIREBASE_MISSING);
            return;
        }
        String cleanName = displayName.trim();
        String cleanEmail = email.trim();

        auth.createUserWithEmailAndPassword(cleanEmail, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = authResult.getUser();
                    if (firebaseUser == null) {
                        callback.onError("Akun gagal dibuat. Silakan coba lagi.");
                        return;
                    }
                    UserProfileChangeRequest profileUpdate = new UserProfileChangeRequest.Builder()
                            .setDisplayName(cleanName)
                            .build();
                    firebaseUser.updateProfile(profileUpdate)
                            .addOnCompleteListener(task -> {
                                UserProfile profile = new UserProfile(
                                        firebaseUser.getUid(),
                                        cleanName,
                                        cleanEmail,
                                        System.currentTimeMillis()
                                );
                                FirebaseFirestore db = getFirestoreOrNull();
                                if (db != null) {
                                    db.collection("users")
                                            .document(firebaseUser.getUid())
                                            .set(profile)
                                            .addOnSuccessListener(unused -> callback.onSuccess(profile))
                                            .addOnFailureListener(err -> callback.onSuccess(profile));
                                } else {
                                    callback.onSuccess(profile);
                                }
                            });
                })
                .addOnFailureListener(e -> callback.onError(mapFirebaseError(e)));
    }

    @Nullable
    public String getIdTokenBlocking(boolean forceRefresh, long timeoutSeconds) throws IOException {
        FirebaseAuth auth = getAuthOrNull();
        FirebaseUser user = auth != null ? auth.getCurrentUser() : null;
        if (user == null) {
            return null;
        }
        try {
            GetTokenResult result = Tasks.await(
                    user.getIdToken(forceRefresh),
                    Math.max(1L, timeoutSeconds),
                    TimeUnit.SECONDS
            );
            return result != null ? result.getToken() : null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Pengambilan token sesi dibatalkan.", e);
        } catch (Exception e) {
            throw new IOException("Gagal mengambil Firebase ID Token.", e);
        }
    }

    public void logout() {
        FirebaseAuth auth = getAuthOrNull();
        if (auth != null) {
            auth.signOut();
        }
    }

    @NonNull
    private String mapFirebaseError(@NonNull Exception e) {
        if (e instanceof FirebaseNetworkException) {
            return "Tidak ada koneksi internet. Periksa jaringanmu dan coba lagi.";
        }
        if (e instanceof FirebaseAuthInvalidUserException) {
            return "Akun dengan email tersebut belum terdaftar.";
        }
        if (e instanceof FirebaseAuthInvalidCredentialsException) {
            return "Email atau password salah. Silakan periksa kembali.";
        }
        if (e instanceof FirebaseAuthUserCollisionException) {
            return "Email ini sudah terdaftar. Silakan masuk dengan akun yang ada.";
        }
        String msg = e.getLocalizedMessage();
        return (msg != null && !msg.isEmpty()) ? msg : "Terjadi kesalahan autentikasi.";
    }
}
