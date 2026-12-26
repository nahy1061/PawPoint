package com.example.pawpoint.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Formats and adds Pakistani rupee amounts without relying on a device currency setting. */
public final class MoneyFormat {

    private MoneyFormat() {
    }

    public static String pkr(double amount) {
        DecimalFormat format = new DecimalFormat("#,##0.##",
                DecimalFormatSymbols.getInstance(Locale.US));
        return "PKR " + format.format(amount);
    }
}
