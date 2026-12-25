package com.example.pawpoint.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Local unit tests for input validation (run with Run > Run 'ValidatorsTest'). */
public class ValidatorsTest {

    // ---- name
    @Test
    public void name_valid() {
        assertTrue(Validators.isValidName("Naheed"));
        assertTrue(Validators.isValidName("  Al  "));
    }

    @Test
    public void name_invalid() {
        assertFalse(Validators.isValidName(""));
        assertFalse(Validators.isValidName(" "));
        assertFalse(Validators.isValidName("A"));
        assertFalse(Validators.isValidName(null));
    }

    // ---- email
    @Test
    public void email_valid() {
        assertTrue(Validators.isValidEmail("demo@pawpoint.com"));
        assertTrue(Validators.isValidEmail("first.last+tag@mail.co.pk"));
    }

    @Test
    public void email_invalid() {
        assertFalse(Validators.isValidEmail(""));
        assertFalse(Validators.isValidEmail("demo"));
        assertFalse(Validators.isValidEmail("demo@"));
        assertFalse(Validators.isValidEmail("demo@pawpoint"));
        assertFalse(Validators.isValidEmail("@pawpoint.com"));
        assertFalse(Validators.isValidEmail(null));
    }

    // ---- password
    @Test
    public void password_valid() {
        assertTrue(Validators.isValidPassword("Demo@123"));
        assertTrue(Validators.isValidPassword("abc123"));
    }

    @Test
    public void password_invalid() {
        assertFalse(Validators.isValidPassword("abc12"));      // too short
        assertFalse(Validators.isValidPassword("abcdefgh"));   // no digit
        assertFalse(Validators.isValidPassword("12345678"));   // no letter
        assertFalse(Validators.isValidPassword(""));
        assertFalse(Validators.isValidPassword(null));
    }

    @Test
    public void passwords_match() {
        assertTrue(Validators.passwordsMatch("Demo@123", "Demo@123"));
        assertFalse(Validators.passwordsMatch("Demo@123", "demo@123"));
        assertFalse(Validators.passwordsMatch("Demo@123", null));
    }

    // ---- phone (optional)
    @Test
    public void phone_valid() {
        assertTrue(Validators.isValidOptionalPhone(""));
        assertTrue(Validators.isValidOptionalPhone(null));
        assertTrue(Validators.isValidOptionalPhone("0300-1234567"));
        assertTrue(Validators.isValidOptionalPhone("+92 51 1234567"));
    }

    @Test
    public void phone_invalid() {
        assertFalse(Validators.isValidOptionalPhone("12345"));            // too few digits
        assertFalse(Validators.isValidOptionalPhone("abcdefghij"));       // letters
        assertFalse(Validators.isValidOptionalPhone("1234567890123456")); // too many digits
    }
}
