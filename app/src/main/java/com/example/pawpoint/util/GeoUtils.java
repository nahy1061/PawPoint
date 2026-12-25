package com.example.pawpoint.util;

import com.example.pawpoint.data.Place;

/** Small distance and phone-number helpers (pure Java, so they are easy to test). */
public final class GeoUtils {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private GeoUtils() {
    }

    /** Haversine distance in kilometres between two latitude/longitude points. */
    public static double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    /** Distance from a reference point to a place, or -1 when it has no coordinates. */
    public static double distanceKm(double lat, double lng, Place place) {
        if (place == null || !place.hasCoordinates()) {
            return -1;
        }
        return distanceKm(lat, lng, place.getLat(), place.getLng());
    }

    /**
     * Turns a user-typed phone number into digits for wa.me.
     * Pakistani local mobile numbers (03xxxxxxxxx) become 923xxxxxxxxx.
     * Returns an empty string when there are too few digits to be a phone number.
     */
    public static String whatsappDigits(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder digits = new StringBuilder();
        for (char c : raw.toCharArray()) {
            if (Character.isDigit(c)) {
                digits.append(c);
            }
        }
        String number = digits.toString();
        if (number.startsWith("00")) {
            number = number.substring(2);
        }
        if (number.length() == 11 && number.startsWith("0")) {
            number = "92" + number.substring(1);
        }
        return number.length() >= 10 && number.length() <= 15 ? number : "";
    }
}
