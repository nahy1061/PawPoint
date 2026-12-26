package com.example.pawpoint.util;

import com.example.pawpoint.model.Reminder;

import java.util.Calendar;

/**
 * Pure-Java rules for day-level pet reminders.
 * WorkManager uses these dates, so no exact-alarm permission is needed.
 */
public final class ReminderRules {

    public static final int[] REPEAT_OPTIONS_DAYS = {0, 7, 30, 90, 365};
    public static final long DAY_MS = 24L * 60L * 60L * 1000L;

    private ReminderRules() {
    }

    public static int normalizeRepeatDays(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return 0;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            for (int allowed : REPEAT_OPTIONS_DAYS) {
                if (allowed == value) {
                    return value;
                }
            }
        } catch (NumberFormatException ignored) {
            // Fall through to one-time.
        }
        return 0;
    }

    public static String repeatDaysValue(int days) {
        return days <= 0 ? "" : String.valueOf(days);
    }

    public static long startOfDay(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Day-level due time: 9:00 local time on the chosen date. */
    public static long atNineAm(int year, int monthZeroBased, int dayOfMonth) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, monthZeroBased, dayOfMonth, 9, 0, 0);
        return c.getTimeInMillis();
    }

    public static long atNineAm(long anyTimeOnDate) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(anyTimeOnDate);
        c.set(Calendar.HOUR_OF_DAY, 9);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Whole local calendar days from now until due (negative means overdue). */
    public static int daysUntil(long dueDate, long now) {
        long diff = startOfDay(dueDate) - startOfDay(now);
        return (int) Math.round(diff / (double) DAY_MS);
    }

    public static boolean isBeforeToday(long dueDate, long now) {
        return startOfDay(dueDate) < startOfDay(now);
    }

    /** Snooze moves the reminder one day later, starting from now if it is overdue. */
    public static long snoozeOneDay(long dueDate, long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(Math.max(now, dueDate));
        c.add(Calendar.DAY_OF_YEAR, 1);
        return c.getTimeInMillis();
    }

    /** Next 9:00 occurrence after the current due date, always in the future. */
    public static long nextOccurrence(long currentDue, int repeatDays, long now) {
        if (repeatDays <= 0) {
            return currentDue;
        }
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(atNineAm(currentDue));
        do {
            c.add(Calendar.DAY_OF_YEAR, repeatDays);
        } while (c.getTimeInMillis() <= now);
        return c.getTimeInMillis();
    }

    /**
     * Marks a reminder done. One-time reminders stay done; repeating reminders move
     * to their next future date and stay active.
     *
     * @return true when the reminder is now finished (one-time), false when rescheduled
     */
    public static boolean markDone(Reminder reminder, long now) {
        int repeat = normalizeRepeatDays(reminder.getRepeatDays());
        if (repeat <= 0) {
            reminder.setDone(true);
            return true;
        }
        reminder.setDueDate(nextOccurrence(reminder.getDueDate(), repeat, now));
        reminder.setDone(false);
        return false;
    }

    /** Snooze keeps the reminder active and moves it one day later. */
    public static void snooze(Reminder reminder, long now) {
        reminder.setDueDate(snoozeOneDay(reminder.getDueDate(), now));
        reminder.setDone(false);
    }
}
