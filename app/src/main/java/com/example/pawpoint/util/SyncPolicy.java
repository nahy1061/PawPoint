package com.example.pawpoint.util;

import com.example.pawpoint.data.Place;

import java.util.Locale;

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

    /**
     * Key for the last Overpass fetch. Location searches round to 3 decimal places
     * (about 110 m) so tiny GPS jitter does not cause a new network request every time.
     * A browse-city search uses the city name; fallback uses the detected city centre.
     */
    public static String exploreCacheKey(String browseCity, String fallbackCity,
                                         boolean hasDeviceFix, double lat, double lng,
                                         int radiusKm) {
        int radius = PlaceArea.normalizeRadiusKm(radiusKm);
        String browse = browseCity == null ? "" : browseCity.trim();
        if (!browse.isEmpty()) {
            return "city|" + browse.toLowerCase(Locale.US) + "|" + radius;
        }
        if (hasDeviceFix) {
            return String.format(Locale.US, "gps|%.3f|%.3f|%d", lat, lng, radius);
        }
        String fallback = fallbackCity == null ? "" : fallbackCity.trim().toLowerCase(Locale.US);
        return "city|" + fallback + "|" + radius;
    }

    /**
     * Overpass cache rule: fetch again when the user asks, when the search key changed,
     * or when the saved result is older than maxAgeMs (24 hours).
     */
    public static boolean shouldRefreshOsm(String lastKey, long lastSyncAt, String key,
                                           long now, long maxAgeMs, boolean force) {
        if (force) {
            return true;
        }
        if (key == null || key.trim().isEmpty()) {
            return false;
        }
        if (lastKey == null || lastSyncAt <= 0 || !lastKey.trim().equalsIgnoreCase(key.trim())) {
            return true;
        }
        return now < lastSyncAt || now - lastSyncAt >= maxAgeMs;
    }
}
