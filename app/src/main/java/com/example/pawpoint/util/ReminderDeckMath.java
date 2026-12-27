package com.example.pawpoint.util;

/** Small calculations for Home's peeking reminder deck and page dots. */
public final class ReminderDeckMath {

    private ReminderDeckMath() {
    }

    /**
     * 0 for the active page, 1 for the next page's peek position. Other pages clamp
     * to those values so they do not shrink or fade further.
     */
    public static float peekFraction(int pageLeft, int paddingLeft, int pageWidth) {
        if (pageWidth <= 0) {
            return 0f;
        }
        float distance = (pageLeft - paddingLeft) / (float) pageWidth;
        return Math.max(0f, Math.min(1f, distance));
    }

    /** First dot to show in a window of at most maxDots, keeping the active dot near the middle. */
    public static int dotWindowStart(int current, int total, int maxDots) {
        int visible = Math.min(total, maxDots);
        if (visible <= 0 || total <= visible) {
            return 0;
        }
        int maxStart = total - visible;
        int wantedStart = current - visible / 2;
        return Math.max(0, Math.min(wantedStart, maxStart));
    }
}
