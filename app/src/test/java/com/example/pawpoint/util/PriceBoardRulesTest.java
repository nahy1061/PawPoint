package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.pawpoint.model.PriceReport;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;

/** Unit tests for price validation, price per kg, sorting and the 60-day old badge. */
public class PriceBoardRulesTest {

    private static long daysAgo(int days) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        calendar.add(Calendar.DAY_OF_YEAR, -days);
        return calendar.getTimeInMillis();
    }

    private static PriceReport report(String item, double weightKg, double price, long date) {
        PriceReport r = new PriceReport();
        r.setOwnerUid("user1");
        r.setItem(item);
        r.setBrand("Brand");
        r.setWeightKg(weightKg);
        r.setPrice(price);
        r.setShop("Shop");
        r.setCity("Lahore");
        r.setReportedAt(date);
        return r;
    }

    @Test
    public void parsePositiveAcceptsDecimalsAndRejectsBadInput() {
        assertEquals(1.5, PriceBoardRules.parsePositive(" 1.5 ", 100), 0.0001);
        assertEquals(1000.0, PriceBoardRules.parsePositive("1000", 1000), 0.0001);
        assertEquals(0.01, PriceBoardRules.parsePositive("0.01", 100), 0.0001);
        assertEquals(-1.0, PriceBoardRules.parsePositive("0", 100), 0.0001);
        assertEquals(-1.0, PriceBoardRules.parsePositive("-5", 100), 0.0001);
        assertEquals(-1.0, PriceBoardRules.parsePositive("1e3", 1000), 0.0001);
        assertEquals(-1.0, PriceBoardRules.parsePositive("1.234", 100), 0.0001);
        assertEquals(-1.0, PriceBoardRules.parsePositive("1001", 1000), 0.0001);
        assertEquals(-1.0, PriceBoardRules.parsePositive("abc", 100), 0.0001);
        assertEquals(-1.0, PriceBoardRules.parsePositive("", 100), 0.0001);
        assertEquals(-1.0, PriceBoardRules.parsePositive(null, 100), 0.0001);
    }

    @Test
    public void pricePerKgUsesPriceDividedByWeight() {
        assertEquals(500.0, PriceBoardRules.pricePerKg(1000, 2), 0.0001);
        assertEquals(1000.0, PriceBoardRules.pricePerKg(500, 0.5), 0.0001);
        assertEquals(-1.0, PriceBoardRules.pricePerKg(500, 0), 0.0001);
        assertEquals(-1.0, PriceBoardRules.pricePerKg(0, 1), 0.0001);
    }

    @Test
    public void reportDateCannotBeInTheFuture() {
        long now = System.currentTimeMillis();
        assertTrue(PriceBoardRules.isValidReportDate(daysAgo(0), now));
        assertTrue(PriceBoardRules.isValidReportDate(daysAgo(20), now));
        assertFalse(PriceBoardRules.isValidReportDate(daysAgo(-1), now));
        assertFalse(PriceBoardRules.isValidReportDate(0, now));
    }

    @Test
    public void oldBadgeStartsAfterSixtyFullDays() {
        long now = System.currentTimeMillis();
        assertFalse(PriceBoardRules.isOld(daysAgo(0), now));
        assertFalse(PriceBoardRules.isOld(daysAgo(60), now));
        assertTrue(PriceBoardRules.isOld(daysAgo(61), now));
        assertFalse(PriceBoardRules.isOld(0, now));
    }

    @Test
    public void missingDateOrBadFieldsAreNotDisplayed() {
        long now = System.currentTimeMillis();
        PriceReport valid = report("Dog food", 2, 1000, daysAgo(1));
        assertTrue(PriceBoardRules.isValidReport(valid, now));

        PriceReport noDate = report("Dog food", 2, 1000, 0);
        assertFalse(PriceBoardRules.isDisplayable(noDate));
        assertFalse(PriceBoardRules.isValidReport(noDate, now));

        PriceReport noShop = report("Dog food", 2, 1000, daysAgo(1));
        noShop.setShop("   ");
        assertFalse(PriceBoardRules.isDisplayable(noShop));

        PriceReport badWeight = report("Dog food", 0, 1000, daysAgo(1));
        assertFalse(PriceBoardRules.isDisplayable(badWeight));

        PriceReport future = report("Dog food", 2, 1000, daysAgo(-1));
        assertTrue(PriceBoardRules.isDisplayable(future));
        assertFalse(PriceBoardRules.isValidReport(future, now));
    }

    @Test
    public void visibleSortedCheapestPerKgFirstAndSkipsInvalidRows() {
        long now = System.currentTimeMillis();
        PriceReport expensive = report("A food", 2, 1000, daysAgo(2));
        PriceReport cheapest = report("B food", 1, 400, daysAgo(1));
        PriceReport middle = report("C food", 5, 600, daysAgo(10));
        PriceReport noDate = report("No date", 1, 1, 0);
        PriceReport badWeight = report("Bad", 0, 100, daysAgo(1));

        List<PriceReport> sorted = PriceBoardRules.visibleSorted(
                Arrays.asList(expensive, noDate, middle, badWeight, cheapest));

        assertEquals(3, sorted.size());
        assertEquals("C food", sorted.get(0).getItem());
        assertEquals("B food", sorted.get(1).getItem());
        assertEquals("A food", sorted.get(2).getItem());
    }

    @Test
    public void equalPricePerKgUsesNewerReportFirst() {
        PriceReport older = report("Same", 2, 1000, daysAgo(5));
        older.setBrand("B");
        PriceReport newer = report("Same", 1, 500, daysAgo(1));
        newer.setBrand("A");
        List<PriceReport> rows = new ArrayList<>(Arrays.asList(older, newer));
        PriceBoardRules.sortCheapestFirst(rows);
        assertEquals("A", rows.get(0).getBrand());
        assertEquals("B", rows.get(1).getBrand());
    }

    @Test
    public void textLengthsAreBounded() {
        assertTrue(PriceBoardRules.isValidText("A", 80));
        assertFalse(PriceBoardRules.isValidText("   ", 80));
        assertFalse(PriceBoardRules.isValidText(null, 80));
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 81; i++) {
            longText.append('x');
        }
        assertFalse(PriceBoardRules.isValidText(longText.toString(), 80));
        assertTrue(PriceBoardRules.isValidText(longText.substring(0, 80), 80));
    }
}
