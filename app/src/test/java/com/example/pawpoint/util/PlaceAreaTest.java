package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.pawpoint.data.Place;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Unit tests for keeping places tied to the chosen city. */
public class PlaceAreaTest {

    private static Place place(String source, String city, String address,
                               double lat, double lng) {
        Place p = new Place();
        p.setName("Test Place");
        p.setCategory(Place.VET);
        p.setSource(source);
        p.setCity(city);
        p.setAddress(address);
        p.setLat(lat);
        p.setLng(lng);
        return p;
    }

    @Test
    public void osmRowsOnlyShowUnderTheirCachedCity() {
        Place lahore = place(Place.SOURCE_OSM, "Lahore", "Lahore", 31.5204, 74.3587);
        Place rawalpindi = place(Place.SOURCE_OSM, "Rawalpindi", "Rawalpindi",
                33.5651, 73.0169);

        assertFalse(PlaceArea.belongsToCity(lahore, "Rawalpindi"));
        assertTrue(PlaceArea.belongsToCity(lahore, "Lahore"));
        assertTrue(PlaceArea.belongsToCity(rawalpindi, "Rawalpindi"));
        assertFalse(PlaceArea.belongsToCity(rawalpindi, "Lahore"));
    }

    @Test
    public void pinnedUserPlaceUsesDistanceNotJustTheCityLabel() {
        Place lahore = place(Place.SOURCE_USER, "Rawalpindi", "Lahore",
                31.5204, 74.3587);
        Place rawalpindi = place(Place.SOURCE_USER, null, "Satellite Town",
                33.5651, 73.0169);

        assertFalse(PlaceArea.belongsToCity(lahore, "Rawalpindi"));
        assertTrue(PlaceArea.belongsToCity(lahore, "Lahore"));
        assertTrue(PlaceArea.belongsToCity(rawalpindi, "Rawalpindi"));
        assertFalse(PlaceArea.belongsToCity(rawalpindi, "Lahore"));
    }

    @Test
    public void islamabadPinIsNearRawalpindiToo() {
        Place islamabad = place(Place.SOURCE_USER, null, "Islamabad",
                33.6844, 73.0479);
        assertTrue(PlaceArea.belongsToCity(islamabad, "Rawalpindi"));
        assertTrue(PlaceArea.belongsToCity(islamabad, "Islamabad"));
    }

    @Test
    public void unpinnedUserPlaceUsesSavedCityThenAddress() {
        Place saved = place(Place.SOURCE_USER, "Lahore", "", 0, 0);
        Place legacy = place(Place.SOURCE_USER, null, "Model Town, Lahore", 0, 0);
        Place local = place(Place.SOURCE_USER, null, "Satellite Town, Rawalpindi", 0, 0);

        assertFalse(PlaceArea.belongsToCity(saved, "Rawalpindi"));
        assertTrue(PlaceArea.belongsToCity(saved, "Lahore"));
        assertFalse(PlaceArea.belongsToCity(legacy, "Rawalpindi"));
        assertTrue(PlaceArea.belongsToCity(legacy, "Lahore"));
        assertTrue(PlaceArea.belongsToCity(local, "Rawalpindi"));
        assertFalse(PlaceArea.belongsToCity(local, "Lahore"));
    }

    @Test
    public void unknownCityOrGibberishNeverMatches() {
        Place lahore = place(Place.SOURCE_USER, "Lahore", "Lahore", 31.5204, 74.3587);
        assertFalse(PlaceArea.belongsToCity(lahore, "asdfgh"));
        assertFalse(PlaceArea.belongsToCity(lahore, ""));
        assertFalse(PlaceArea.belongsToCity(lahore, null));
        assertFalse(PlaceArea.belongsToCity(null, "Lahore"));
        assertTrue(PlaceArea.belongsToCity(lahore, "  lahore "));
    }

    @Test
    public void filterForCityKeepsOnlyMatchesAndHandlesNull() {
        List<Place> all = Arrays.asList(
                place(Place.SOURCE_USER, null, "Rawalpindi", 33.5651, 73.0169),
                place(Place.SOURCE_USER, null, "Lahore", 31.5204, 74.3587),
                place(Place.SOURCE_OSM, "Lahore", "Lahore", 31.5204, 74.3587));

        List<Place> rawalpindi = PlaceArea.filterForCity(all, "Rawalpindi");
        assertEquals(1, rawalpindi.size());
        assertEquals("Rawalpindi", rawalpindi.get(0).getAddress());
        assertTrue(PlaceArea.filterForCity(null, "Rawalpindi").isEmpty());
    }

