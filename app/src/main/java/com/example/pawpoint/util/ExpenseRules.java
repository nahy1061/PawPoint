package com.example.pawpoint.util;

import com.example.pawpoint.model.Expense;

import java.math.BigDecimal;
import java.util.List;

/** Pure-Java spending/budget rules. */
public final class ExpenseRules {

    public static final double MAX_AMOUNT = 99_999_999.99;

    private ExpenseRules() {
    }

    /** Parses a positive PKR amount; returns -1 when the text is not a valid amount. */
    public static double parseAmount(String raw) {
        if (raw == null) {
            return -1;
        }
        String cleaned = raw.trim().replace(",", "").replace(" ", "");
        if (!cleaned.matches("^\\d+(\\.\\d{1,2})?$")) {
            return -1;
        }
        try {
            BigDecimal value = new BigDecimal(cleaned);
            if (value.signum() <= 0 || value.doubleValue() > MAX_AMOUNT) {
                return -1;
            }
            return value.doubleValue();
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static double total(List<Expense> expenses) {
        if (expenses == null) {
            return 0;
        }
        double total = 0;
        for (Expense e : expenses) {
            if (e != null && Double.isFinite(e.getAmount()) && e.getAmount() > 0) {
                total += e.getAmount();
            }
        }
        return Math.round(total * 100.0) / 100.0;
    }

    /** Progress width 0-100; 0 when there is no budget. Over-budget clamps at 100. */
    public static int budgetPercent(double spent, double budget) {
        if (!(budget > 0) || !(spent > 0)) {
            return 0;
        }
        return (int) Math.min(100, Math.round(spent * 100.0 / budget));
    }

    public static boolean isOverBudget(double spent, double budget) {
        return budget > 0 && spent > budget + 0.004;
    }

    public static double remaining(double spent, double budget) {
        return Math.max(0, Math.round((budget - spent) * 100.0) / 100.0);
    }
}
