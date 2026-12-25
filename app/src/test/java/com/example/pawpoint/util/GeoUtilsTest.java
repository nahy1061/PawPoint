package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.pawpoint.data.Place;

import org.junit.Test;

/** Unit tests for distance and WhatsApp number helpers (pure Java). */
public class GeoUtilsTest {

    @Test
    public void distanceBetweenSamePointIsZero() {
        assertEquals(0.0, GeoUtils.distanceKm(33.5651, 73.0169, 33.5651, 73.0169), 0.0001);
    }

    @Test
    public void distanceRawalpindiToIslamabadIsAbout13Point6Km() {
        double km = GeoUtils.distanceKm(33.5651, 73.0169, 33.6844, 73.0479);
        assertEquals(13.6, km, 0.2);
        // Distance is symmetric.
        assertEquals(km, GeoUtils.distanceKm(33.6844, 73.0479, 33.5651, 73.0169), 0.0001);
    }

    @Test
    public void distanceToPlaceNeedsCoordinates() {
        Place noCoords = new Place();
        assertEquals(-1.0, GeoUtils.distanceKm(33.5651, 73.0169, noCoords), 0.0);

        Place withCoords = new Place();
        withCoords.setLat(33.5651);
        withCoords.setLng(73.0169);
        assertEquals(0.0, GeoUtils.distanceKm(33.5651, 73.0169, withCoords), 0.0001);
        assertEquals(-1.0, GeoUtils.distanceKm(33.5651, 73.0169, null), 0.0);
    }

    @Test
    public void pakistaniLocalNumbersBecomeInternationalForWhatsApp() {
        assertEquals("923001234567", GeoUtils.whatsappDigits("0300-1234567"));
        assertEquals("923001234567", GeoUtils.whatsappDigits("+92 300 1234567"));
        assertEquals("923001234567", GeoUtils.whatsappDigits("0092 300 1234567"));
        assertEquals("923001234567", GeoUtils.whatsappDigits("(0300) 123 4567"));
    }

    @Test
    public void otherNumbersKeepTheirDigits() {
        assertEquals("15551234567", GeoUtils.whatsappDigits("+1 (555) 123-4567"));
        assertEquals("1234567890", GeoUtils.whatsappDigits("1234567890"));
    }

    @Test
    public void invalidWhatsAppNumbersReturnEmpty() {
        assertEquals("", GeoUtils.whatsappDigits(null));
        assertEquals("", GeoUtils.whatsappDigits(""));
        assertEquals("", GeoUtils.whatsappDigits("no digits here"));
        assertEquals("", GeoUtils.whatsappDigits("12345"));
        assertEquals("", GeoUtils.whatsappDigits("1234567890123456"));
    }

    @Test
    public void placesWithoutPhoneOrWhatsAppHaveNoContactActions() {
        Place empty = new Place();
        empty.setPhone("  ");
        empty.setWhatsapp("");
        assertFalse(GeoUtils.hasPhone(empty));
        assertFalse(GeoUtils.hasWhatsApp(empty));
        assertFalse(GeoUtils.hasPhone(null));
        assertFalse(GeoUtils.hasWhatsApp(null));
    }

    @Test
    public void phoneCanBeUsedForWhatsAppWhenWhatsAppIsEmpty() {
        Place phoneOnly = new Place();
        phoneOnly.setPhone("0300-1234567");
        assertTrue(GeoUtils.hasPhone(phoneOnly));
        assertTrue(GeoUtils.hasWhatsApp(phoneOnly));
        assertEquals("0300-1234567", GeoUtils.whatsappNumber(phoneOnly));
        assertEquals("923001234567", GeoUtils.whatsappDigits(GeoUtils.whatsappNumber(phoneOnly)));
    }

    @Test
    public void savedWhatsAppNumberIsPreferredOverPhone() {
        Place both = new Place();
        both.setPhone("0300-1234567");
        both.setWhatsapp("+92 300 7654321");
        assertTrue(GeoUtils.hasWhatsApp(both));
        assertEquals("+92 300 7654321", GeoUtils.whatsappNumber(both));

        Place whatsAppOnly = new Place();
        whatsAppOnly.setWhatsapp("0300 7654321");
        assertFalse(GeoUtils.hasPhone(whatsAppOnly));
        assertTrue(GeoUtils.hasWhatsApp(whatsAppOnly));
    }

    @Test
    public void knownCitiesAreCaseInsensitiveAndUnknownCitiesAreNull() {
        CityCoords.Coords rawalpindi = CityCoords.find("  rAwAlPiNdI ");
        assertTrue(rawalpindi != null);
        assertEquals(33.5651, rawalpindi.lat, 0.0001);
        assertEquals(73.0169, rawalpindi.lng, 0.0001);

        assertNull(CityCoords.find("Not A Real City"));
        assertNull(CityCoords.find(null));
    }
}
