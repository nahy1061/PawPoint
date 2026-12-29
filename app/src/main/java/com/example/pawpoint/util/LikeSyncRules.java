package com.example.pawpoint.util;

/**
 * Stage 9: pure rules for the like "set" transaction. The screen always shows
 * the state the user wants (desired); this class decides what Firestore must
 * do to make the server match that desire. It is kept free of Android and
 * Firebase types so JUnit can test it on the computer.
 */
public final class LikeSyncRules {

    /**
     * CREATE  - the like doc is missing, so write it and add one to likeCount.
     * DELETE  - the like doc exists, so remove it and subtract one from likeCount.
     * NOOP    - the server already matches the desire: write nothing at all.
     * REJECT  - the post is gone or hidden: fail the whole call.
     */
    public enum Action { CREATE, DELETE, NOOP, REJECT }

    private LikeSyncRules() {
    }

    /**
     * One pure question: given what the transaction just read, what should it
     * do? The security rules allow a like write only when likeCount changes by
     * exactly +1 or -1, which is why NOOP must not write anything - a same-value
     * update would be rejected by the rules.
     */
    public static Action nextAction(boolean postExists, boolean hidden,
                                    boolean likeExists, boolean desiredLiked) {
        if (!postExists || hidden) {
            return Action.REJECT;
        }
        if (likeExists == desiredLiked) {
            return Action.NOOP;
        }
        return desiredLiked ? Action.CREATE : Action.DELETE;
    }

    /** The likeCount the post should have after the action (never below 0). */
    public static int nextCount(int likeCount, Action action) {
        int count = Math.max(0, likeCount);
        if (action == Action.CREATE) {
            return count + 1;
        }
        if (action == Action.DELETE) {
            return Math.max(0, count - 1);
        }
        return count;
    }

    /**
     * True when the screen wants a like state the server does not have yet.
     * Used after a sync finishes: if the user tapped again while the request
     * was running, the app starts another sync instead of re-flipping the UI.
     */
    public static boolean needsResync(boolean desiredLiked, boolean serverLiked) {
        return desiredLiked != serverLiked;
    }
}
