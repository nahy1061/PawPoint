package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Unit tests for the Settings city list and saved city normalisation. */
public class CityCoordsTest {

    @Test
    public void supportedCitiesOffersTheKnownList() {
        assertEquals(20, CityCoords.supportedCities().size());
        assertEquals("Rawalpindi", CityCoords.supportedCities().get(0));
        assertTrue(CityCoords.supportedCities().contains("Lahore"));
        assertTrue(CityCoords.supportedCities().contains("Islamabad"));
    }

    @Test
    public void normalizeFixesCaseAndSpaces() {
        assertEquals("Lahore", CityCoords.normalize("  lahore "));
        assertEquals("Rawalpindi", CityCoords.normalize("RAWALPINDI"));
        assertEquals("Islamabad", CityCoords.normalize("Islamabad"));
    }

    @Test
    public void normalizeRejectsGibberishAndEmptyInput() {
        assertNull(CityCoords.normalize("asdfgh"));
        assertNull(CityCoords.normalize("Lahor"));
        assertNull(CityCoords.normalize("   "));
        assertNull(CityCoords.normalize(null));
    }

    @Test
    public void findReturnsCentreCoordinatesOnlyForKnownCities() {
        CityCoords.Coords rawalpindi = CityCoords.find("rawalpindi");
        assertNotNull(rawalpindi);
        assertEquals(33.5651, rawalpindi.lat, 0.0001);
        assertEquals(73.0169, rawalpindi.lng, 0.0001);
        assertEquals("Rawalpindi", rawalpindi.name);

        assertNotNull(CityCoords.find("Lahore"));
        assertNull(CityCoords.find("Not A City"));
        assertNull(CityCoords.find(null));
    }
}
