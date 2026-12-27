package com.example.pawpoint.data.repo;

import android.content.Context;

import com.example.pawpoint.R;
import com.example.pawpoint.model.PriceReport;
import com.example.pawpoint.util.AuthErrorMapper;
import com.example.pawpoint.util.CityCoords;
import com.example.pawpoint.util.NetworkUtils;
import com.example.pawpoint.util.PriceBoardRules;
import com.example.pawpoint.util.SessionManager;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Stage 8: reads and writes user price reports in Firestore prices/{id}.
 * Reads use the phone cache while offline; writes need a connection.
 */
public final class PriceBoardRepository {

    public interface ListCallback {
        void onSuccess(List<PriceReport> reports);

        void onError(String message);
    }

    public interface ActionCallback {
        void onSuccess();

        void onError(String message);
    }

    private PriceBoardRepository() {
    }

    public static void loadByCity(Context context, String rawCity, ListCallback cb) {
        final Context app = context.getApplicationContext();
        SessionManager session = new SessionManager(app);
        if (!session.isLoggedIn() || session.getUid().isEmpty()) {
            cb.onError(app.getString(R.string.error_signin_required));
            return;
        }
        String city = CityCoords.normalize(rawCity);
        if (city == null) {
            cb.onSuccess(new ArrayList<>());
            return;
        }
        Source source = NetworkUtils.isOnline(app) ? Source.SERVER : Source.CACHE;
        FirebaseFirestore.getInstance().collection("prices")
                .whereEqualTo("city", city)
                .get(source)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        cb.onError(errorMessage(app, task.getException()));
                        return;
                    }
                    QuerySnapshot snapshot = task.getResult();
                    List<PriceReport> rows = new ArrayList<>();
                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            PriceReport report = parse(doc);
                            if (PriceBoardRules.isDisplayable(report)) {
                                rows.add(report);
                            }
                        }
                    }
                    cb.onSuccess(PriceBoardRules.visibleSorted(rows));
                });
    }

    public static void addPrice(Context context, PriceReport report, ActionCallback cb) {
        final Context app = context.getApplicationContext();
        SessionManager session = new SessionManager(app);
        String uid = session.getUid();
        if (!session.isLoggedIn() || uid.isEmpty()) {
            cb.onError(app.getString(R.string.error_signin_required));
            return;
        }
        if (!NetworkUtils.isOnline(app)) {
            cb.onError(app.getString(R.string.error_offline_write));
            return;
        }
        if (report == null) {
            cb.onError(app.getString(R.string.prices_error_invalid));
            return;
        }
        long now = System.currentTimeMillis();
        String city = CityCoords.normalize(report.getCity());
        report.setOwnerUid(uid);
        report.setCity(city == null ? "" : city);
        report.setItem(report.getItem().trim());
        report.setBrand(report.getBrand().trim());
        report.setShop(report.getShop().trim());
        report.setCreatedAt(now);
        report.setUpdatedAt(now);
        if (city == null || !PriceBoardRules.isValidReport(report, now)) {
            cb.onError(app.getString(R.string.prices_error_invalid));
            return;
        }

        Map<String, Object> data = new HashMap<>();
        data.put("ownerUid", uid);
        data.put("item", report.getItem());
        data.put("brand", report.getBrand());
        data.put("weightKg", report.getWeightKg());
        data.put("price", report.getPrice());
        data.put("shop", report.getShop());
        data.put("city", report.getCity());
        data.put("reportedAt", report.getReportedAt());
        data.put("createdAt", report.getCreatedAt());
        data.put("updatedAt", report.getUpdatedAt());

        CollectionReference prices = FirebaseFirestore.getInstance().collection("prices");
        prices.add(data).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                cb.onSuccess();
            } else {
                cb.onError(errorMessage(app, task.getException()));
            }
        });
    }

    public static void deletePrice(Context context, PriceReport report, ActionCallback cb) {
        final Context app = context.getApplicationContext();
        SessionManager session = new SessionManager(app);
        String uid = session.getUid();
        if (!session.isLoggedIn() || uid.isEmpty()) {
            cb.onError(app.getString(R.string.error_signin_required));
            return;
        }
        if (!NetworkUtils.isOnline(app)) {
            cb.onError(app.getString(R.string.error_offline_write));
            return;
        }
        if (report == null || report.getId().isEmpty() || !report.isOwnedBy(uid)) {
            cb.onError(app.getString(R.string.prices_error_not_owner));
            return;
        }
        FirebaseFirestore.getInstance().collection("prices").document(report.getId())
                .delete()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        cb.onSuccess();
                    } else {
                        cb.onError(errorMessage(app, task.getException()));
                    }
                });
    }

    private static PriceReport parse(DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) {
            return null;
        }
        PriceReport report = new PriceReport();
        report.setId(doc.getId());
        report.setOwnerUid(stringValue(doc.get("ownerUid")));
        report.setItem(stringValue(doc.get("item")));
        report.setBrand(stringValue(doc.get("brand")));
        report.setWeightKg(numberValue(doc.get("weightKg"), -1));
        report.setPrice(numberValue(doc.get("price"), -1));
        report.setShop(stringValue(doc.get("shop")));
        report.setCity(stringValue(doc.get("city")));
        report.setReportedAt(longValue(doc.get("reportedAt")));
        report.setCreatedAt(longValue(doc.get("createdAt")));
        report.setUpdatedAt(longValue(doc.get("updatedAt")));
        return report;
    }

    private static String stringValue(Object value) {
        return value instanceof String ? ((String) value).trim() : "";
    }

    private static double numberValue(Object value, double fallback) {
        if (!(value instanceof Number)) {
            return fallback;
        }
        double number = ((Number) value).doubleValue();
        return Double.isFinite(number) ? number : fallback;
    }

    private static long longValue(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0L;
    }

    private static String errorMessage(Context app, Exception e) {
        if (e == null) {
            return app.getString(R.string.prices_error_load);
        }
        return AuthErrorMapper.message(app, e);
    }
}
