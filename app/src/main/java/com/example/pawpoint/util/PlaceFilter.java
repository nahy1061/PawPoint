package com.example.pawpoint.util;

import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.Place;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Stage 3 Explore filtering and sorting as pure Java.
 * Kept away from Android so category, 24-hour, search and distance rules can be unit tested.
 */
public final class PlaceFilter {

    public static final class Options {
        /** null or empty means "All" categories. */
        public String category;
        public String query = "";
        public boolean only24;
        public String sortBy = DBHelper.SORT_DISTANCE;
        public double originLat;
        public double originLng;
    }

    private PlaceFilter() {
    }

    public static List<Place> apply(List<Place> source, Options options) {
        List<Place> result = new ArrayList<>();
        if (source == null) {
            return result;
        }
        Options opt = options == null ? new Options() : options;
        String category = opt.category == null ? "" : opt.category.trim();
        String query = opt.query == null ? "" : opt.query.trim().toLowerCase(Locale.US);

        for (Place p : source) {
            if (p == null) {
                continue;
            }
            if (!category.isEmpty() && !category.equals(p.getCategory())) {
                continue;
            }
            if (opt.only24 && !p.isOpen24()) {
                continue;
            }
            if (!query.isEmpty() && !matches(p, query)) {
                continue;
            }
            result.add(p);
        }

        final boolean hasOrigin = opt.originLat != 0 || opt.originLng != 0;
        final double originLat = opt.originLat;
        final double originLng = opt.originLng;
        final String sortBy = opt.sortBy == null ? DBHelper.SORT_NAME : opt.sortBy;

        Collections.sort(result, (a, b) -> {
            if (DBHelper.SORT_RATING.equals(sortBy)) {
                int byRating = Double.compare(b.getRating(), a.getRating());
                if (byRating != 0) {
                    return byRating;
                }
            } else if (DBHelper.SORT_DISTANCE.equals(sortBy) && hasOrigin) {
                double da = GeoUtils.distanceKm(originLat, originLng, a);
                double db = GeoUtils.distanceKm(originLat, originLng, b);
                if (da < 0 && db >= 0) {
                    return 1;
                }
                if (db < 0 && da >= 0) {
                    return -1;
                }
                if (da >= 0 && db >= 0) {
                    int byDistance = Double.compare(da, db);
                    if (byDistance != 0) {
                        return byDistance;
                    }
                }
            }
            return safeName(a).compareToIgnoreCase(safeName(b));
        });
        return result;
    }

    private static boolean matches(Place p, String lowerQuery) {
        String name = p.getName() == null ? "" : p.getName().toLowerCase(Locale.US);
        String address = p.getAddress() == null ? "" : p.getAddress().toLowerCase(Locale.US);
        return name.contains(lowerQuery) || address.contains(lowerQuery);
    }

    private static String safeName(Place p) {
        return p.getName() == null ? "" : p.getName();
    }
}
