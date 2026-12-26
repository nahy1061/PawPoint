package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.pawpoint.model.Reminder;

import org.junit.Test;

import java.util.Calendar;

/** Unit tests for reminder dates, repeat rules, done and snooze. */
public class ReminderRulesTest {

    private static long atNoon(int year, int month, int day) {
        Calendar c = Calendar.getInstance();
        c.set(year, month, day, 12, 0, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    @Test
    public void onlyTheFiveDayOptionsAreAccepted() {
        assertEquals(0, ReminderRules.normalizeRepeatDays(""));
        assertEquals(0, ReminderRules.normalizeRepeatDays(null));
        assertEquals(0, ReminderRules.normalizeRepeatDays("14"));
        assertEquals(7, ReminderRules.normalizeRepeatDays("7"));
        assertEquals(30, ReminderRules.normalizeRepeatDays(" 30 "));
        assertEquals(90, ReminderRules.normalizeRepeatDays("90"));
        assertEquals(365, ReminderRules.normalizeRepeatDays("365"));
        assertEquals("", ReminderRules.repeatDaysValue(0));
        assertEquals("90", ReminderRules.repeatDaysValue(90));
    }

    @Test
    public void dayDifferenceUsesLocalCalendarDates() {
        long now = atNoon(2026, Calendar.DECEMBER, 26);
        long today = ReminderRules.atNineAm(2026, Calendar.DECEMBER, 26);
        long tomorrow = ReminderRules.atNineAm(2026, Calendar.DECEMBER, 27);
        long yesterday = ReminderRules.atNineAm(2026, Calendar.DECEMBER, 25);
        assertEquals(0, ReminderRules.daysUntil(today, now));
        assertEquals(1, ReminderRules.daysUntil(tomorrow, now));
        assertEquals(-1, ReminderRules.daysUntil(yesterday, now));
        assertTrue(ReminderRules.isBeforeToday(yesterday, now));
        assertFalse(ReminderRules.isBeforeToday(today, now));
    }

    @Test
    public void doneMarksOneTimeReminderFinished() {
        Reminder r = new Reminder();
        r.setDueDate(ReminderRules.atNineAm(2026, Calendar.JANUARY, 10));
        r.setRepeatDays("");
        long now = atNoon(2026, Calendar.JANUARY, 9);
        assertTrue(ReminderRules.markDone(r, now));
        assertTrue(r.isDone());
    }

    @Test
    public void doneMovesRepeatingReminderToNextFutureDate() {
        Reminder r = new Reminder();
        r.setDueDate(ReminderRules.atNineAm(2026, Calendar.JANUARY, 1));
        r.setRepeatDays("30");
        long now = atNoon(2026, Calendar.MARCH, 15);
        assertFalse(ReminderRules.markDone(r, now));
        assertFalse(r.isDone());
        long expected = ReminderRules.atNineAm(2026, Calendar.APRIL, 1);
        assertEquals(expected, r.getDueDate());
        assertTrue(r.getDueDate() > now);
    }

    @Test
    public void nextOccurrenceKeepsNineAmForFutureReminder() {
        long due = ReminderRules.atNineAm(2026, Calendar.DECEMBER, 26);
        long now = atNoon(2026, Calendar.DECEMBER, 20);
        long next = ReminderRules.nextOccurrence(due, 7, now);
        assertEquals(ReminderRules.atNineAm(2027, Calendar.JANUARY, 2), next);
    }

    @Test
    public void snoozeAddsOneDayAndReactivates() {
        Reminder r = new Reminder();
        long due = ReminderRules.atNineAm(2026, Calendar.DECEMBER, 20);
        long now = atNoon(2026, Calendar.DECEMBER, 26);
        r.setDueDate(due);
        r.setDone(true);
        ReminderRules.snooze(r, now);
        assertFalse(r.isDone());
        assertEquals(1, ReminderRules.daysUntil(r.getDueDate(), now));
    }
}
