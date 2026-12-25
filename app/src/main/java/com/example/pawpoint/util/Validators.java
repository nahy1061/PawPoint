package com.example.pawpoint.util;

import java.util.regex.Pattern;

/** Pure Java input validation (no Android classes, so it can be unit tested). */
public final class Validators {

    private static final Pattern EMAIL =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_CHARS = Pattern.compile("^[0-9+\\-() ]+$");

    private Validators() {
    }

    public static boolean isValidName(String name) {
        return name != null && name.trim().length() >= 2;
    }

    public static boolean isValidEmail(String email) {
        return email != null && EMAIL.matcher(email.trim()).matches();
    }

    /** At least 6 characters, with at least one letter and one digit. */
    public static boolean isValidPassword(String password) {
        if (password == null || password.length() < 6) {
            return false;
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (char c : password.toCharArray()) {
            if (Character.isLetter(c)) {
                hasLetter = true;
            } else if (Character.isDigit(c)) {
                hasDigit = true;
            }
        }
        return hasLetter && hasDigit;
    }

    public static boolean passwordsMatch(String password, String confirm) {
        return password != null && password.equals(confirm);
    }

    /** Empty is allowed (phone is optional). Otherwise 7 to 15 digits and only phone characters. */
    public static boolean isValidOptionalPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            return true;
        }
        String p = phone.trim();
        if (!PHONE_CHARS.matcher(p).matches()) {
            return false;
        }
        int digits = 0;
        for (char c : p.toCharArray()) {
            if (Character.isDigit(c)) {
                digits++;
            }
        }
        return digits >= 7 && digits <= 15;
    }
}
