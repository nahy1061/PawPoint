package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.pawpoint.R;
import com.example.pawpoint.data.Place;

import org.junit.Test;

public class SyncPolicyTest {

    @Test
    public void remoteReplacesLocalOnlyWhenNewer() {
        assertTrue(SyncPolicy.remoteShouldOverwrite(100, 200));
        assertFalse(SyncPolicy.remoteShouldOverwrite(200, 200));
        assertFalse(SyncPolicy.remoteShouldOverwrite(300, 200));
    }

    @Test
    public void newLocalRowIsAlwaysPushed() {
        assertTrue(SyncPolicy.localShouldPush(false, 0, -1));
        assertTrue(SyncPolicy.localShouldPush(false, 100, 500));
    }

    @Test
    public void existingRowIsPushedOnlyWhenLocalEditIsNewer() {
        assertTrue(SyncPolicy.localShouldPush(true, 300, 200));
        assertFalse(SyncPolicy.localShouldPush(true, 200, 200));
        assertFalse(SyncPolicy.localShouldPush(true, 100, 200));
    }

    @Test
    public void sampleRowsAndRowsWithoutOwnerDoNotSync() {
        assertTrue(SyncPolicy.canSyncPlace(Place.SOURCE_USER, "uid-1"));
        assertFalse(SyncPolicy.canSyncPlace(Place.SOURCE_SAMPLE, "uid-1"));
        assertFalse(SyncPolicy.canSyncPlace(Place.SOURCE_USER, null));
        assertFalse(SyncPolicy.canSyncPlace(Place.SOURCE_USER, ""));
    }

    @Test
    public void authErrorCodesMapToReadableStrings() {
        assertEquals(R.string.error_email, AuthErrorMapper.resForCode("ERROR_INVALID_EMAIL"));
        assertEquals(R.string.error_invalid_credentials, AuthErrorMapper.resForCode("ERROR_WRONG_PASSWORD"));
        assertEquals(R.string.error_email_taken, AuthErrorMapper.resForCode("ERROR_EMAIL_ALREADY_IN_USE"));
        assertEquals(R.string.error_password_rule, AuthErrorMapper.resForCode("ERROR_WEAK_PASSWORD"));
        assertEquals(R.string.error_network, AuthErrorMapper.resForCode("ERROR_NETWORK_REQUEST_FAILED"));
        assertEquals(R.string.error_auth_provider_disabled, AuthErrorMapper.resForCode("ERROR_OPERATION_NOT_ALLOWED"));
        assertEquals(R.string.error_auth_generic, AuthErrorMapper.resForCode("SOMETHING_NEW"));
        assertEquals(R.string.error_google_email_exists,
                AuthErrorMapper.resForCode("ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL"));
        assertEquals(R.string.error_auth_generic, AuthErrorMapper.resForCode(null));
    }

    @Test
    public void resetErrorCodePointsAtEmailFieldForUnknownUser() {
        assertEquals(R.string.error_email_not_found, AuthErrorMapper.resetResForCode("ERROR_USER_NOT_FOUND"));
        assertEquals(R.string.error_network, AuthErrorMapper.resetResForCode("ERROR_NETWORK_REQUEST_FAILED"));
    }

    @Test
    public void osmCacheRefreshesOnForceMissingOrNewCity() {
        long now = 1_000_000_000_000L;
        long day = 24L * 60 * 60 * 1000;

        assertTrue(SyncPolicy.shouldRefreshOsm("Rawalpindi", now - 1000, "Rawalpindi", now, day, true));
        assertFalse(SyncPolicy.shouldRefreshOsm("Rawalpindi", now - 1000, "Rawalpindi", now, day, false));
        assertTrue(SyncPolicy.shouldRefreshOsm("", 0, "Rawalpindi", now, day, false));
        assertTrue(SyncPolicy.shouldRefreshOsm(null, 0, "Rawalpindi", now, day, false));
        assertTrue(SyncPolicy.shouldRefreshOsm("Rawalpindi", 0, "Rawalpindi", now, day, false));
        assertTrue(SyncPolicy.shouldRefreshOsm("Lahore", now - 1000, "Rawalpindi", now, day, false));
        assertFalse(SyncPolicy.shouldRefreshOsm("  rawalpindi ", now - 1000, "RAWALPINDI", now, day, false));
        assertFalse(SyncPolicy.shouldRefreshOsm("Rawalpindi", now - 1000, "", now, day, false));
    }

    @Test
    public void osmCacheExpiresAfterMaxAgeAndHandlesClockGoingBack() {
        long now = 1_000_000_000_000L;
        long day = 24L * 60 * 60 * 1000;

        assertFalse(SyncPolicy.shouldRefreshOsm("Lahore", now - day + 1, "Lahore", now, day, false));
        assertTrue(SyncPolicy.shouldRefreshOsm("Lahore", now - day, "Lahore", now, day, false));
        assertTrue(SyncPolicy.shouldRefreshOsm("Lahore", now - day - 1, "Lahore", now, day, false));
        assertTrue(SyncPolicy.shouldRefreshOsm("Lahore", now + 1000, "Lahore", now, day, false));
    }

    @Test
    public void onlyTheOwnerOfAUserPlaceCanEditOrDeleteIt() {
        Place p = new Place();
        p.setSource(Place.SOURCE_USER);
        p.setOwnerUid("uid-1");
        assertTrue(p.isOwnedBy("uid-1"));
        assertFalse(p.isOwnedBy("uid-2"));
        assertFalse(p.isOwnedBy(null));
        assertFalse(p.isOwnedBy(""));

        p.setSource(Place.SOURCE_SAMPLE);
        assertFalse(p.isOwnedBy("uid-1"));

        p.setSource(Place.SOURCE_USER);
        p.setOwnerUid(null);
        assertFalse(p.isOwnedBy("uid-1"));
    }
}
