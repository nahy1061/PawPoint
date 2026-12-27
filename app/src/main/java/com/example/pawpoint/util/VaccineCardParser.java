package com.example.pawpoint.util;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds possible dates in vaccine-card OCR text. It only suggests dates:
 * the user still has to confirm one before a reminder is saved.
 */
public final class VaccineCardParser {

    private static final String MONTH =
            "(Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|"
                    + "Jul(?:y)?|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|"
                    + "Nov(?:ember)?|Dec(?:ember)?)";

    private static final Pattern ISO = Pattern.compile(
            "(?<!\\d)(20\\d{2})\\s*[-/.]\\s*(0?[1-9]|1[0-2])\\s*[-/.]\\s*"
                    + "(0?[1-9]|[12]\\d|3[01])(?!\\d)");
    private static final Pattern DAY_MONTH_YEAR_NUMBERS = Pattern.compile(
            "(?<!\\d)(0?[1-9]|[12]\\d|3[01])\\s*[/.\\-]\\s*(0?[1-9]|1[0-2])\\s*[/.\\-]\\s*"
                    + "(20\\d{2}|\\d{2})(?!\\d)");
    private static final Pattern DAY_MONTH_NAME_YEAR = Pattern.compile(
            "(?<![A-Za-z0-9])(0?[1-9]|[12]\\d|3[01])\\s*[\\-/. ]\\s*" + MONTH
                    + "\\s*[,\\-/. ]+\\s*(20\\d{2}|\\d{2})(?!\\d)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MONTH_NAME_DAY_YEAR = Pattern.compile(
            "(?<![A-Za-z0-9])" + MONTH + "\\s*[\\-/. ]+\\s*"
                    + "(0?[1-9]|[12]\\d|3[01])\\s*[,\\-/. ]+\\s*(20\\d{2}|\\d{2})(?!\\d)",
            Pattern.CASE_INSENSITIVE);

    private VaccineCardParser() {
    }

    /** Returns unique valid dates in ascending order, at 9:00 local time. */
    public static List<Long> findDates(String ocrText) {
        List<Long> found = new ArrayList<>();
        if (ocrText == null || ocrText.trim().isEmpty()) {
            return found;
        }
        Set<Long> unique = new HashSet<>();
        // OCR often reads the digits 0 and 1 as letters O/o and I/l.
        // Fix only numeric date matches, keeping month-name matching on the original text.
        String numericText = ocrText.replace('O', '0').replace('o', '0')
                .replace('I', '1').replace('l', '1');

        Matcher m = ISO.matcher(numericText);
        while (m.find()) {
            addDate(unique, parse(parseYear(m.group(1)),
                    Integer.parseInt(m.group(2)) - 1, Integer.parseInt(m.group(3))));
        }

        m = DAY_MONTH_YEAR_NUMBERS.matcher(numericText);
        while (m.find()) {
            addDate(unique, parse(parseYear(m.group(3)), Integer.parseInt(m.group(2)) - 1,
                    Integer.parseInt(m.group(1))));
        }

        m = DAY_MONTH_NAME_YEAR.matcher(ocrText);
        while (m.find()) {
            addDate(unique, parse(parseYear(m.group(3)), monthIndex(m.group(2)),
                    Integer.parseInt(m.group(1))));
        }

        m = MONTH_NAME_DAY_YEAR.matcher(ocrText);
        while (m.find()) {
            addDate(unique, parse(parseYear(m.group(3)), monthIndex(m.group(1)),
                    Integer.parseInt(m.group(2))));
        }

        found.addAll(unique);
        Collections.sort(found);
        return found;
    }

    private static int parseYear(String value) {
        int year = Integer.parseInt(value);
        return year < 100 ? year + 2000 : year;
    }

    private static void addDate(Set<Long> unique, long value) {
        if (value > 0) {
            unique.add(value);
        }
    }

    private static long parse(int year, int monthZeroBased, int day) {
        if (year < 1990 || year > 2100 || monthZeroBased < 0 || monthZeroBased > 11
                || day < 1 || day > 31) {
            return -1;
        }
        try {
            Calendar c = Calendar.getInstance();
            c.clear();
            c.setLenient(false);
            c.set(year, monthZeroBased, day, 9, 0, 0);
            long millis = c.getTimeInMillis();
            if (c.get(Calendar.YEAR) != year || c.get(Calendar.MONTH) != monthZeroBased
                    || c.get(Calendar.DAY_OF_MONTH) != day) {
                return -1;
            }
            return millis;
        } catch (IllegalArgumentException e) {
            return -1;
        }
    }

    private static int monthIndex(String name) {
        if (name == null) {
            return -1;
        }
        String key = name.toLowerCase(Locale.US).substring(0, Math.min(3, name.length()));
        switch (key) {
            case "jan":
                return 0;
            case "feb":
                return 1;
            case "mar":
                return 2;
            case "apr":
                return 3;
            case "may":
                return 4;
            case "jun":
                return 5;
            case "jul":
                return 6;
            case "aug":
                return 7;
            case "sep":
                return 8;
            case "oct":
                return 9;
            case "nov":
                return 10;
            case "dec":
                return 11;
            default:
                return -1;
        }
    }
}
