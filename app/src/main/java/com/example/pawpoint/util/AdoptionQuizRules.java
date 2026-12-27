package com.example.pawpoint.util;

/**
 * Stage 7: scoring for the four-question adoption readiness check.
 * Every question has three options: best (2 points), some (1 point), not yet (0).
 * The result is supportive guidance, never a pass/fail verdict.
 */
public final class AdoptionQuizRules {

    public static final int QUESTION_COUNT = 4;
    public static final int OPTION_COUNT = 3;
    public static final int MIN_SCORE = 0;
    public static final int MAX_SCORE = 8;

    public static final int RESULT_READY = 0;
    public static final int RESULT_ALMOST_READY = 1;
    public static final int RESULT_PREPARE_FIRST = 2;
    public static final int RESULT_INVALID = -1;

    private static final int[][] OPTION_SCORES = {
            {2, 1, 0}, // budget
            {2, 1, 0}, // space
            {2, 1, 0}, // time
            {2, 1, 0}  // family support
    };

    private AdoptionQuizRules() {
    }

    public static int optionScore(int questionIndex, int optionIndex) {
        if (questionIndex < 0 || questionIndex >= QUESTION_COUNT
                || optionIndex < 0 || optionIndex >= OPTION_COUNT) {
            return -1;
        }
        return OPTION_SCORES[questionIndex][optionIndex];
    }

    /**
     * Sums four selected option indexes (0, 1 or 2).
     * Returns -1 when any answer is missing or outside the allowed range.
     */
    public static int score(int[] answers) {
        if (answers == null || answers.length < QUESTION_COUNT) {
            return -1;
        }
        int total = 0;
        for (int q = 0; q < QUESTION_COUNT; q++) {
            int answer = answers[q];
            if (answer < 0 || answer >= OPTION_COUNT) {
                return -1;
            }
            total += OPTION_SCORES[q][answer];
        }
        return total;
    }

    public static int resultForScore(int score) {
        if (score < MIN_SCORE || score > MAX_SCORE) {
            return RESULT_INVALID;
        }
        if (score >= 6) {
            return RESULT_READY;
        }
        if (score >= 3) {
            return RESULT_ALMOST_READY;
        }
        return RESULT_PREPARE_FIRST;
    }
}
