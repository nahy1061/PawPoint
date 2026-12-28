package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.pawpoint.data.Place;
import com.example.pawpoint.model.Pet;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Unit tests for Guide planning rules: age, money, checklist keys and nearby places. */
public class GuidePlanRulesTest {

    private static Place place(String name, String source, String city, String address,
                               double lat, double lng) {
        Place p = new Place();
        p.setName(name);
        p.setCategory(Place.VET);
        p.setSource(source);
        p.setCity(city);
        p.setAddress(address);
        p.setLat(lat);
        p.setLng(lng);
        return p;
    }

    @Test
    public void petTypesNormalizeToTheStoredNames() {
        assertEquals(Pet.TYPE_DOG, GuidePlanRules.normalizeType("dog"));
        assertEquals(Pet.TYPE_CAT, GuidePlanRules.normalizeType("  Cat "));
        assertEquals(Pet.TYPE_OTHER, GuidePlanRules.normalizeType("hamster"));
        assertEquals(Pet.TYPE_OTHER, GuidePlanRules.normalizeType(null));
        assertEquals(5, GuidePlanRules.PET_TYPES.length);
    }

    @Test
    public void firstWeekKeysArePerPetTypeAndUnique() {
        List<String> dog = GuidePlanRules.firstWeekKeys(Pet.TYPE_DOG);
        List<String> cat = GuidePlanRules.firstWeekKeys(Pet.TYPE_CAT);
        List<String> unknown = GuidePlanRules.firstWeekKeys("not-a-pet");

        assertEquals(8, dog.size());
        assertEquals(8, cat.size());
        assertTrue(dog.contains("first_week:Dog:space"));
        assertTrue(dog.contains("first_week:Dog:dog_id_tag"));
        assertTrue(cat.contains("first_week:Cat:cat_litter"));
        assertTrue(unknown.contains("first_week:Other:other_habitat"));
        assertFalse(dog.equals(cat));
        assertEquals(dog.size(), new HashSet<>(dog).size());
    }

    @Test
    public void sharedFirstWeekKeysHaveTheSevenCommonTasksOnly() {
        List<String> shared = GuidePlanRules.sharedFirstWeekKeys();
        assertEquals(7, shared.size());
        assertEquals(shared.size(), new HashSet<>(shared).size());
        assertTrue(shared.contains("first_week:General:space"));
        assertTrue(shared.contains("first_week:General:vet_check"));
        assertTrue(shared.contains("first_week:General:budget"));
        for (String key : shared) {
            assertFalse(key.contains("_id_tag"));
            assertFalse(key.contains("cat_litter"));
        }
    }

    @Test
    public void planChecklistAddsAgePromptAndBudgetPrompt() {
        List<String> youngDog = GuidePlanRules.planChecklistKeys(Pet.TYPE_DOG, 2);
        List<String> juniorCat = GuidePlanRules.planChecklistKeys(Pet.TYPE_CAT, 6);
        List<String> adultBird = GuidePlanRules.planChecklistKeys(Pet.TYPE_BIRD, 24);
        List<String> olderRabbit = GuidePlanRules.planChecklistKeys(Pet.TYPE_RABBIT, 96);

        assertEquals(10, youngDog.size());
        assertTrue(youngDog.contains("plan:Dog:age_young"));
        assertTrue(youngDog.contains("plan:Dog:budget_check"));
        assertTrue(juniorCat.contains("plan:Cat:age_junior"));
        assertTrue(adultBird.contains("plan:Bird:age_adult"));
        assertTrue(olderRabbit.contains("plan:Rabbit:age_older"));
        assertEquals(youngDog.size(), new HashSet<>(youngDog).size());
    }

    @Test
    public void invalidAgeStillGivesFirstWeekKeysButNoAgePrompt() {
        List<String> keys = GuidePlanRules.planChecklistKeys(Pet.TYPE_DOG, -1);
        assertEquals(9, keys.size());
        assertTrue(keys.contains("plan:Dog:budget_check"));
        assertFalse(keys.contains("plan:Dog:age_young"));
        assertFalse(keys.contains("plan:Dog:age_older"));
    }

