package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Unit tests for the coordinate-based Overpass QL text. No network is used. */
public class OverpassQueryTest {

    @Test
    public void queryUsesCoordinatesAndChosenRadius() {
        String query = OverpassQuery.buildAround(33.5651, 73.0169, 10);

        assertTrue(query.startsWith("[out:json][timeout:25];"));
        assertTrue(query.contains("nwr[\"amenity\"=\"veterinary\"](around:10000,33.5651,73.0169);"));
        assertTrue(query.contains("nwr[\"amenity\"=\"animal_shelter\"](around:10000,33.5651,73.0169);"));
        assertTrue(query.contains("nwr[\"shop\"=\"pet\"](around:10000,33.5651,73.0169);"));
        assertTrue(query.endsWith(");out center tags;"));
        assertFalse(query.contains("area"));
    }

    @Test
    public void radiusIsClampedBetweenFiveAndThirtyKilometres() {
        assertTrue(OverpassQuery.buildAround(31.5204, 74.3587, 1)
                .contains("(around:5000,31.5204,74.3587)"));
        assertTrue(OverpassQuery.buildAround(31.5204, 74.3587, 99)
                .contains("(around:30000,31.5204,74.3587)"));
        assertTrue(OverpassQuery.buildAround(31.5204, 74.3587, 15)
                .contains("(around:15000,31.5204,74.3587)"));
        assertTrue(OverpassQuery.buildAround(31.5204, 74.3587, 30)
                .contains("(around:30000,31.5204,74.3587)"));
    }

    @Test
    public void coordinatesUseDotDecimalFormatting() {
        String query = OverpassQuery.buildAround(33.7, 72.1, 5);

        assertTrue(query.contains("(around:5000,33.7000,72.1000)"));
        assertFalse(query.contains("33,7"));
    }

    @Test
    public void attributionAndUserAgentAreSet() {
        assertEquals("Place data \u00A9 OpenStreetMap contributors", OverpassQuery.ATTRIBUTION);
        assertTrue(OverpassQuery.USER_AGENT.startsWith("PawPoint/1.0 ("));
    }
}
