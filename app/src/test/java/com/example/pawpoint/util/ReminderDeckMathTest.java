package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ReminderDeckMathTest {

    @Test
    public void peekFraction_isZeroForCurrentAndOneForNextPage() {
        assertEquals(0f, ReminderDeckMath.peekFraction(20, 20, 300), 0.0001f);
        assertEquals(1f, ReminderDeckMath.peekFraction(320, 20, 300), 0.0001f);
    }

    @Test
    public void peekFraction_interpolatesDuringSwipeAndClampsOtherPages() {
        assertEquals(0.5f, ReminderDeckMath.peekFraction(170, 20, 300), 0.0001f);
        assertEquals(0f, ReminderDeckMath.peekFraction(-130, 20, 300), 0.0001f);
        assertEquals(1f, ReminderDeckMath.peekFraction(620, 20, 300), 0.0001f);
        assertEquals(0f, ReminderDeckMath.peekFraction(20, 20, 0), 0.0001f);
    }

    @Test
    public void dotWindowStart_showsAllDotsWhenTotalFits() {
        assertEquals(0, ReminderDeckMath.dotWindowStart(2, 6, 6));
        assertEquals(0, ReminderDeckMath.dotWindowStart(2, 4, 6));
    }

    @Test
    public void dotWindowStart_keepsActiveDotNearTheMiddle() {
        assertEquals(0, ReminderDeckMath.dotWindowStart(0, 8, 6));
        assertEquals(1, ReminderDeckMath.dotWindowStart(4, 8, 6));
        assertEquals(2, ReminderDeckMath.dotWindowStart(7, 8, 6));
    }

    @Test
    public void dotWindowStart_handlesNoDots() {
        assertEquals(0, ReminderDeckMath.dotWindowStart(0, 0, 6));
        assertEquals(0, ReminderDeckMath.dotWindowStart(0, 4, 0));
    }
}
