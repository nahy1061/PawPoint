package com.example.pawpoint.util;

import com.example.pawpoint.data.Place;

/** Pure Java sync rules so they can be unit tested on the computer. */
public final class SyncPolicy {

    private SyncPolicy() {
    }

    /** Last write wins: a remote row replaces the local row only when it is strictly newer. */
    public static boolean remoteShouldOverwrite(long localUpdatedAt, long remoteUpdatedAt) {
        return remoteUpdatedAt > localUpdatedAt;
    }

    /**
     * A local row should be uploaded when it has no uploaded copy yet, or when it changed
     * after the remote copy (localUpdatedAt is newer).
     */
    public static boolean localShouldPush(boolean hasRemoteCopy, long localUpdatedAt,
                                          long remoteUpdatedAt) {
        return !hasRemoteCopy || localUpdatedAt > remoteUpdatedAt;
    }

    /** Only real, signed-in user places sync. Sample rows stay on the phone. */
    public static boolean canSyncPlace(String source, String ownerUid) {
        return Place.SOURCE_USER.equals(source) && ownerUid != null && !ownerUid.isEmpty();
    }
}
