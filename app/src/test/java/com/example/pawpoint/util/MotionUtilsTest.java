package com.example.pawpoint.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Stage 9: motion gating rule. The phone's animator duration scale decides
 * whether the heart pop and button squish run; 0 means animations are off.
 */
public class MotionUtilsTest {

    @Test
    public void animationsRunWhenScaleIsAboveZero() {
        assertTrue(MotionUtils.animationsEnabled(1f));
        assertTrue(MotionUtils.animationsEnabled(0.5f));
        assertTrue(MotionUtils.animationsEnabled(10f));
    }

    @Test
    public void animationsStopWhenScaleIsZeroOrNegative() {
        assertFalse(MotionUtils.animationsEnabled(0f));
        assertFalse(MotionUtils.animationsEnabled(-1f));
    }
}
