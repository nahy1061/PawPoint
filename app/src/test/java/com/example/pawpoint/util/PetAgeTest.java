package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Calendar;

/** Unit tests for optional pet birth dates and age parts. */
public class PetAgeTest {

    private static long noon(int year, int month, int day) {
        Calendar c = Calendar.getInstance();
        c.set(year, month, day, 12, 0, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    @Test
    public void parsesStrictBirthDatesAndFormatsThemBack() {
        assertEquals("2024-06-15", PetAge.formatBirthDate(
                PetAge.parseBirthDate("2024-06-15")));
        assertEquals(-1, PetAge.parseBirthDate("2024-02-31"));
        assertEquals(-1, PetAge.parseBirthDate("15/06/2024"));
        assertEquals(-1, PetAge.parseBirthDate(""));
    }

    @Test
    public void agePartsHandleBirthdayPassedAndNotYetReached() {
        int[] passed = PetAge.ageParts("2024-06-15", noon(2026, Calendar.DECEMBER, 26));
        assertNotNull(passed);
        assertEquals(2, passed[0]);
        assertEquals(6, passed[1]);

        int[] notYet = PetAge.ageParts("2024-12-30", noon(2026, Calendar.DECEMBER, 26));
        assertNotNull(notYet);
        assertEquals(1, notYet[0]);
        assertEquals(11, notYet[1]);

        int[] newborn = PetAge.ageParts("2026-12-20", noon(2026, Calendar.DECEMBER, 26));
        assertNotNull(newborn);
        assertEquals(0, newborn[0]);
        assertEquals(0, newborn[1]);
    }

    @Test
    public void futureOrInvalidBirthDatesHaveNoAge() {
        assertNull(PetAge.ageParts("2027-01-01", noon(2026, Calendar.DECEMBER, 26)));
        assertNull(PetAge.ageParts("bad", noon(2026, Calendar.DECEMBER, 26)));
        assertNull(PetAge.ageParts("", noon(2026, Calendar.DECEMBER, 26)));
    }
}
