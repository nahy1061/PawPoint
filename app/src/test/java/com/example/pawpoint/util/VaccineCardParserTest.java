package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;
import java.util.List;

/** Unit tests for suggesting dates from vaccine-card OCR text. */
public class VaccineCardParserTest {

    @Test
    public void findsNumericDayMonthYear() {
        List<Long> dates = VaccineCardParser.findDates("Rabies 12/03/2026 next");
        assertEquals(1, dates.size());
        assertEquals(ReminderRules.atNineAm(2026, Calendar.MARCH, 12), (long) dates.get(0));
    }

    @Test
    public void findsIsoAndDottedDates() {
        List<Long> dates = VaccineCardParser.findDates("2026-03-12 and 05.06.2027");
        assertEquals(2, dates.size());
        assertEquals(ReminderRules.atNineAm(2026, Calendar.MARCH, 12), (long) dates.get(0));
        assertEquals(ReminderRules.atNineAm(2027, Calendar.JUNE, 5), (long) dates.get(1));
    }

    @Test
    public void findsMonthNamesInBothOrders() {
        List<Long> dates = VaccineCardParser.findDates(
                "12 March 2026\nBooster: Mar 12, 2026\nnext 5 Jan 2027");
        assertEquals(2, dates.size());
        assertEquals(ReminderRules.atNineAm(2026, Calendar.MARCH, 12), (long) dates.get(0));
        assertEquals(ReminderRules.atNineAm(2027, Calendar.JANUARY, 5), (long) dates.get(1));
    }

    @Test
    public void twoDigitYearIsReadAs2000s() {
        List<Long> dates = VaccineCardParser.findDates("Deworming 07/04/26");
        assertEquals(1, dates.size());
        assertEquals(ReminderRules.atNineAm(2026, Calendar.APRIL, 7), (long) dates.get(0));
    }

    @Test
    public void twoDigitYearWorksWithMonthNames() {
        List<Long> dates = VaccineCardParser.findDates(
                "Booster 12 Mar 26\nNext Mar 5, 27");
        assertEquals(2, dates.size());
        assertEquals(ReminderRules.atNineAm(2026, Calendar.MARCH, 12), (long) dates.get(0));
        assertEquals(ReminderRules.atNineAm(2027, Calendar.MARCH, 5), (long) dates.get(1));
    }

    @Test
    public void ocrLetterLookalikesInNumericDatesAreFixed() {
        List<Long> dates = VaccineCardParser.findDates(
                "Deworming l2/O3/2O26 and 2O26-O3-l2");
        assertEquals(1, dates.size());
        assertEquals(ReminderRules.atNineAm(2026, Calendar.MARCH, 12), (long) dates.get(0));
    }

    @Test
    public void duplicatesAreRemovedAndDatesAreSorted() {
        List<Long> dates = VaccineCardParser.findDates(
                "05/01/2027, 12 Mar 2026, 2026-03-12, 12/03/2026");
        assertEquals(2, dates.size());
        assertEquals(ReminderRules.atNineAm(2026, Calendar.MARCH, 12), (long) dates.get(0));
        assertEquals(ReminderRules.atNineAm(2027, Calendar.JANUARY, 5), (long) dates.get(1));
    }

    @Test
    public void impossibleDatesAndEmptyTextAreIgnored() {
        assertTrue(VaccineCardParser.findDates(null).isEmpty());
        assertTrue(VaccineCardParser.findDates("  ").isEmpty());
        assertTrue(VaccineCardParser.findDates("31/02/2026 and 13/13/2026 and 123-456").isEmpty());
    }

    @Test
    public void ignoresPhoneAndBatchNumbers() {
        List<Long> dates = VaccineCardParser.findDates(
                "Batch 12345 Phone 03001234567\nDate: 05/06/2026");
        assertEquals(1, dates.size());
        assertEquals(ReminderRules.atNineAm(2026, Calendar.JUNE, 5), (long) dates.get(0));
    }
}
