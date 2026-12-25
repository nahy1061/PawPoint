package com.example.pawpoint.util;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Approximate city-centre coordinates used when the phone has no GPS location
 * (Stage 3: "works with location denied, city chosen manually").
 * These are city centres, not any business or vet location.
 */
public final class CityCoords {

    public static final class Coords {
        public final double lat;
        public final double lng;

        public Coords(double lat, double lng) {
            this.lat = lat;
            this.lng = lng;
        }
    }

    private static final Map<String, Coords> KNOWN = new HashMap<>();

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
        KNOWN.put(city.toLowerCase(Locale.US), new Coords(lat, lng));
    }

    /** Returns null for a city that is not in the small built-in list. */
    public static Coords find(String city) {
        if (city == null) {
            return null;
        }
        return KNOWN.get(city.trim().toLowerCase(Locale.US));
    }
}
