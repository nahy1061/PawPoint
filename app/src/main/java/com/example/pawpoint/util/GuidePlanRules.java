package com.example.pawpoint.util;

import com.example.pawpoint.data.Place;
import com.example.pawpoint.model.Pet;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stage 7: pure-Java planning rules for the Guide tab.
 * Kept free of Android classes so every decision can be tested on the computer.
 */
public final class GuidePlanRules {

    public static final String[] PET_TYPES = {
            Pet.TYPE_DOG, Pet.TYPE_CAT, Pet.TYPE_BIRD, Pet.TYPE_RABBIT, Pet.TYPE_OTHER
    };

    /** Shared Guide dashboard scope; plans keep their own pet-type scopes. */
    public static final String SHARED_GUIDE_TYPE = "General";

    /** Shared calculator preference scope; AppPrefs normalizes this to Other. */
    public static final String SHARED_COST_TYPE = Pet.TYPE_OTHER;

    public static final int MIN_AGE_MONTHS = 0;
    public static final int MAX_AGE_MONTHS = 600;
    public static final double MAX_AMOUNT = 99999999.99;

    public static final int AGE_BAND_YOUNG = 0;
    public static final int AGE_BAND_JUNIOR = 1;
    public static final int AGE_BAND_ADULT = 2;
    public static final int AGE_BAND_OLDER = 3;

    public static final int BUDGET_WITHIN = 0;
    public static final int BUDGET_OVER = 1;

    public static final String COST_FOOD = "food";
    public static final String COST_BEDDING = "bedding";
    public static final String COST_VET = "vet";
    public static final String COST_CARRIER = "carrier";
    public static final String COST_TOYS = "toys";
    public static final String COST_OTHER = "other";

    /** Order used by the calculator fields, saved values and estimate breakdown. */
    public static final String[] COST_KEYS = {
            COST_FOOD, COST_BEDDING, COST_VET, COST_CARRIER, COST_TOYS, COST_OTHER
    };

    private static final String[] COMMON_FIRST_WEEK_CODES = {
            "space", "food_water", "bedding", "carrier", "vet_check", "contacts", "budget"
    };

    private GuidePlanRules() {
    }

    // ---------------------------------------------------------- pet types and keys

    /** Returns the exact stored pet type name, falling back to Other for unknown text. */
    public static String normalizeType(String petType) {
        if (petType != null) {
            String trimmed = petType.trim();
            for (String type : PET_TYPES) {
                if (type.equalsIgnoreCase(trimmed)) {
                    return type;
                }
            }
        }
        return Pet.TYPE_OTHER;
    }

    public static List<String> firstWeekKeys(String petType) {
        String type = normalizeType(petType);
        List<String> keys = new ArrayList<>();
        for (String code : COMMON_FIRST_WEEK_CODES) {
            keys.add("first_week:" + type + ":" + code);
        }
        keys.add("first_week:" + type + ":" + typeItemCode(type));
        return keys;
    }

    /** Seven common first-week tasks shown on the shared Guide dashboard. */
    public static List<String> sharedFirstWeekKeys() {
        List<String> keys = new ArrayList<>();
        for (String code : COMMON_FIRST_WEEK_CODES) {
            keys.add("first_week:" + SHARED_GUIDE_TYPE + ":" + code);
        }
        return keys;
    }

    /** Checklist for a rule-based plan: first-week tasks plus age and budget prompts. */
    public static List<String> planChecklistKeys(String petType, int ageMonths) {
        String type = normalizeType(petType);
        List<String> keys = new ArrayList<>(firstWeekKeys(type));
        int band = ageBand(ageMonths);
        if (band >= 0) {
            keys.add("plan:" + type + ":" + ageCode(band));
        }
        keys.add("plan:" + type + ":budget_check");
        return keys;
    }

    private static String typeItemCode(String type) {
        if (Pet.TYPE_DOG.equals(type)) {
            return "dog_id_tag";
        }
        if (Pet.TYPE_CAT.equals(type)) {
            return "cat_litter";
        }
        if (Pet.TYPE_BIRD.equals(type)) {
            return "bird_cage";
        }
        if (Pet.TYPE_RABBIT.equals(type)) {
            return "rabbit_pen";
        }
        return "other_habitat";
    }

    // ------------------------------------------------------------------- age rules

    public static boolean isValidAge(int ageMonths) {
        return ageMonths >= MIN_AGE_MONTHS && ageMonths <= MAX_AGE_MONTHS;
    }

    /** Rough planning groups, not a health or life-stage diagnosis. */
    public static int ageBand(int ageMonths) {
        if (!isValidAge(ageMonths)) {
            return -1;
        }
        if (ageMonths < 6) {
            return AGE_BAND_YOUNG;
        }
        if (ageMonths < 12) {
            return AGE_BAND_JUNIOR;
        }
        if (ageMonths < 84) {
            return AGE_BAND_ADULT;
        }
        return AGE_BAND_OLDER;
    }