    @Test
    public void ageBandsUseClearMonthBoundaries() {
        assertEquals(-1, GuidePlanRules.ageBand(-1));
        assertEquals(-1, GuidePlanRules.ageBand(601));
        assertEquals(GuidePlanRules.AGE_BAND_YOUNG, GuidePlanRules.ageBand(0));
        assertEquals(GuidePlanRules.AGE_BAND_YOUNG, GuidePlanRules.ageBand(5));
        assertEquals(GuidePlanRules.AGE_BAND_JUNIOR, GuidePlanRules.ageBand(6));
        assertEquals(GuidePlanRules.AGE_BAND_JUNIOR, GuidePlanRules.ageBand(11));
        assertEquals(GuidePlanRules.AGE_BAND_ADULT, GuidePlanRules.ageBand(12));
        assertEquals(GuidePlanRules.AGE_BAND_ADULT, GuidePlanRules.ageBand(83));
        assertEquals(GuidePlanRules.AGE_BAND_OLDER, GuidePlanRules.ageBand(84));
        assertEquals(GuidePlanRules.AGE_BAND_OLDER, GuidePlanRules.ageBand(600));
    }

    @Test
    public void sampleCostsAreCompleteValidAndFreshPerCall() {
        double[] dog = GuidePlanRules.defaultCosts(Pet.TYPE_DOG);
        double[] dogAgain = GuidePlanRules.defaultCosts(Pet.TYPE_DOG);
        double[] unknown = GuidePlanRules.defaultCosts("hamster");
        double[] other = GuidePlanRules.defaultCosts(Pet.TYPE_OTHER);

        assertEquals(GuidePlanRules.COST_KEYS.length, dog.length);
        assertTrue(GuidePlanRules.costTotal(dog) > 0);
        assertTrue(GuidePlanRules.costTotal(GuidePlanRules.defaultCosts(Pet.TYPE_CAT)) > 0);
        assertTrue(GuidePlanRules.costTotal(unknown) > 0);
        assertTrue(Arrays.equals(other, unknown));
        dog[0] = 1;
        assertFalse(dog[0] == dogAgain[0]);
    }

    @Test
    public void amountParsingAcceptsZeroAndRejectsBadInput() {
        assertEquals(0.0, GuidePlanRules.parseAmount("0"), 0.0001);
        assertEquals(2500.5, GuidePlanRules.parseAmount(" 2500.5 "), 0.0001);
        assertEquals(GuidePlanRules.MAX_AMOUNT,
                GuidePlanRules.parseAmount("99999999.99"), 0.0001);
        assertEquals(-1.0, GuidePlanRules.parseAmount(null), 0.0001);
        assertEquals(-1.0, GuidePlanRules.parseAmount(""), 0.0001);
        assertEquals(-1.0, GuidePlanRules.parseAmount("-1"), 0.0001);
        assertEquals(-1.0, GuidePlanRules.parseAmount("abc"), 0.0001);
        assertEquals(-1.0, GuidePlanRules.parseAmount("1e3"), 0.0001);
        assertEquals(-1.0, GuidePlanRules.parseAmount("10.123"), 0.0001);
        assertEquals(-1.0, GuidePlanRules.parseAmount("100000000"), 0.0001);
    }

    @Test
    public void costTotalAddsEveryLineAndRejectsInvalidArrays() {
        double[] amounts = {1000, 2000, 3000, 4000, 5000, 6000};
        assertEquals(21000, GuidePlanRules.costTotal(amounts), 0.0001);
        assertEquals(0, GuidePlanRules.costTotal(new double[]{0, 0, 0, 0, 0, 0}), 0.0001);
        assertEquals(-1, GuidePlanRules.costTotal(null), 0.0001);
        assertEquals(-1, GuidePlanRules.costTotal(new double[]{1, 2, 3}), 0.0001);
        assertEquals(-1, GuidePlanRules.costTotal(new double[]{1, 2, 3, 4, 5, -1}), 0.0001);
        assertEquals(-1, GuidePlanRules.costTotal(new double[]{1, 2, 3, 4, 5, 100000000}), 0.0001);
    }

