package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.pawpoint.data.Place;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Unit tests for the Stage 4 Emergency ordering and safe nearest-vet call choice. */
public class EmergencyOrderTest {

    private static Place place(long id, String name, boolean open24, double lat, double lng,
                               String phone) {
        Place p = new Place();
        p.setId(id);
        p.setName(name);
        p.setCategory(Place.VET);
        p.setOpen24(open24);
        p.setLat(lat);
        p.setLng(lng);
        p.setPhone(phone);
        return p;
    }

    private static List<String> names(List<Place> places) {
        List<String> out = new ArrayList<>();
        for (Place p : places) {
            out.add(p.getName());
        }
        return out;
    }

    @Test
    public void twentyFourHourVetsComeBeforeCloserOrdinaryVets() {
        List<Place> vets = Arrays.asList(
                place(1, "Near Day Vet", false, 33.5651, 73.0169, "0511111111"),
                place(2, "Far Night Vet", true, 33.6844, 73.0479, "0512222222"));

        List<Place> sorted = EmergencyOrder.sort(vets, 33.5651, 73.0169);

        assertEquals(Arrays.asList("Far Night Vet", "Near Day Vet"), names(sorted));
    }

    @Test
    public void withinEachGroupNearestComesFirstAndMissingCoordinatesLast() {
        List<Place> vets = Arrays.asList(
                place(1, "No Pin Vet", false, 0, 0, "0511111111"),
                place(2, "Lahore Vet", false, 31.5204, 74.3587, "0421111111"),
                place(3, "Islamabad Vet", false, 33.6844, 73.0479, "0512222222"),
                place(4, "Rawalpindi Vet", false, 33.5651, 73.0169, "0513333333"));

        List<Place> sorted = EmergencyOrder.sort(vets, 33.5651, 73.0169);

        assertEquals(Arrays.asList("Rawalpindi Vet", "Islamabad Vet", "Lahore Vet", "No Pin Vet"),
                names(sorted));
    }

    @Test
    public void withoutAnOriginSortIsTwentyFourHourThenName() {
        List<Place> vets = Arrays.asList(
                place(1, "Zara Day Vet", false, 0, 0, null),
                place(2, "Bilal Night Vet", true, 0, 0, null),
                place(3, "Asma Night Vet", true, 0, 0, null),
                place(4, "Ali Day Vet", false, 0, 0, null));

        List<Place> sorted = EmergencyOrder.sort(vets, 0, 0);

        assertEquals(Arrays.asList("Asma Night Vet", "Bilal Night Vet", "Ali Day Vet", "Zara Day Vet"),
                names(sorted));
    }

    @Test
    public void sameDistanceTieUsesNameIgnoringCase() {
        List<Place> vets = Arrays.asList(
                place(1, "beta Vet", true, 33.6, 73.0, null),
                place(2, "Alpha Vet", true, 33.6, 73.0, null));

        List<Place> sorted = EmergencyOrder.sort(vets, 33.5, 73.0);

        assertEquals(Arrays.asList("Alpha Vet", "beta Vet"), names(sorted));
    }

    @Test
    public void firstWithPhoneSkipsMissingAndBlankNumbers() {
        List<Place> sorted = Arrays.asList(
                place(1, "No Number Vet", true, 0, 0, null),
                place(2, "Blank Number Vet", true, 0, 0, "   "),
                place(3, "Callable Vet", true, 0, 0, "0511234567"));

        Place chosen = EmergencyOrder.firstWithPhone(sorted);

        assertEquals("Callable Vet", chosen.getName());
        assertNull(EmergencyOrder.firstWithPhone(Arrays.asList(
                place(4, "No Phone Vet", true, 0, 0, null))));
        assertNull(EmergencyOrder.firstWithPhone(null));
    }

    @Test
    public void sortHandlesNullsAndDoesNotChangeTheInputList() {
        List<Place> vets = new ArrayList<>();
        vets.add(null);
        vets.add(place(2, "Later Vet", false, 0, 0, null));
        vets.add(place(1, "First Vet", false, 0, 0, null));

        List<Place> sorted = EmergencyOrder.sort(vets, 33.5, 73.0);

        assertEquals(Arrays.asList("First Vet", "Later Vet"), names(sorted));
        assertEquals(3, vets.size());
        assertNull(vets.get(0));
        assertTrue(EmergencyOrder.sort(null, 33.5, 73.0).isEmpty());
    }
}
