package com.example.pawpoint.util;

import com.example.pawpoint.model.PriceReport;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Stage 8: pure-Java rules for the community price board.
 * No price is valid without a date; prices are compared per kilogram;
 * reports older than 60 days are marked "Old".
 */
public final class PriceBoardRules {

    public static final int MAX_ITEM = 80;
    public static final int MAX_BRAND = 80;
    public static final int MAX_SHOP = 100;
    public static final int MAX_CITY = 80;
    public static final double MAX_WEIGHT_KG = 1000.0;
    public static final double MAX_PRICE = 10000000.0;
    public static final int OLD_AFTER_DAYS = 60;

    private static final Pattern DECIMAL = Pattern.compile("^\\d{1,8}(\\.\\d{1,2})?$");

    private PriceBoardRules() {
    }

    /** Midnight at the start of the phone's local day for a timestamp. */
    public static long localDayStart(long millis) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(millis);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    /** Strictly parses a positive amount with at most 2 decimal places, or returns -1. */
    public static double parsePositive(String raw, double max) {
        if (raw == null || max <= 0) {
            return -1;
        }
        String text = raw.trim();
        if (!DECIMAL.matcher(text).matches()) {
            return -1;
        }
        try {
            BigDecimal value = new BigDecimal(text);
            if (value.signum() <= 0 || value.compareTo(BigDecimal.valueOf(max)) > 0) {
                return -1;
            }
            return value.doubleValue();
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static boolean isValidText(String value, int maxLength) {
        if (value == null || maxLength <= 0) {
            return false;
        }
        String text = value.trim();
        return !text.isEmpty() && text.length() <= maxLength;
    }

    public static boolean isValidWeight(double weightKg) {
        return Double.isFinite(weightKg) && weightKg > 0 && weightKg <= MAX_WEIGHT_KG;
    }

    public static boolean isValidPrice(double price) {
        return Double.isFinite(price) && price > 0 && price <= MAX_PRICE;
    }

    /** A report date cannot be in the future (compared by local calendar day). */
    public static boolean isValidReportDate(long reportedAt, long nowMillis) {
        if (reportedAt <= 0 || nowMillis <= 0) {
            return false;
        }
        return localDayStart(reportedAt) <= localDayStart(nowMillis);
    }

    /** Fields needed to show a row; a missing or zero date means the row must be skipped. */
    public static boolean isDisplayable(PriceReport report) {
        if (report == null) {
            return false;
        }
        return isValidText(report.getItem(), MAX_ITEM)
                && isValidText(report.getBrand(), MAX_BRAND)
                && isValidText(report.getShop(), MAX_SHOP)
                && isValidText(report.getCity(), MAX_CITY)
                && isValidWeight(report.getWeightKg())
                && isValidPrice(report.getPrice())
                && report.getReportedAt() > 0;
    }

    public static boolean isValidReport(PriceReport report, long nowMillis) {
        return isDisplayable(report)
                && isValidReportDate(report.getReportedAt(), nowMillis);
    }

    /** Price per kilograms, or -1 when the price or weight is invalid. */
    public static double pricePerKg(double price, double weightKg) {
        if (!isValidPrice(price) || !isValidWeight(weightKg)) {
            return -1;
        }
        double value = price / weightKg;
        return Double.isFinite(value) ? value : -1;
    }

    public static double pricePerKg(PriceReport report) {
        return report == null ? -1 : pricePerKg(report.getPrice(), report.getWeightKg());
    }

    /** True only when the report day is more than 60 calendar days before today. */
    public static boolean isOld(long reportedAt, long nowMillis) {
        if (reportedAt <= 0 || nowMillis <= 0) {
            return false;
        }
        Calendar cutoff = Calendar.getInstance();
        cutoff.setTimeInMillis(nowMillis);
        cutoff.set(Calendar.HOUR_OF_DAY, 0);
        cutoff.set(Calendar.MINUTE, 0);
        cutoff.set(Calendar.SECOND, 0);
        cutoff.set(Calendar.MILLISECOND, 0);
        cutoff.add(Calendar.DAY_OF_YEAR, -OLD_AFTER_DAYS);
        return localDayStart(reportedAt) < cutoff.getTimeInMillis();
    }

    /** Valid, dated rows only, sorted cheapest price per kg first. */
    public static List<PriceReport> visibleSorted(List<PriceReport> reports) {
        List<PriceReport> rows = new ArrayList<>();
        if (reports != null) {
            for (PriceReport report : reports) {
                if (isDisplayable(report)) {
                    rows.add(report);
                }
            }
        }
        sortCheapestFirst(rows);
        return rows;
    }

    /** Sorts a copy in place; ties use the newest report, then names for a stable order. */
    public static void sortCheapestFirst(List<PriceReport> reports) {
        if (reports == null) {
            return;
        }
        Collections.sort(reports, new Comparator<PriceReport>() {
            @Override
            public int compare(PriceReport a, PriceReport b) {
                int byPrice = Double.compare(pricePerKg(a), pricePerKg(b));
                if (byPrice != 0) {
                    return byPrice;
                }
                int byDate = Long.compare(b.getReportedAt(), a.getReportedAt());
                if (byDate != 0) {
                    return byDate;
                }
                int byItem = a.getItem().compareToIgnoreCase(b.getItem());
                if (byItem != 0) {
                    return byItem;
                }
                return a.getBrand().toLowerCase(Locale.US)
                        .compareTo(b.getBrand().toLowerCase(Locale.US));
            }
        });
    }
}
