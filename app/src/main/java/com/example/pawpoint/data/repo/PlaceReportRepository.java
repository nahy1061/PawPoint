package com.example.pawpoint.data.repo;

import android.content.Context;

import com.example.pawpoint.R;
import com.example.pawpoint.data.Place;
import com.example.pawpoint.util.AuthErrorMapper;
import com.example.pawpoint.util.SessionManager;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

/**
 * Sends a "wrong info" report to Firestore collection placeReports/{uid}_{placeKey}.
 * The document id gives one report per user per place; updating it replaces the reason.
 * The app owner reviews reports in the Firebase console.
 */
public final class PlaceReportRepository {

    public interface Callback {
        void onSuccess();

        void onError(String message);
    }

    private PlaceReportRepository() {
    }

    /** Stable key for a sample, OSM or Firestore place (safe inside a document id). */
    public static String placeKey(Place p) {
        if (p.getCloudId() != null && !p.getCloudId().trim().isEmpty()) {
            return "place_" + safe(p.getCloudId());
        }
        if (p.getOsmId() != null && !p.getOsmId().trim().isEmpty()) {
            return "osm_" + safe(p.getOsmId());
        }
        return "sample_" + p.getId();
    }

    public static String reportId(String uid, Place p) {
        return uid + "_" + placeKey(p);
    }

    private static String safe(String value) {
        return value.trim().replaceAll("[^A-Za-z0-9_-]", "_");
    }

    public static void report(Context context, Place place, String reason, Callback cb) {
        final Context app = context.getApplicationContext();
        SessionManager session = new SessionManager(app);
        String uid = session.getUid();
        if (!session.isLoggedIn() || uid == null || uid.isEmpty()) {
            cb.onError(app.getString(R.string.error_report_signin));
            return;
        }

        Map<String, Object> report = new HashMap<>();
        String name = place.getName() == null ? "" : place.getName().trim();
        String source = place.getSource();
        if (!Place.SOURCE_SAMPLE.equals(source) && !Place.SOURCE_OSM.equals(source)
                && !Place.SOURCE_USER.equals(source)) {
            source = Place.SOURCE_SAMPLE;
        }
        report.put("reporterUid", uid);
        report.put("placeKey", placeKey(place));
        // The Firestore rule needs a non-empty name; saved places normally always have one.
        report.put("placeName", name.isEmpty() ? "Unknown place" : name);
        report.put("placeSource", source);
        report.put("reason", reason);
        report.put("createdAt", System.currentTimeMillis());

        FirebaseFirestore.getInstance().collection("placeReports")
                .document(reportId(uid, place))
                .set(report)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        cb.onSuccess();
                    } else {
                        Exception e = task.getException();
                        String message = e == null
                                ? app.getString(R.string.error_report_failed)
                                : AuthErrorMapper.message(app, e);
                        cb.onError(message);
                    }
                });
    }
}