    @Test
    public void budgetComparisonUsesExactMathAndRejectsInvalidBudgets() {
        assertEquals(GuidePlanRules.BUDGET_WITHIN, GuidePlanRules.budgetStatus(20000, 20000));
        assertEquals(GuidePlanRules.BUDGET_WITHIN, GuidePlanRules.budgetStatus(15000, 20000));
        assertEquals(GuidePlanRules.BUDGET_OVER, GuidePlanRules.budgetStatus(20001, 20000));
        assertEquals(-1, GuidePlanRules.budgetStatus(1000, 0));
        assertEquals(-1, GuidePlanRules.budgetStatus(1000, -5));
        assertEquals(-1, GuidePlanRules.budgetStatus(1000, Double.NaN));
        assertEquals(-1, GuidePlanRules.budgetStatus(1000, 100000000));
        assertEquals(-1, GuidePlanRules.budgetStatus(-1, 5000));
        assertEquals(-1, GuidePlanRules.budgetStatus(Double.POSITIVE_INFINITY, 5000));
        assertTrue(GuidePlanRules.isValidBudget(1));
        assertFalse(GuidePlanRules.isValidBudget(0));
    }

    @Test
    public void plainAmountDoesNotUseScientificNotationOrTrailingZeros() {
        assertEquals("0", GuidePlanRules.plainAmount(0));
        assertEquals("2500.5", GuidePlanRules.plainAmount(2500.50));
        assertEquals("100", GuidePlanRules.plainAmount(100));
        assertEquals("0", GuidePlanRules.plainAmount(-5));
    }

    @Test
    public void nearbyPlacesAreScopedToCitySortedAndLimited() {
        Place near = place("Near Vet", Place.SOURCE_OSM, "Rawalpindi", "Rawalpindi",
                33.5651, 73.0169);
        Place farther = place("Far Shop", Place.SOURCE_OSM, "Rawalpindi", "Rawalpindi",
                33.62, 73.06);
        Place otherCity = place("Lahore Vet", Place.SOURCE_OSM, "Lahore", "Lahore",
                31.5204, 74.3587);
        Place unpinned = place("Mobile Vet", Place.SOURCE_USER, "Rawalpindi", "Rawalpindi",
                0, 0);
        List<Place> all = new ArrayList<>(Arrays.asList(farther, otherCity, near, unpinned));

        List<Place> withinTen = GuidePlanRules.nearbyPlaces(all, " rawalpindi ", 10, 10);
        assertEquals(3, withinTen.size());
        assertEquals("Near Vet", withinTen.get(0).getName());
        assertEquals("Far Shop", withinTen.get(1).getName());
        assertEquals("Mobile Vet", withinTen.get(2).getName());

        List<Place> limited = GuidePlanRules.nearbyPlaces(all, "Rawalpindi", 10, 2);
        assertEquals(2, limited.size());
        assertEquals("Near Vet", limited.get(0).getName());

        List<Place> withinFive = GuidePlanRules.nearbyPlaces(all, "Rawalpindi", 5, 10);
        assertEquals(2, withinFive.size());
        assertFalse(withinFive.contains(farther));
    }

    @Test
    public void nearbyPlacesHandleMissingInputsSafely() {
        List<Place> all = Arrays.asList(
                place("Near Vet", Place.SOURCE_OSM, "Rawalpindi", "Rawalpindi",
                        33.5651, 73.0169));
        assertTrue(GuidePlanRules.nearbyPlaces(null, "Rawalpindi", 10, 5).isEmpty());
        assertTrue(GuidePlanRules.nearbyPlaces(all, null, 10, 5).isEmpty());
        assertTrue(GuidePlanRules.nearbyPlaces(all, "asdfgh", 10, 5).isEmpty());
        assertTrue(GuidePlanRules.nearbyPlaces(all, "Rawalpindi", 10, 0).isEmpty());
    }
}
