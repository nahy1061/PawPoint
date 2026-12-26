package com.example.pawpoint.util;

import java.util.Locale;

/**
 * Builds the Overpass QL query that asks for vets, animal shelters and pet shops
 * around a latitude/longitude point. Kept as plain Java so unit tests can check the
 * text without network access. The app never guesses a city area: it always searches
 * around the user's fix (or a city centre only when the user is browsing that city).
 */
public final class OverpassQuery {

    public static final String ATTRIBUTION = "Place data \u00A9 OpenStreetMap contributors";
    public static final String USER_AGENT =
            "PawPoint/1.0 (com.example.pawpoint; Android student project)";

    private OverpassQuery() {
    }

    /** Builds an around query with the radius kept between 5 and 30 km. */
    public static String buildAround(double lat, double lng, int radiusKm) {
        int safeRadius = PlaceArea.clampRadiusKm(radiusKm);
        int radiusMeters = safeRadius * 1000;
        String around = String.format(Locale.US, "(around:%d,%.4f,%.4f)",
                radiusMeters, lat, lng);
        StringBuilder q = new StringBuilder();
        q.append("[out:json][timeout:25];");
        q.append("(");
        q.append("nwr[\"amenity\"=\"veterinary\"]").append(around).append(";");
        q.append("nwr[\"amenity\"=\"animal_shelter\"]").append(around).append(";");
        q.append("nwr[\"shop\"=\"pet\"]").append(around).append(";");
        q.append(");");
        q.append("out center tags;");
        return q.toString();
    }
}