    private static String ageCode(int band) {
        if (band == AGE_BAND_YOUNG) {
            return "age_young";
        }
        if (band == AGE_BAND_JUNIOR) {
            return "age_junior";
        }
        if (band == AGE_BAND_ADULT) {
            return "age_adult";
        }
        return "age_older";
    }

    // --------------------------------------------------------------- money rules

    /** Accepts zero or more for one line; rejects blanks, negatives and more than two decimals. */
    public static double parseAmount(String raw) {
        if (raw == null) {
            return -1;
        }
        String text = raw.trim().replace(",", "").replace(" ", "");
        if (!text.matches("^\\d+(\\.\\d{1,2})?$")) {
            return -1;
        }
        try {
            BigDecimal value = new BigDecimal(text);
            if (value.compareTo(BigDecimal.valueOf(MAX_AMOUNT)) > 0) {
                return -1;
            }
            return value.doubleValue();
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static boolean isValidBudget(double budget) {
        return Double.isFinite(budget) && budget > 0 && budget <= MAX_AMOUNT;
    }

    public static boolean isValidCost(double amount) {
        return Double.isFinite(amount) && amount >= 0 && amount <= MAX_AMOUNT;
    }

    /** Editable sample amounts in PKR. They are placeholders, not real shop prices. */
    public static double[] defaultCosts(String petType) {
        String type = normalizeType(petType);
        if (Pet.TYPE_DOG.equals(type)) {
            return new double[]{9000, 2500, 4000, 4500, 2500, 2000};
        }
        if (Pet.TYPE_CAT.equals(type)) {
            return new double[]{6000, 2500, 4000, 3500, 2000, 1500};
        }
        if (Pet.TYPE_BIRD.equals(type)) {
            return new double[]{2500, 1000, 3000, 6000, 1500, 1000};
        }
        if (Pet.TYPE_RABBIT.equals(type)) {
            return new double[]{3500, 2000, 3500, 5500, 1500, 1000};
        }
        return new double[]{5000, 2000, 4000, 4000, 2000, 2000};
    }

    /** Adds the six calculator lines; returns -1 if the array is incomplete or invalid. */
    public static double costTotal(double[] amounts) {
        if (amounts == null || amounts.length != COST_KEYS.length) {
            return -1;
        }
        double total = 0;
        for (double amount : amounts) {
            if (!isValidCost(amount)) {
                return -1;
            }
            total += amount;
        }
        return total;
    }

    /** Compares a valid first-month estimate with a valid budget. */
    public static int budgetStatus(double estimate, double budget) {
        if (!Double.isFinite(estimate) || estimate < 0 || !isValidBudget(budget)) {
            return -1;
        }
        return estimate <= budget ? BUDGET_WITHIN : BUDGET_OVER;
    }

    /** Plain number for an edit box, without a currency label or trailing zeros. */
    public static String plainAmount(double amount) {
        if (!Double.isFinite(amount) || amount < 0) {
            return "0";
        }
        return BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString();
    }

    // ------------------------------------------------------------ nearby places

    /**
     * Cached places around the chosen city centre, nearest first.
     * Pinned places come before unpinned user places; ties sort by name.
     */
    public static List<Place> nearbyPlaces(List<Place> all, String city, int radiusKm, int limit) {
        List<Place> result = new ArrayList<>();
        CityCoords.Coords centre = CityCoords.find(city);
        if (all == null || centre == null || limit <= 0) {
            return result;
        }
        final String wantedCity = CityCoords.normalize(city);
        if (wantedCity == null) {
            return result;
        }
        final int safeRadius = PlaceArea.normalizeRadiusKm(radiusKm);
        List<Place> scoped = PlaceArea.filterForCityBrowse(all, wantedCity, safeRadius);
        Collections.sort(scoped, (a, b) -> {
            boolean aPinned = a.hasCoordinates();
            boolean bPinned = b.hasCoordinates();
            if (aPinned && bPinned) {
                double aKm = GeoUtils.distanceKm(centre.lat, centre.lng, a);
                double bKm = GeoUtils.distanceKm(centre.lat, centre.lng, b);
                int byDistance = Double.compare(aKm, bKm);
                if (byDistance != 0) {
                    return byDistance;
                }
            } else if (aPinned != bPinned) {
                return aPinned ? -1 : 1;
            }
            int byName = safeName(a).compareToIgnoreCase(safeName(b));
            if (byName != 0) {
                return byName;
            }
            return Long.compare(a.getId(), b.getId());
        });
        for (int i = 0; i < scoped.size() && i < limit; i++) {
            result.add(scoped.get(i));
        }
        return result;
    }

    private static String safeName(Place place) {
        return place.getName() == null ? "" : place.getName();
    }
}