    @Test
    public void emergencyNearFilterHidesFarAndUnpinnedPlaces() {
        Place near = place(Place.SOURCE_USER, null, "Rawalpindi", 33.5651, 73.0169);
        Place far = place(Place.SOURCE_USER, null, "Lahore", 31.5204, 74.3587);
        Place noPin = place(Place.SOURCE_USER, "Rawalpindi", "Rawalpindi", 0, 0);

        assertTrue(PlaceArea.isNear(near, 33.5651, 73.0169));
        assertFalse(PlaceArea.isNear(far, 33.5651, 73.0169));
        assertFalse(PlaceArea.isNear(noPin, 33.5651, 73.0169));
        assertFalse(PlaceArea.isNear(near, 0, 0));

        List<Place> input = new ArrayList<>(Arrays.asList(near, far, noPin));
        List<Place> filtered = PlaceArea.filterNear(input, 33.5651, 73.0169);
        assertEquals(1, filtered.size());
        assertTrue(PlaceArea.filterNear(null, 33.5651, 73.0169).isEmpty());
    }

    @Test
    public void radiusChoicesOnlyAcceptStepsFromFiveToThirty() {
        assertEquals(5, PlaceArea.normalizeRadiusKm(5));
        assertEquals(10, PlaceArea.normalizeRadiusKm(10));
        assertEquals(15, PlaceArea.normalizeRadiusKm(15));
        assertEquals(20, PlaceArea.normalizeRadiusKm(20));
        assertEquals(25, PlaceArea.normalizeRadiusKm(25));
        assertEquals(30, PlaceArea.normalizeRadiusKm(30));
        assertEquals(10, PlaceArea.normalizeRadiusKm(7));
        assertEquals(10, PlaceArea.normalizeRadiusKm(0));
        assertEquals(10, PlaceArea.normalizeRadiusKm(35));
        assertEquals(5, PlaceArea.clampRadiusKm(-1));
        assertEquals(30, PlaceArea.clampRadiusKm(99));
        assertEquals(12, PlaceArea.clampRadiusKm(12));
    }

    @Test
    public void radiusFilterKeepsOnlyPinnedPlacesInsideTheRadius() {
        Place near = place(Place.SOURCE_USER, null, "Rawalpindi", 33.5751, 73.0169);
        Place far = place(Place.SOURCE_USER, null, "Lahore", 31.5204, 74.3587);
        Place noPin = place(Place.SOURCE_USER, "Rawalpindi", "Rawalpindi", 0, 0);

        assertTrue(PlaceArea.isWithinRadius(near, 33.5651, 73.0169, 5));
        assertFalse(PlaceArea.isWithinRadius(far, 33.5651, 73.0169, 15));
        assertFalse(PlaceArea.isWithinRadius(noPin, 33.5651, 73.0169, 10));
        assertFalse(PlaceArea.isWithinRadius(near, 0, 0, 10));
        assertFalse(PlaceArea.isWithinRadius(near, 33.5651, 73.0169, 0));
        assertFalse(PlaceArea.isWithinRadius(null, 33.5651, 73.0169, 10));

        List<Place> out = PlaceArea.filterByRadius(
                Arrays.asList(near, far, noPin), 33.5651, 73.0169, 10);
        assertEquals(1, out.size());
        assertEquals("Rawalpindi", out.get(0).getAddress());
        assertTrue(PlaceArea.filterByRadius(null, 33.5651, 73.0169, 10).isEmpty());
    }

    @Test
    public void cityBrowseIncludesUnpinnedRowsInThatCityOnly() {
        Place nearPinned = place(Place.SOURCE_USER, null, "", 33.5751, 73.0169);
        Place farPinned = place(Place.SOURCE_USER, null, "", 31.5204, 74.3587);
        Place unpinnedLocal = place(Place.SOURCE_USER, "Rawalpindi", "", 0, 0);
        Place unpinnedLahore = place(Place.SOURCE_USER, "Lahore", "", 0, 0);

        List<Place> out = PlaceArea.filterForCityBrowse(Arrays.asList(
                nearPinned, farPinned, unpinnedLocal, unpinnedLahore), "Rawalpindi", 10);
        assertEquals(2, out.size());
        assertTrue(out.contains(nearPinned));
        assertTrue(out.contains(unpinnedLocal));
        assertTrue(PlaceArea.filterForCityBrowse(null, "Rawalpindi", 10).isEmpty());
        assertTrue(PlaceArea.filterForCityBrowse(
                Arrays.asList(nearPinned, unpinnedLocal), "Rawalpindi", 0).isEmpty());
        assertTrue(PlaceArea.filterForCityBrowse(
                Arrays.asList(nearPinned, unpinnedLocal), "Gibberish", 10).isEmpty());
    }
}
