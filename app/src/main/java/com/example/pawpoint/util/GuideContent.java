package com.example.pawpoint.util;

import com.example.pawpoint.R;
import com.example.pawpoint.data.Place;
import com.example.pawpoint.model.Pet;

/**
 * Stage 7: maps pure-Java guide keys to text stored in strings.xml.
 * Keeping the copy in resources makes Urdu translation possible later.
 */
public final class GuideContent {

    private GuideContent() {
    }

    public static int typeLabelRes(String petType) {
        String type = GuidePlanRules.normalizeType(petType);
        if (Pet.TYPE_DOG.equals(type)) {
            return R.string.guide_type_dog;
        }
        if (Pet.TYPE_CAT.equals(type)) {
            return R.string.guide_type_cat;
        }
        if (Pet.TYPE_BIRD.equals(type)) {
            return R.string.guide_type_bird;
        }
        if (Pet.TYPE_RABBIT.equals(type)) {
            return R.string.guide_type_rabbit;
        }
        return R.string.guide_type_other;
    }

    public static int checklistTitleRes(String key) {
        String code = key == null ? "" : key;
        int colon = code.lastIndexOf(':');
        if (colon >= 0) {
            code = code.substring(colon + 1);
        }
        switch (code) {
            case "space":
                return R.string.guide_check_space;
            case "food_water":
                return R.string.guide_check_food_water;
            case "bedding":
                return R.string.guide_check_bedding;
            case "carrier":
                return R.string.guide_check_carrier;
            case "vet_check":
                return R.string.guide_check_vet;
            case "contacts":
                return R.string.guide_check_contacts;
            case "budget":
                return R.string.guide_check_budget;
            case "dog_id_tag":
                return R.string.guide_check_dog_tag;
            case "cat_litter":
                return R.string.guide_check_cat_litter;
            case "bird_cage":
                return R.string.guide_check_bird_cage;
            case "rabbit_pen":
                return R.string.guide_check_rabbit_pen;
            case "other_habitat":
                return R.string.guide_check_other_habitat;
            case "age_young":
                return R.string.guide_check_age_young;
            case "age_junior":
                return R.string.guide_check_age_junior;
            case "age_adult":
                return R.string.guide_check_age_adult;
            case "age_older":
                return R.string.guide_check_age_older;
            case "budget_check":
                return R.string.guide_check_budget_review;
            default:
                return R.string.guide_check_generic;
        }
    }

    public static int costLabelRes(String costKey) {
        String key = costKey == null ? "" : costKey;
        if (GuidePlanRules.COST_FOOD.equals(key)) {
            return R.string.guide_cost_food;
        }
        if (GuidePlanRules.COST_BEDDING.equals(key)) {
            return R.string.guide_cost_bedding;
        }
        if (GuidePlanRules.COST_VET.equals(key)) {
            return R.string.guide_cost_vet;
        }
        if (GuidePlanRules.COST_CARRIER.equals(key)) {
            return R.string.guide_cost_carrier;
        }
        if (GuidePlanRules.COST_TOYS.equals(key)) {
            return R.string.guide_cost_toys;
        }
        return R.string.guide_cost_other;
    }

    public static int ageBandLabelRes(int band) {
        if (band == GuidePlanRules.AGE_BAND_YOUNG) {
            return R.string.guide_plan_band_young;
        }
        if (band == GuidePlanRules.AGE_BAND_JUNIOR) {
            return R.string.guide_plan_band_junior;
        }
        if (band == GuidePlanRules.AGE_BAND_ADULT) {
            return R.string.guide_plan_band_adult;
        }
        return R.string.guide_plan_band_older;
    }

    public static int placeCategoryRes(String category) {
        if (Place.VET.equals(category)) {
            return R.string.category_vet;
        }
        if (Place.SHOP.equals(category)) {
            return R.string.category_shop;
        }
        if (Place.SHELTER.equals(category)) {
            return R.string.category_shelter;
        }
        return R.string.category_place;
    }

    public static int[] guideParagraphs(String petType) {
        String type = GuidePlanRules.normalizeType(petType);
        if (Pet.TYPE_DOG.equals(type)) {
            return new int[]{
                    R.string.guide_dog_p1, R.string.guide_dog_p2, R.string.guide_dog_p3
            };
        }
        if (Pet.TYPE_CAT.equals(type)) {
            return new int[]{
                    R.string.guide_cat_p1, R.string.guide_cat_p2, R.string.guide_cat_p3
            };
        }
        if (Pet.TYPE_BIRD.equals(type)) {
            return new int[]{
                    R.string.guide_bird_p1, R.string.guide_bird_p2, R.string.guide_bird_p3
            };
        }
        if (Pet.TYPE_RABBIT.equals(type)) {
            return new int[]{
                    R.string.guide_rabbit_p1, R.string.guide_rabbit_p2, R.string.guide_rabbit_p3
            };
        }
        return new int[]{
                R.string.guide_other_p1, R.string.guide_other_p2, R.string.guide_other_p3
        };
    }

    public static int[] pakistanTips() {
        return new int[]{
                R.string.guide_tip_heat,
                R.string.guide_tip_power,
                R.string.guide_tip_rain,
                R.string.guide_tip_emergency
        };
    }
}
