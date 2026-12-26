package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.pawpoint.model.Expense;

import org.junit.Test;

import java.util.Arrays;

/** Unit tests for PKR spending, budgets and monthly date ranges. */
public class ExpenseRulesTest {

    private static Expense expense(double amount) {
        Expense e = new Expense();
        e.setAmount(amount);
        return e;
    }

    @Test
    public void parsesPositiveAmountsWithOptionalCommas() {
        assertEquals(1250.5, ExpenseRules.parseAmount("1,250.50"), 0.001);
        assertEquals(1200, ExpenseRules.parseAmount(" 1200 "), 0.001);
        assertEquals(0.5, ExpenseRules.parseAmount("0.50"), 0.001);
    }

    @Test
    public void rejectsZeroNegativeAndMalformedAmounts() {
        assertEquals(-1, ExpenseRules.parseAmount("0"), 0.001);
        assertEquals(-1, ExpenseRules.parseAmount("-5"), 0.001);
        assertEquals(-1, ExpenseRules.parseAmount("12.345"), 0.001);
        assertEquals(-1, ExpenseRules.parseAmount("abc"), 0.001);
        assertEquals(-1, ExpenseRules.parseAmount(""), 0.001);
        assertEquals(-1, ExpenseRules.parseAmount(null), 0.001);
    }

    @Test
    public void budgetMathHandlesZeroSpentOnBudgetAndOverBudget() {
        double total = ExpenseRules.total(Arrays.asList(expense(250), expense(100.5), null));
        assertEquals(350.5, total, 0.001);
        assertEquals(0, ExpenseRules.budgetPercent(350.5, 0));
        assertEquals(50, ExpenseRules.budgetPercent(500, 1000));
        assertEquals(100, ExpenseRules.budgetPercent(1000, 1000));
        assertEquals(100, ExpenseRules.budgetPercent(1500, 1000));
        assertFalse(ExpenseRules.isOverBudget(1000, 1000));
        assertTrue(ExpenseRules.isOverBudget(1000.01, 1000));
        assertEquals(0, ExpenseRules.remaining(1500, 1000), 0.001);
        assertEquals(200, ExpenseRules.remaining(800, 1000), 0.001);
    }

    @Test
    public void formatsPakistaniRupees() {
        assertEquals("PKR 1,250.5", MoneyFormat.pkr(1250.5));
        assertEquals("PKR 1,200", MoneyFormat.pkr(1200));
        assertEquals("PKR 0", MoneyFormat.pkr(0));
    }

    @Test
    public void monthNavigationStaysInsideLocalCalendarMonths() {
        long jan = ReminderRules.atNineAm(2026, 0, 15);
        long janStart = MonthUtils.startOfMonth(jan);
        long febStart = MonthUtils.startOfNextMonth(janStart);
        long janAgain = MonthUtils.addMonths(febStart, -1);
        assertEquals(janStart, janAgain);
        assertTrue(MonthUtils.isSameMonth(jan, janStart));
        assertFalse(MonthUtils.isSameMonth(jan, febStart));
        assertEquals(febStart, ReminderRules.startOfDay(febStart));
    }

    @Test
    public void futureDatesAreRejectedForExpenses() {
        long now = ReminderRules.atNineAm(2026, 11, 26);
        assertFalse(MonthUtils.isFutureDate(now, now));
        assertTrue(MonthUtils.isFutureDate(ReminderRules.atNineAm(2026, 11, 27), now));
    }
}
