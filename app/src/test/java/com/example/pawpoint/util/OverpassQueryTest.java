package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Unit tests for the Overpass QL text. No network is used. */
public class OverpassQueryTest {

    @Test
    public void knownCityUsesRadiusAroundItsCoordinates() {
        String query = OverpassQuery.build("Lahore", new CityCoords.Coords(31.5204, 74.3587));

        assertTrue(query.startsWith("[out:json][timeout:25];"));
        assertTrue(query.contains("nwr[\"amenity\"=\"veterinary\"](around:20000,31.5204,74.3587);"));
        assertTrue(query.contains("nwr[\"amenity\"=\"animal_shelter\"](around:20000,31.5204,74.3587);"));
        assertTrue(query.contains("nwr[\"shop\"=\"pet\"](around:20000,31.5204,74.3587);"));
        assertTrue(query.endsWith("out center tags;"));
        assertFalse(query.contains("area"));
    }

    @Test
    public void unknownCityFallsBackToAreaName() {
        String query = OverpassQuery.build("Small Town", null);

        assertTrue(query.contains(
                "area[\"name\"=\"Small Town\"][\"boundary\"=\"administrative\"]->.a;"));
        assertTrue(query.contains("nwr[\"amenity\"=\"veterinary\"](area.a);"));
        assertTrue(query.contains("nwr[\"amenity\"=\"animal_shelter\"](area.a);"));
        assertTrue(query.contains("nwr[\"shop\"=\"pet\"](area.a);"));
        assertFalse(query.contains("around:"));
        assertTrue(query.endsWith("out center tags;"));
    }

    @Test
    public void cityNameIsEscapedBeforeItGoesIntoTheQuery() {
        String query = OverpassQuery.build("A\"B\\C\nD", null);

        assertTrue(query.contains("area[\"name\"=\"A\\\"B\\\\C D\"][\"boundary\"=\"administrative\"]->.a;"));
        assertFalse(query.contains("\n"));
    }

    @Test
    public void escapeHandlesNullAndPlainText() {
        assertEquals("", OverpassQuery.escape(null));
        assertEquals("", OverpassQuery.escape("  "));
        assertEquals("Rawalpindi", OverpassQuery.escape("  Rawalpindi  "));
    }

    @Test
    public void attributionAndUserAgentAreSet() {
        assertEquals("Place data \u00A9 OpenStreetMap contributors", OverpassQuery.ATTRIBUTION);
        assertTrue(OverpassQuery.USER_AGENT.startsWith("PawPoint/1.0 ("));
        assertEquals(20000, OverpassQuery.RADIUS_METERS);
    }
}
