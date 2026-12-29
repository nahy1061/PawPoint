package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.pawpoint.util.LikeSyncRules.Action;

import org.junit.Test;

/**
 * Stage 9: the like transaction is a pure decision (what did the read show,
 * what does the user want) plus a count. These tests cover that decision
 * without a phone or a Firestore project.
 */
public class LikeSyncRulesTest {

    // ---------------------------------------------------------- nextAction

    @Test
    public void missingLikeAndDesireIsLikeCreates() {
        assertEquals(Action.CREATE, LikeSyncRules.nextAction(true, false, false, true));
    }

    @Test
    public void existingLikeAndDesireIsUnlikeDeletes() {
        assertEquals(Action.DELETE, LikeSyncRules.nextAction(true, false, true, false));
    }

    @Test
    public void serverAlreadyMatchesDesireDoesNothing() {
        // Tapped like twice quickly: the second call must not write again,
        // because the security rules only allow a likeCount change of +1/-1.
        assertEquals(Action.NOOP, LikeSyncRules.nextAction(true, false, true, true));
        assertEquals(Action.NOOP, LikeSyncRules.nextAction(true, false, false, false));
    }

    @Test
    public void missingOrHiddenPostIsRejected() {
        assertEquals(Action.REJECT, LikeSyncRules.nextAction(false, false, false, true));
        assertEquals(Action.REJECT, LikeSyncRules.nextAction(true, true, false, true));
    }

    // ----------------------------------------------------------- nextCount

    @Test
    public void countGoesUpOnCreateAndDownOnDelete() {
        assertEquals(6, LikeSyncRules.nextCount(5, Action.CREATE));
        assertEquals(4, LikeSyncRules.nextCount(5, Action.DELETE));
    }

    @Test
    public void countNeverGoesBelowZero() {
        assertEquals(0, LikeSyncRules.nextCount(0, Action.DELETE));
        assertEquals(0, LikeSyncRules.nextCount(-3, Action.NOOP));
    }

    @Test
    public void noopKeepsTheCountItRead() {
        assertEquals(7, LikeSyncRules.nextCount(7, Action.NOOP));
        assertEquals(7, LikeSyncRules.nextCount(7, Action.REJECT));
    }

    // ---------------------------------------------------------- needsResync

    @Test
    public void resyncOnlyWhenScreenAndServerDisagree() {
        assertTrue(LikeSyncRules.needsResync(true, false));
        assertTrue(LikeSyncRules.needsResync(false, true));
        assertFalse(LikeSyncRules.needsResync(true, true));
        assertFalse(LikeSyncRules.needsResync(false, false));
    }
}
