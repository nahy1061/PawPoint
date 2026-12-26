package com.example.pawpoint.util;

import com.example.pawpoint.data.Place;

import java.util.ArrayList;
import java.util.List;

/**
 * Keeps places from other cities out of the chosen city's list.
 *
 * OpenStreetMap rows already know which city they were fetched for. User-added rows
 * may have a map pin, a saved city, or (older rows) only an address, so each case is
 * checked safely. Pure Java, so the rules can be unit tested.
 */
public final class PlaceArea {

    /** Same reach as the Overpass query (20 km) plus a small edge for user pins. */
    public static final double NEAR_CITY_KM = 25.0;

    private PlaceArea() {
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
