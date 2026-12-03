package com.example.fp_cabs.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.fp_cabs.model.Itinerary;
import com.example.fp_cabs.util.ResultCallback;
import com.google.firebase.FirebaseApp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Cloud Firestore repository for user-scoped itineraries (users/{uid}/itineraries/{id}),
 * plus an in-memory draft cache for newly generated itineraries prior to saving.
 */
public final class ItineraryRepository {
    private static final String MSG_FIREBASE_MISSING =
            "Firebase belum dikonfigurasi. Tambahkan app/google-services.json terlebih dahulu.";

    private final Context appContext;
    private final MutableLiveData<List<Itinerary>> itinerariesLiveData =
            new MutableLiveData<>(Collections.emptyList());

    @Nullable
    private ListenerRegistration activeListener;
    @Nullable
    private String listeningUid;
    @Nullable
    private Itinerary draftItinerary;

    public ItineraryRepository(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
    }

    private boolean isFirebaseReady() {
        return !FirebaseApp.getApps(appContext).isEmpty();
    }

    public void setDraftItinerary(@Nullable Itinerary itinerary) {
        this.draftItinerary = itinerary != null ? itinerary.copy() : null;
    }

    @Nullable
    public Itinerary getDraftItinerary() {
        return draftItinerary != null ? draftItinerary.copy() : null;
    }

    @NonNull
    public LiveData<List<Itinerary>> observeItineraries(@Nullable String uid) {
        if (uid == null || uid.isEmpty() || !isFirebaseReady()) {
            stopObserving();
            itinerariesLiveData.setValue(Collections.emptyList());
            return itinerariesLiveData;
        }
        if (uid.equals(listeningUid) && activeListener != null) {
            return itinerariesLiveData;
        }
        stopObserving();
        listeningUid = uid;
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        activeListener = db.collection("users")
                .document(uid)
                .collection("itineraries")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null || snapshot == null) {
                        return;
                    }
                    List<Itinerary> list = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        Itinerary item = doc.toObject(Itinerary.class);
                        if (item != null) {
                            if (item.getId().isEmpty()) {
                                item.setId(doc.getId());
                            }
                            list.add(item);
                        }
                    }
                    itinerariesLiveData.setValue(Collections.unmodifiableList(list));
                });
        return itinerariesLiveData;
    }

    public void stopObserving() {
        if (activeListener != null) {
            activeListener.remove();
            activeListener = null;
        }
        listeningUid = null;
    }

    public void getItineraryById(
            @NonNull String uid,
            @NonNull String itineraryId,
            @NonNull ResultCallback<Itinerary> callback
    ) {
        if (draftItinerary != null && itineraryId.equals(draftItinerary.getId())) {
            callback.onSuccess(draftItinerary.copy());
            return;
        }
        if (!isFirebaseReady()) {
            callback.onError(MSG_FIREBASE_MISSING);
            return;
        }
        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection("itineraries")
                .document(itineraryId)
                .get()
                .addOnSuccessListener(doc -> {
                    Itinerary item = doc.toObject(Itinerary.class);
                    if (item != null) {
                        if (item.getId().isEmpty()) {
                            item.setId(doc.getId());
                        }
                        callback.onSuccess(item);
                    } else {
                        callback.onError("Itinerary tidak ditemukan.");
                    }
                })
                .addOnFailureListener(e -> callback.onError(
                        e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Gagal memuat itinerary."
                ));
    }

    public void saveItinerary(
            @NonNull String uid,
            @NonNull Itinerary itinerary,
            @NonNull ResultCallback<Itinerary> callback
    ) {
        Itinerary toSave = itinerary.copy();
        long now = System.currentTimeMillis();
        if (toSave.getId().isEmpty() || toSave.getId().startsWith("draft_")) {
            toSave.setId("itin_" + now + "_" + UUID.randomUUID().toString().substring(0, 6));
        }
        if (toSave.getCreatedAt() <= 0L) {
            toSave.setCreatedAt(now);
        }
        toSave.setUserId(uid);
        toSave.setUpdatedAt(now);

        if (!isFirebaseReady()) {
            setDraftItinerary(toSave);
            callback.onError(MSG_FIREBASE_MISSING);
            return;
        }

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection("itineraries")
                .document(toSave.getId())
                .set(toSave)
                .addOnSuccessListener(unused -> {
                    if (draftItinerary != null && (draftItinerary.getId().equals(itinerary.getId())
                            || draftItinerary.getId().equals(toSave.getId()))) {
                        draftItinerary = null;
                    }
                    callback.onSuccess(toSave);
                })
                .addOnFailureListener(e -> callback.onError(
                        e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Gagal menyimpan itinerary."
                ));
    }

    public void incrementPhotoCount(@NonNull String uid, @NonNull String itineraryId, int delta) {
        if (!isFirebaseReady() || uid.isEmpty() || itineraryId.isEmpty()) {
            return;
        }
        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection("itineraries")
                .document(itineraryId)
                .update(
                        "photoCount", FieldValue.increment(delta),
                        "updatedAt", System.currentTimeMillis()
                );
    }

    public void deleteItinerary(
            @NonNull String uid,
            @NonNull String itineraryId,
            @NonNull ResultCallback<Void> callback
    ) {
        if (!isFirebaseReady()) {
            callback.onError(MSG_FIREBASE_MISSING);
            return;
        }
        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection("itineraries")
                .document(itineraryId)
                .delete()
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Gagal menghapus itinerary."
                ));
    }
}
