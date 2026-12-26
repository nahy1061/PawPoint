package com.example.pawpoint.util;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Parses and measures optional pet birth dates stored as yyyy-MM-dd. */
public final class PetAge {

    private PetAge() {
    }

    /** Strict parser; returns -1 for empty, badly formatted or impossible dates. */
    public static long parseBirthDate(String text) {
        if (text == null || text.trim().isEmpty()) {
            return -1;
        }
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setLenient(false);
        try {
            Date date = format.parse(text.trim());
            if (date == null) {
                return -1;
            }
            Calendar c = Calendar.getInstance();
            c.setTime(date);
            c.set(Calendar.HOUR_OF_DAY, 12);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            return c.getTimeInMillis();
        } catch (ParseException e) {
            return -1;
        }
    }

    public static String formatBirthDate(long millis) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        return format.format(new Date(millis));
    }

    /** Returns {years, months} for a valid past birth date, or null. */
    public static int[] ageParts(String birthDate, long now) {
        long birth = parseBirthDate(birthDate);
        if (birth < 0 || birth > now) {
            return null;
        }
        Calendar from = Calendar.getInstance();
        from.setTimeInMillis(birth);
        Calendar to = Calendar.getInstance();
        to.setTimeInMillis(now);
        int years = to.get(Calendar.YEAR) - from.get(Calendar.YEAR);
        int months = to.get(Calendar.MONTH) - from.get(Calendar.MONTH);
        if (to.get(Calendar.DAY_OF_MONTH) < from.get(Calendar.DAY_OF_MONTH)) {
            months--;
        }
        if (months < 0) {
            years--;
            months += 12;
        }
        if (years < 0) {
            return null;
        }
        return new int[]{years, months};
    }
}
