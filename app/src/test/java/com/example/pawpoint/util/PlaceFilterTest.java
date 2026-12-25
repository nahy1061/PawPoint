package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.pawpoint.data.Place;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Unit tests for Explore category / 24h / search / sort rules. */
public class PlaceFilterTest {

    // Same text values as DBHelper.SORT_* (kept as literals so this test needs no Android class).
    private static final String SORT_DISTANCE = "distance";
    private static final String SORT_NAME = "name";
    private static final String SORT_RATING = "rating";

    private static Place place(long id, String name, String category, String address,
                               double rating, boolean open24, double lat, double lng) {
        Place p = new Place();
        p.setId(id);
        p.setName(name);
        p.setCategory(category);
        p.setAddress(address);
        p.setRating(rating);
        p.setOpen24(open24);
        p.setLat(lat);
        p.setLng(lng);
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
    public void allCategoryKeepsEveryPlaceAndOtherCategoriesFilter() {
        List<Place> all = Arrays.asList(
                place(1, "Vet One", Place.VET, "Rawalpindi", 4.0, false, 0, 0),
                place(2, "Shop One", Place.SHOP, "Rawalpindi", 4.0, false, 0, 0),
                place(3, "Shelter One", Place.SHELTER, "Rawalpindi", 4.0, false, 0, 0));

        PlaceFilter.Options opt = new PlaceFilter.Options();
        opt.sortBy = SORT_NAME;
        assertEquals(3, PlaceFilter.apply(all, opt).size());

        opt.category = "";
        assertEquals(3, PlaceFilter.apply(all, opt).size());

        opt.category = Place.SHOP;
        assertEquals(Arrays.asList("Shop One"), names(PlaceFilter.apply(all, opt)));
    }

    @Test
    public void only24HoursKeepsOpen24Places() {
        List<Place> all = Arrays.asList(
                place(1, "Day Vet", Place.VET, "Rawalpindi", 4.0, false, 0, 0),
                place(2, "Night Vet", Place.VET, "Rawalpindi", 4.0, true, 0, 0));

        PlaceFilter.Options opt = new PlaceFilter.Options();
        opt.sortBy = SORT_NAME;
        opt.only24 = true;
        assertEquals(Arrays.asList("Night Vet"), names(PlaceFilter.apply(all, opt)));
    }

    @Test
    public void searchMatchesNameOrAddressIgnoringCaseAndSpaces() {
        List<Place> all = Arrays.asList(
                place(1, "Happy Paws", Place.VET, "Satellite Town", 4.0, false, 0, 0),
                place(2, "Pet Palace", Place.SHOP, "Commercial Market", 4.0, false, 0, 0),
                place(3, "Cat Home", Place.SHELTER, "G-11", 4.0, false, 0, 0));

        PlaceFilter.Options opt = new PlaceFilter.Options();
        opt.sortBy = SORT_NAME;
        opt.query = "  MARKET ";
        assertEquals(Arrays.asList("Pet Palace"), names(PlaceFilter.apply(all, opt)));

        opt.query = "pAwS";
        assertEquals(Arrays.asList("Happy Paws"), names(PlaceFilter.apply(all, opt)));

        opt.query = "G-11";
        assertEquals(Arrays.asList("Cat Home"), names(PlaceFilter.apply(all, opt)));
    }

    @Test
    public void filtersCanBeCombined() {
        List<Place> all = Arrays.asList(
                place(1, "Night Vet Rawalpindi", Place.VET, "Satellite Town", 4.0, true, 0, 0),
                place(2, "Day Vet Rawalpindi", Place.VET, "Satellite Town", 4.0, false, 0, 0),
                place(3, "Night Shop Rawalpindi", Place.SHOP, "Satellite Town", 4.0, true, 0, 0));

        PlaceFilter.Options opt = new PlaceFilter.Options();
        opt.category = Place.VET;
        opt.only24 = true;
        opt.query = "rawalpindi";
        opt.sortBy = SORT_NAME;
        assertEquals(Arrays.asList("Night Vet Rawalpindi"), names(PlaceFilter.apply(all, opt)));
    }

    @Test
    public void distanceSortPutsNearFirstThenFarThenUnknown() {
        // Rawalpindi centre is the origin. Islamabad is about 13.6 km away.
        List<Place> all = Arrays.asList(
                place(1, "Far Vet", Place.VET, "Islamabad", 4.0, false, 33.6844, 73.0479),
                place(2, "No Coords Vet", Place.VET, "Rawalpindi", 5.0, false, 0, 0),
                place(3, "Near Vet", Place.VET, "Rawalpindi", 3.0, false, 33.5651, 73.0169));

        PlaceFilter.Options opt = new PlaceFilter.Options();
        opt.sortBy = SORT_DISTANCE;
        opt.originLat = 33.5651;
        opt.originLng = 73.0169;
        assertEquals(Arrays.asList("Near Vet", "Far Vet", "No Coords Vet"),
                names(PlaceFilter.apply(all, opt)));
    }

    @Test
    public void distanceTiesSortByNameAndNoOriginFallsBackToName() {
        List<Place> tied = Arrays.asList(
                place(1, "Beta Vet", Place.VET, "X", 0, false, 33.6, 73.0),
                place(2, "Alpha Vet", Place.VET, "X", 0, false, 33.6, 73.0));

        PlaceFilter.Options opt = new PlaceFilter.Options();
        opt.sortBy = SORT_DISTANCE;
        opt.originLat = 33.5;
        opt.originLng = 73.0;
        assertEquals(Arrays.asList("Alpha Vet", "Beta Vet"), names(PlaceFilter.apply(tied, opt)));

        opt.originLat = 0;
        opt.originLng = 0;
        assertEquals(Arrays.asList("Alpha Vet", "Beta Vet"), names(PlaceFilter.apply(tied, opt)));
    }

    @Test
    public void ratingSortIsHighestFirstThenName() {
        List<Place> all = Arrays.asList(
                place(1, "Zeta Vet", Place.VET, "X", 4.0, false, 0, 0),
                place(2, "Beta Vet", Place.VET, "X", 4.8, false, 0, 0),
                place(3, "Alpha Vet", Place.VET, "X", 4.8, false, 0, 0));

        PlaceFilter.Options opt = new PlaceFilter.Options();
        opt.sortBy = SORT_RATING;
        assertEquals(Arrays.asList("Alpha Vet", "Beta Vet", "Zeta Vet"),
                names(PlaceFilter.apply(all, opt)));
    }

    @Test
    public void nameSortIgnoresCase() {
        List<Place> all = Arrays.asList(
                place(1, "beta", Place.VET, "X", 0, false, 0, 0),
                place(2, "Alpha", Place.VET, "X", 0, false, 0, 0),
                place(3, "gamma", Place.VET, "X", 0, false, 0, 0));

        PlaceFilter.Options opt = new PlaceFilter.Options();
        opt.sortBy = SORT_NAME;
        assertEquals(Arrays.asList("Alpha", "beta", "gamma"), names(PlaceFilter.apply(all, opt)));
    }

    @Test
    public void nullInputsAreSafe() {
        assertTrue(PlaceFilter.apply(null, null).isEmpty());
        PlaceFilter.Options opt = new PlaceFilter.Options();
        List<Place> withNull = new ArrayList<>();
        withNull.add(null);
        withNull.add(place(1, null, Place.VET, null, 0, false, 0, 0));
        List<Place> result = PlaceFilter.apply(withNull, opt);
        assertEquals(1, result.size());
    }
}
