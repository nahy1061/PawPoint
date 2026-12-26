package com.example.pawpoint.util;

import com.example.pawpoint.data.Place;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java rules for which places belong in a list.
 *
 * Explore searches around coordinates inside a radius chosen by the user (5-30 km).
 * The city rules below are still used by the directory and Emergency, and by
 * city browsing for a saved user place that has no map pin.
 */
public final class PlaceArea {

    /** Radius used by Emergency and the old directory grouping. */
    public static final double NEAR_CITY_KM = 25.0;

    /** The Explore radius filter allows 5, 10, 15, 20, 25 or 30 km around the search point. */
    public static final int MIN_RADIUS_KM = 5;
    public static final int MAX_RADIUS_KM = 30;
    public static final int DEFAULT_RADIUS_KM = 10;

    private PlaceArea() {
    }

    /** Only 5 km steps from 5 to 30 are saved; anything else uses the 10 km default. */
    public static int normalizeRadiusKm(int radiusKm) {
        if (radiusKm >= MIN_RADIUS_KM && radiusKm <= MAX_RADIUS_KM && radiusKm % 5 == 0) {
            return radiusKm;
        }
        return DEFAULT_RADIUS_KM;
    }

    /** Keeps any requested proximity search inside the supported 5-30 km range. */
    public static int clampRadiusKm(int radiusKm) {
        if (radiusKm < MIN_RADIUS_KM) {
            return MIN_RADIUS_KM;
        }
        if (radiusKm > MAX_RADIUS_KM) {
            return MAX_RADIUS_KM;
        }
        return radiusKm;
    }

    /**
     * True when the place belongs to the chosen city.
     * Unknown cities and gibberish text are never treated as a match.
     */
    public static boolean belongsToCity(Place place, String city) {
        CityCoords.Coords centre = CityCoords.find(city);
        String wanted = CityCoords.normalize(city);
        if (place == null || centre == null || wanted == null) {
            return false;
        }

        if (Place.SOURCE_OSM.equals(place.getSource())) {
            // Cached OSM rows are tied to the city they were downloaded for.
            return wanted.equalsIgnoreCase(safe(place.getCity()));
        }
        if (!Place.SOURCE_USER.equals(place.getSource())) {
            return false;
        }

        // A pinned user place is judged by real distance, so a Lahore pin never
        // appears under Rawalpindi even if the row has no city label yet.
        if (place.hasCoordinates()) {
            return GeoUtils.distanceKm(centre.lat, centre.lng, place) <= NEAR_CITY_KM;
        }

        // Without a pin, use the saved city first, then fall back to the address.
        String savedCity = CityCoords.normalize(place.getCity());
        if (savedCity != null) {
            return wanted.equalsIgnoreCase(savedCity);
        }
        return mentionsCity(place.getAddress(), wanted);
    }

    /** Used by Emergency: only places with a pin within the radius of the origin. */
    public static boolean isNear(Place place, double originLat, double originLng) {
        if (place == null || !place.hasCoordinates()) {
            return false;
        }
        if (originLat == 0 && originLng == 0) {
            return false;
        }
        return GeoUtils.distanceKm(originLat, originLng, place) <= NEAR_CITY_KM;
    }

    /** Copies only the places that belong to the chosen city. */
    public static List<Place> filterForCity(List<Place> places, String city) {
        List<Place> out = new ArrayList<>();
        if (places == null) {
            return out;
        }
        for (Place place : places) {
            if (belongsToCity(place, city)) {
                out.add(place);
            }
        }
        return out;
    }

    /** True when a pinned place is inside the radius around a valid search point. */
    public static boolean isWithinRadius(Place place, double originLat, double originLng,
                                         int radiusKm) {
        if (place == null || !place.hasCoordinates() || radiusKm <= 0) {
            return false;
        }
        if (originLat == 0 && originLng == 0) {
            return false;
        }
        return GeoUtils.distanceKm(originLat, originLng, place) <= radiusKm;
    }

    /** Copies only pinned places inside the radius of the search point. */
    public static List<Place> filterByRadius(List<Place> places, double originLat,
                                             double originLng, int radiusKm) {
        List<Place> out = new ArrayList<>();
        if (places == null) {
            return out;
        }
        for (Place place : places) {
            if (isWithinRadius(place, originLat, originLng, radiusKm)) {
                out.add(place);
            }
        }
        return out;
    }

    /**
     * Browsing another city: pinned places must be inside the radius around that city's
     * centre. A saved user place without a pin can still appear when its saved city or
     * address matches, because there is no coordinate to measure.
     */
    public static List<Place> filterForCityBrowse(List<Place> places, String city,
                                                  int radiusKm) {
        List<Place> out = new ArrayList<>();
        CityCoords.Coords centre = CityCoords.find(city);
        String wanted = CityCoords.normalize(city);
        if (places == null || centre == null || wanted == null || radiusKm <= 0) {
            return out;
        }
        for (Place place : places) {
            if (place == null) {
                continue;
            }
            if (place.hasCoordinates()) {
                if (GeoUtils.distanceKm(centre.lat, centre.lng, place) <= radiusKm) {
                    out.add(place);
                }
            } else if (belongsToCity(place, wanted)) {
                out.add(place);
            }
        }
        return out;
    }

    /** Copies only the pinned places near the origin, for the Emergency list. */
    public static List<Place> filterNear(List<Place> places, double originLat, double originLng) {
        List<Place> out = new ArrayList<>();
        if (places == null) {
            return out;
        }
        for (Place place : places) {
            if (isNear(place, originLat, originLng)) {
                out.add(place);
            }
        }
        return out;
    }

    private static boolean mentionsCity(String address, String city) {
        if (address == null || city == null) {
            return false;
        }
        return address.toLowerCase(java.util.Locale.US)
                .contains(city.toLowerCase(java.util.Locale.US));
    }

    private static String safe(String text) {
        return text == null ? "" : text.trim();
    }
}
