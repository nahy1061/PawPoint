package com.example.pawpoint.data.remote;

import com.example.pawpoint.data.Place;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Turns Overpass JSON elements into local Place rows.
 * Pure Java (no Android classes) so the mapping rules can be unit tested.
 * Only real map tags are used: no rating is invented and missing phones stay empty.
 */
public final class OverpassMapper {

    private OverpassMapper() {
    }

    public static List<Place> map(OverpassResponse response, String city, String fallbackAddress) {
        List<Place> result = new ArrayList<>();
        if (response == null || response.elements == null) {
            return result;
        }
        Set<String> seen = new HashSet<>();
        for (OverpassElement element : response.elements) {
            Place place = fromElement(element, city, fallbackAddress);
            if (place != null && seen.add(place.getOsmId())) {
                result.add(place);
            }
        }
        return result;
    }

    private static Place fromElement(OverpassElement e, String city, String fallbackAddress) {
        if (e == null || e.tags == null || e.type == null || e.type.isEmpty() || e.id <= 0) {
            return null;
        }
        String name = clean(e.tags.get("name"));
        if (name.isEmpty()) {
            return null;
        }
        String category = categoryFor(e.tags);
        if (category == null) {
            return null;
        }
        Double lat = e.lat != null ? e.lat : (e.center == null ? null : e.center.lat);
        Double lon = e.lon != null ? e.lon : (e.center == null ? null : e.center.lon);
        if (lat == null || lon == null || lat < -90 || lat > 90 || lon < -180 || lon > 180) {
            return null;
        }
        if (lat == 0.0 && lon == 0.0) {
            return null;
        }

        Place p = new Place();
        p.setOsmId(e.type + "/" + e.id);
        p.setName(name);
        p.setCategory(category);
        p.setLat(lat);
        p.setLng(lon);
        p.setAddress(address(e.tags, fallbackAddress));
        p.setPhone(firstPhone(e.tags, "phone", "contact:phone", "contact:mobile"));
        p.setWhatsapp(firstPhone(e.tags, "contact:whatsapp", "whatsapp"));
        p.setOpen24(isOpen24(e.tags.get("opening_hours")));
        p.setRating(0);
        p.setFavourite(false);
        p.setUserAdded(false);
        p.setSource(Place.SOURCE_OSM);
        p.setCity(city);
        return p;
    }

    private static String categoryFor(Map<String, String> tags) {
        if ("veterinary".equalsIgnoreCase(clean(tags.get("amenity")))) {
            return Place.VET;
        }
        if ("animal_shelter".equalsIgnoreCase(clean(tags.get("amenity")))) {
            return Place.SHELTER;
        }
        if ("pet".equalsIgnoreCase(clean(tags.get("shop")))) {
            return Place.SHOP;
        }
        return null;
    }

    private static String address(Map<String, String> tags, String fallbackAddress) {
        StringBuilder out = new StringBuilder();
        appendPart(out, clean(tags.get("addr:housenumber")));
        appendPart(out, clean(tags.get("addr:street")));
        appendPart(out, clean(tags.get("addr:suburb")));
        appendPart(out, clean(tags.get("addr:city")));
        if (out.length() == 0) {
            return fallbackAddress == null ? "" : fallbackAddress;
        }
        return out.toString();
    }

    private static void appendPart(StringBuilder out, String part) {
        if (part.isEmpty()) {
            return;
        }
        if (out.length() > 0) {
            out.append(", ");
        }
        out.append(part);
    }

    private static String firstPhone(Map<String, String> tags, String... keys) {
        for (String key : keys) {
            String raw = clean(tags.get(key));
            if (!raw.isEmpty()) {
                // OSM sometimes lists several numbers separated by ';'. Use the first.
                int semi = raw.indexOf(';');
                return (semi >= 0 ? raw.substring(0, semi) : raw).trim();
            }
        }
        return "";
    }

    private static boolean isOpen24(String openingHours) {
        return openingHours != null && openingHours.toLowerCase(Locale.US).contains("24/7");
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
