package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Unit tests for the supportive four-question adoption readiness check. */
public class AdoptionQuizRulesTest {

    @Test
    public void allBestAnswersScoreEightAndLookReady() {
        int score = AdoptionQuizRules.score(new int[]{0, 0, 0, 0});
        assertEquals(8, score);
        assertEquals(AdoptionQuizRules.RESULT_READY, AdoptionQuizRules.resultForScore(score));
    }

    @Test
    public void allMiddleAnswersScoreFourAndAreAlmostReady() {
        int score = AdoptionQuizRules.score(new int[]{1, 1, 1, 1});
        assertEquals(4, score);
        assertEquals(AdoptionQuizRules.RESULT_ALMOST_READY,
                AdoptionQuizRules.resultForScore(score));
    }

    @Test
    public void allLowestAnswersScoreZeroAndSuggestPreparingFirst() {
        int score = AdoptionQuizRules.score(new int[]{2, 2, 2, 2});
        assertEquals(0, score);
        assertEquals(AdoptionQuizRules.RESULT_PREPARE_FIRST,
                AdoptionQuizRules.resultForScore(score));
    }

    @Test
    public void scoreBoundariesMatchSupportiveBands() {
        assertEquals(0, AdoptionQuizRules.score(new int[]{2, 2, 2, 2}));
        assertEquals(3, AdoptionQuizRules.score(new int[]{1, 1, 1, 2}));
        assertEquals(6, AdoptionQuizRules.score(new int[]{0, 0, 0, 2}));
        assertEquals(8, AdoptionQuizRules.score(new int[]{0, 0, 0, 0}));

        assertEquals(AdoptionQuizRules.RESULT_PREPARE_FIRST,
                AdoptionQuizRules.resultForScore(2));
        assertEquals(AdoptionQuizRules.RESULT_ALMOST_READY,
                AdoptionQuizRules.resultForScore(3));
        assertEquals(AdoptionQuizRules.RESULT_ALMOST_READY,
                AdoptionQuizRules.resultForScore(5));
        assertEquals(AdoptionQuizRules.RESULT_READY,
                AdoptionQuizRules.resultForScore(6));
    }

    @Test
    public void missingOrInvalidAnswersAreRejected() {
        assertEquals(-1, AdoptionQuizRules.score(null));
        assertEquals(-1, AdoptionQuizRules.score(new int[]{0, 1, 2}));
        assertEquals(-1, AdoptionQuizRules.score(new int[]{0, -1, 2, 1}));
        assertEquals(-1, AdoptionQuizRules.score(new int[]{0, 1, 3, 2}));
    }

    @Test
    public void outOfRangeScoresAndOptionsAreRejected() {
        assertEquals(AdoptionQuizRules.RESULT_INVALID,
                AdoptionQuizRules.resultForScore(-1));
        assertEquals(AdoptionQuizRules.RESULT_INVALID,
                AdoptionQuizRules.resultForScore(9));

        assertEquals(2, AdoptionQuizRules.optionScore(0, 0));
        assertEquals(1, AdoptionQuizRules.optionScore(3, 1));
        assertEquals(0, AdoptionQuizRules.optionScore(2, 2));
        assertEquals(-1, AdoptionQuizRules.optionScore(-1, 0));
        assertEquals(-1, AdoptionQuizRules.optionScore(4, 0));
        assertEquals(-1, AdoptionQuizRules.optionScore(0, 3));
    }
}
