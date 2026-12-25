package com.example.pawpoint.util;

import java.util.Locale;

/**
 * Builds the Overpass QL query that asks for vets, animal shelters and pet shops.
 * Kept as plain Java so unit tests can check the text without network access.
 */
public final class OverpassQuery {

    public static final int RADIUS_METERS = 20000;
    public static final String ATTRIBUTION = "Place data \u00A9 OpenStreetMap contributors";
    public static final String USER_AGENT =
            "PawPoint/1.0 (com.example.pawpoint; Android student project)";

    private OverpassQuery() {
    }

    public static String build(String city, CityCoords.Coords coords) {
        StringBuilder q = new StringBuilder();
        q.append("[out:json][timeout:25];");
        if (coords != null) {
            String around = String.format(Locale.US, "(around:%d,%.4f,%.4f)",
                    RADIUS_METERS, coords.lat, coords.lng);
            q.append("(");
            q.append("nwr[\"amenity\"=\"veterinary\"]").append(around).append(";");
            q.append("nwr[\"amenity\"=\"animal_shelter\"]").append(around).append(";");
            q.append("nwr[\"shop\"=\"pet\"]").append(around).append(";");
            q.append(");");
        } else {
            String safeCity = escape(city);
            q.append("area[\"name\"=\"").append(safeCity)
                    .append("\"][\"boundary\"=\"administrative\"]->.a;");
            q.append("(");
            q.append("nwr[\"amenity\"=\"veterinary\"](area.a);");
            q.append("nwr[\"amenity\"=\"animal_shelter\"](area.a);");
            q.append("nwr[\"shop\"=\"pet\"](area.a);");
            q.append(");");
        }
        q.append("out center tags;");
        return q.toString();
    }

    /** Makes user text safe inside an Overpass double-quoted string. */
    public static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.trim()
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", " ")
                .replace("\n", " ");
    }
}
