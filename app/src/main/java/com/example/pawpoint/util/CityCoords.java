package com.example.pawpoint.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Approximate city-centre coordinates used when the phone has no GPS location
 * (Stage 3: "works with location denied, city chosen manually").
 * These are city centres, not any business or vet location.
 * Stage 4 follow-up: Settings only lets the user pick from this list, so a typo
 * or random text can never be saved as a city.
 */
public final class CityCoords {

    public static final class Coords {
        public final double lat;
        public final double lng;
        public final String name;

        public Coords(double lat, double lng) {
            this(lat, lng, "");
        }

        public Coords(double lat, double lng, String name) {
            this.lat = lat;
            this.lng = lng;
            this.name = name;
        }
    }

    private static final Map<String, Coords> KNOWN = new HashMap<>();
    private static final List<String> NAMES = new ArrayList<>();

    static {
        add("Rawalpindi", 33.5651, 73.0169);
        add("Islamabad", 33.6844, 73.0479);
        add("Lahore", 31.5204, 74.3587);
        add("Karachi", 24.8607, 67.0011);
        add("Peshawar", 34.0151, 71.5249);
        add("Faisalabad", 31.4180, 73.0790);
        add("Multan", 30.1575, 71.5249);
        add("Quetta", 30.1798, 66.9750);
        add("Hyderabad", 25.3960, 68.3578);
        add("Sialkot", 32.4945, 74.5229);
        add("Gujranwala", 32.1877, 74.1945);
        add("Abbottabad", 34.1688, 73.2215);
        add("Bahawalpur", 29.3544, 71.6911);
        add("Sargodha", 32.0836, 72.6711);
        add("Sukkur", 27.7052, 68.8574);
        add("Taxila", 33.7463, 72.8397);
        add("Attock", 33.7660, 72.3609);
        add("Jhelum", 32.9425, 73.7257);
        add("Mardan", 34.1980, 72.0450);
        add("Mirpur", 33.1478, 73.7519);
    }

    private CityCoords() {
    }

    private static void add(String city, double lat, double lng) {
        KNOWN.put(key(city), new Coords(lat, lng, city));
        NAMES.add(city);
    }

    private static String key(String city) {
        return city == null ? "" : city.trim().toLowerCase(Locale.US);
    }

    /** Titles offered by the Settings city spinner, in the fixed order above. */
    public static List<String> supportedCities() {
        return Collections.unmodifiableList(NAMES);
    }

    /** Returns the properly capitalised saved name, or null for unknown/gibberish text. */
    public static String normalize(String city) {
        Coords coords = find(city);
        return coords == null ? null : coords.name;
    }

    /** Returns null for a city that is not in the small built-in list. */
    public static Coords find(String city) {
        String key = key(city);
        if (key.isEmpty()) {
            return null;
        }
        return KNOWN.get(key);
    }
}
