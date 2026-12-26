package com.example.pawpoint.util;

import android.content.Context;

import com.example.pawpoint.R;
import com.example.pawpoint.model.Pet;

/** Friendly labels shared by pet cards and the pet detail header. */
public final class PetFormat {

    private PetFormat() {
    }

    /** For example "Dog · 2 years". Falls back to just the pet type. */
    public static String meta(Context context, Pet pet) {
        if (pet == null) {
            return "";
        }
        String age = ageText(context, pet);
        if (age.isEmpty()) {
            return pet.getType();
        }
        return pet.getType() + context.getString(R.string.pet_meta_separator) + age;
    }

    /** Age from the optional birth date; empty when there is no valid past date. */
    public static String ageText(Context context, Pet pet) {
        if (pet == null) {
            return "";
        }
        int[] parts = PetAge.ageParts(pet.getBirthDate(), System.currentTimeMillis());
        if (parts == null) {
            return "";
        }
        int years = parts[0];
        int months = parts[1];
        if (years > 0) {
            return context.getResources().getQuantityString(R.plurals.pet_age_years,
                    years, years);
        }
        if (months > 0) {
            return context.getResources().getQuantityString(R.plurals.pet_age_months,
                    months, months);
        }
        return context.getString(R.string.pet_age_under_month);
    }

    /** "Born 12 Mar 2023" when set, otherwise empty. */
    public static String birthText(Context context, Pet pet) {
        if (pet == null || pet.getBirthDate().trim().isEmpty()) {
            return "";
        }
        long millis = PetAge.parseBirthDate(pet.getBirthDate());
        String date = millis > 0
                ? ReminderFormat.shortDate(context, millis)
                : pet.getBirthDate();
        return context.getString(R.string.pet_birth_date_value, date);
    }
}
