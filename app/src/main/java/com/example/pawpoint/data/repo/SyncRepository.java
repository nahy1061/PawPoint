package com.example.pawpoint.data.repo;

import android.content.Context;

import androidx.annotation.Nullable;

import com.example.pawpoint.R;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.Place;
import com.example.pawpoint.util.AuthErrorMapper;
import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.SyncPolicy;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Stages 2 and 3 sync between SQLite and Firestore.
 * - users/{uid}: the signed-in user's name/email (owner only).
 * - places/{cloudId}: signed-in users read all public user-added places (Explore discovery).
 *   Only rows owned by the signed-in user are pushed or deleted (source = user).
 * Merge rule: last write wins using updatedAt (see SyncPolicy).
 */
public final class SyncRepository {

    public interface Callback {
        void onFinished(int pulled, int pushed, @Nullable String error);
    }

    private SyncRepository() {
    }

    /** Fire-and-forget sync used after login, when MainActivity opens, and after saving a place. */
    public static void syncIfSignedIn(Context context) {
        syncIfSignedIn(context, null);
    }

    public static void syncIfSignedIn(Context context, @Nullable Callback cb) {
        SessionManager session = new SessionManager(context);
        String uid = session.getUid();
        if (!session.isLoggedIn() || uid.isEmpty()) {
            if (cb != null) {
                cb.onFinished(0, 0, null);
            }
            return;
        }
        final Context app = context.getApplicationContext();
        String name = session.getName();
        String email = session.getEmail();

        // 1) Make sure the profile document exists (and is up to date).
        upsertProfile(app, uid, name, email, () ->
                // 2) Pull and push user places.
                syncPlaces(app, uid, cb));
    }

    private static void upsertProfile(Context app, String uid, String name, String email,
                                      Runnable onDone) {
        Map<String, Object> profile = new HashMap<>();
        profile.put("name", name);
        profile.put("email", email);
        profile.put("updatedAt", System.currentTimeMillis());
        FirebaseFirestore.getInstance().collection("users").document(uid)
                .set(profile, SetOptions.merge())
                .addOnCompleteListener(task -> onDone.run());
    }

    private static void syncPlaces(Context app, String uid, @Nullable Callback cb) {
        CollectionReference placesRef = FirebaseFirestore.getInstance().collection("places");
        // Stage 3 Explore discovery: read public user places from all accounts.
        // Own rows are still the only ones pushed below, and sample/OSM rows never sync.
        placesRef.get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                if (cb != null) {
                    cb.onFinished(0, 0, errorText(app, task.getException()));
                }
                return;
            }

            DBHelper db = DBHelper.getInstance(app);
            Map<String, Long> remoteUpdatedAt = new HashMap<>();
            int pulled = 0;

            // Pull: newer remote rows overwrite the local copy.
            for (QueryDocumentSnapshot doc : task.getResult()) {
                Place remote = fromDocument(doc);
                if (remote == null) {
                    continue;
                }
                remoteUpdatedAt.put(doc.getId(), remote.getUpdatedAt());
                Place local = db.getPlaceByCloudId(doc.getId());
                if (local == null) {
                    db.insertPlace(remote);
                    pulled++;
                } else if (SyncPolicy.remoteShouldOverwrite(local.getUpdatedAt(), remote.getUpdatedAt())) {
                    remote.setId(local.getId());
                    db.updatePlace(remote);
                    pulled++;
                }
            }

            final int pulledCount = pulled;

