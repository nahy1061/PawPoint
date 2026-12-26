package com.example.pawpoint.util;

import com.example.pawpoint.data.Place;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stage 4 Emergency ordering as pure Java so it can be unit tested:
 * 1. 24-hour vets come first (hours are user-reported).
 * 2. Inside each group, the nearest vet to the phone/city comes first.
 * 3. Places without coordinates come last; ties sort by name.
 */
public final class EmergencyOrder {

    private EmergencyOrder() {
    }

    public static List<Place> sort(List<Place> source, double originLat, double originLng) {
        List<Place> result = new ArrayList<>();
        if (source != null) {
            for (Place p : source) {
                if (p != null) {
                    result.add(p);
                }
            }
        }
        final boolean hasOrigin = originLat != 0 || originLng != 0;
        Collections.sort(result, (a, b) -> {
            if (a.isOpen24() != b.isOpen24()) {
                return a.isOpen24() ? -1 : 1;
            }
            if (hasOrigin) {
                double da = GeoUtils.distanceKm(originLat, originLng, a);
                double db = GeoUtils.distanceKm(originLat, originLng, b);
                if (da < 0 && db >= 0) {
                    return 1;
                }
                if (db < 0 && da >= 0) {
                    return -1;
                }
                if (da >= 0) {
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

    /** First vet in the sorted list that actually has a phone number (never invents one). */
    public static Place firstWithPhone(List<Place> sorted) {
        if (sorted == null) {
            return null;
        }
        for (Place p : sorted) {
            if (GeoUtils.hasPhone(p)) {
                return p;
            }
        }
        return null;
    }

    private static String safeName(Place p) {
        return p.getName() == null ? "" : p.getName();
    }
}
