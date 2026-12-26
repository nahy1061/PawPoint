package com.example.pawpoint.util;

import java.util.Calendar;

/** Local calendar-month boundaries used by the pet spending screen. */
public final class MonthUtils {

    private MonthUtils() {
    }

    public static long startOfMonth(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public static long startOfNextMonth(long monthStart) {
        return addMonths(monthStart, 1);
    }

    public static long addMonths(long monthStart, int deltaMonths) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(startOfMonth(monthStart));
        c.add(Calendar.MONTH, deltaMonths);
        return c.getTimeInMillis();
    }

    public static boolean isSameMonth(long a, long b) {
        return startOfMonth(a) == startOfMonth(b);
    }

    /** Date used when adding an expense while a month is being viewed. */
    public static long defaultExpenseDate(long viewedMonthStart, long now) {
        if (isSameMonth(viewedMonthStart, now)) {
            return now;
        }
        if (viewedMonthStart < startOfMonth(now)) {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(addMonths(viewedMonthStart, 1));
            c.add(Calendar.DAY_OF_MONTH, -1);
            c.set(Calendar.HOUR_OF_DAY, 12);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            return c.getTimeInMillis();
        }
        return viewedMonthStart;
    }

    public static boolean isFutureDate(long date, long now) {
        return ReminderRules.startOfDay(date) > ReminderRules.startOfDay(now);
    }
}