            // Push: new local places, or local edits newer than the remote copy.
            List<Task<Void>> pushes = new ArrayList<>();
            int[] pushed = {0};
            for (Place local : db.getUserPlaces(uid)) {
                if (!SyncPolicy.canSyncPlace(local.getSource(), local.getOwnerUid())) {
                    continue;
                }
                Long remoteAt = local.getCloudId() == null ? null : remoteUpdatedAt.get(local.getCloudId());
                boolean hasRemoteCopy = remoteAt != null;
                long remoteTime = hasRemoteCopy ? remoteAt : -1;
                if (!SyncPolicy.localShouldPush(hasRemoteCopy, local.getUpdatedAt(), remoteTime)) {
                    continue;
                }
                DocumentReference ref = local.getCloudId() != null
                        ? placesRef.document(local.getCloudId())
                        : placesRef.document();
                if (local.getCloudId() == null) {
                    // Remember the generated document id so the next sync finds this row.
                    local.setCloudId(ref.getId());
                    db.updatePlace(local);
                }
                pushes.add(ref.set(toMap(local)).addOnCompleteListener(setTask -> {
                    if (setTask.isSuccessful()) {
                        pushed[0]++;
                    }
                }));
            }

            if (pushes.isEmpty()) {
                if (cb != null) {
                    cb.onFinished(pulled, 0, null);
                }
                return;
            }
            Tasks.whenAll(pushes).addOnCompleteListener(allTask -> {
                String error = null;
                if (!allTask.isSuccessful()) {
                    error = errorText(app, allTask.getException());
                }
                if (cb != null) {
                    cb.onFinished(pulledCount, pushed[0], error);
                }
            });
        });
    }

    /** Deletes the cloud copy of a user-added place (only the owner is allowed by rules). */
    public static void deleteRemotePlace(Context context, Place place) {
        if (place == null || place.getCloudId() == null) {
            return;
        }
        SessionManager session = new SessionManager(context);
        if (!SyncPolicy.canSyncPlace(place.getSource(), place.getOwnerUid())
                || !place.getOwnerUid().equals(session.getUid())) {
            return;
        }
        FirebaseFirestore.getInstance().collection("places")
                .document(place.getCloudId()).delete();
    }

    private static Map<String, Object> toMap(Place p) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", p.getName());
        m.put("category", p.getCategory());
        m.put("address", p.getAddress());
        m.put("phone", p.getPhone() == null ? "" : p.getPhone());
        m.put("whatsapp", p.getWhatsapp() == null ? "" : p.getWhatsapp());
        m.put("lat", p.getLat());
        m.put("lng", p.getLng());
        m.put("is24h", p.isOpen24());
        m.put("rating", p.getRating());
        m.put("source", Place.SOURCE_USER);
        m.put("ownerUid", p.getOwnerUid());
        m.put("updatedAt", p.getUpdatedAt());
        if (p.getCity() != null && !p.getCity().trim().isEmpty()) {
            m.put("city", p.getCity().trim());
        }
        return m;
    }

    private static Place fromDocument(QueryDocumentSnapshot doc) {
        String name = doc.getString("name");
        String category = doc.getString("category");
        if (name == null || name.trim().isEmpty() || category == null || category.isEmpty()) {
            return null;
        }
        Place p = new Place();
        p.setCloudId(doc.getId());
        p.setName(name);
        p.setCategory(category);
        p.setAddress(nullToEmpty(doc.getString("address")));
        p.setPhone(nullToEmpty(doc.getString("phone")));
        p.setWhatsapp(nullToEmpty(doc.getString("whatsapp")));
        Double lat = doc.getDouble("lat");
        Double lng = doc.getDouble("lng");
        p.setLat(lat == null ? 0 : lat);
        p.setLng(lng == null ? 0 : lng);
        Boolean is24h = doc.getBoolean("is24h");
        p.setOpen24(is24h != null && is24h);
        Double rating = doc.getDouble("rating");
        p.setRating(rating == null ? 0 : rating);
        Long updatedAt = doc.getLong("updatedAt");
        p.setUpdatedAt(updatedAt == null ? 0 : updatedAt);
        p.setOwnerUid(doc.getString("ownerUid"));
        p.setCity(doc.getString("city"));
        p.setSource(Place.SOURCE_USER);
        p.setUserAdded(true);
        p.setFavourite(false);
        return p;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String errorText(Context app, @Nullable Exception e) {
        if (e == null) {
            return app.getString(R.string.error_auth_generic);
        }
        return AuthErrorMapper.message(app, e);
    }
}
