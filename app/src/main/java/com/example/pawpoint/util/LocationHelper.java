package com.example.pawpoint.util;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.ContextCompat;

import java.util.List;

/**
 * Stage 4-5: asks Android for one phone location and its accuracy. It only runs
 * after the user grants the location permission. When location is off or denied,
 * callers fall back to the detected city centre or ask the user to enable location.
 */
public final class LocationHelper {

    public interface Callback {
        /** @param accuracyMeters reported GPS accuracy in metres, or 0 when unknown */
        void onLocation(double lat, double lng, float accuracyMeters);

        /**
         * Optional fast preview from the best last-known location while a fresh fix is
         * still being requested. A final onLocation or onUnavailable callback follows.
         */
        default void onLocationPreview(double lat, double lng, float accuracyMeters) {
            // Callers that do not need an instant preview can ignore this.
        }

        void onUnavailable();
    }

    private static final long TIMEOUT_MS = 6000L;

    private LocationHelper() {
    }

    /** False for impossible coordinates and the useless (0,0) placeholder fix. */
    public static boolean isValidFix(double lat, double lng) {
        return lat >= -90 && lat <= 90
                && lng >= -180 && lng <= 180
                && (lat != 0 || lng != 0);
    }

    /** True when coarse or fine location permission is already granted. */
    public static boolean hasPermission(Context context) {
        if (context == null) {
            return false;
        }
        return ContextCompat.checkSelfPermission(context,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context,
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    /** True when the phone's main location switch (GPS/network) is on. */
    public static boolean isLocationEnabled(Context context) {
        if (context == null) {
            return false;
        }
        LocationManager lm = (LocationManager) context.getApplicationContext()
                .getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            return false;
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return lm.isLocationEnabled();
            }
            return lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
                    || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        } catch (SecurityException | IllegalArgumentException e) {
            return false;
        }
    }

    /** Best last known location (may be old), or null when none / no permission. */
    public static double[] getLastKnown(Context context) {
        if (!hasPermission(context) || !isLocationEnabled(context)) {
            return null;
        }
        LocationManager lm = (LocationManager) context.getApplicationContext()
                .getSystemService(Context.LOCATION_SERVICE);
        Location location = bestLastKnown(lm);
        return location == null ? null : new double[]{location.getLatitude(), location.getLongitude()};
    }

    /**
     * Requests one fresh fix and falls back to the best last known location if the phone
     * cannot answer within 6 seconds. A last-known preview is delivered first when one
     * exists so the UI can respond at once. The callback runs on the main thread.
     */
    public static void requestSingle(Context context, Callback callback) {
        if (callback == null) {
            return;
        }
        if (context == null || !hasPermission(context) || !isLocationEnabled(context)) {
            callback.onUnavailable();
            return;
        }
        LocationManager lm = (LocationManager) context.getApplicationContext()
                .getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            callback.onUnavailable();
            return;
        }

        Location fallback = bestLastKnown(lm);
        String provider = chooseProvider(lm);
        if (provider == null) {
            deliver(fallback, callback);
            return;
        }
        if (fallback != null) {
            callback.onLocationPreview(fallback.getLatitude(), fallback.getLongitude(),
                    fallback.getAccuracy());
        }
        new SingleRequest(lm, callback, fallback).start(provider);
    }

    private static void deliver(Location location, Callback callback) {
        if (location != null) {
            callback.onLocation(location.getLatitude(), location.getLongitude(),
                    location.getAccuracy());
        } else {
            callback.onUnavailable();
        }
    }

    private static Location bestLastKnown(LocationManager lm) {
        if (lm == null) {
            return null;
        }
        Location best = null;
        try {
            List<String> providers = lm.getProviders(true);
            for (String provider : providers) {
                try {
                    Location candidate = lm.getLastKnownLocation(provider);
                    if (candidate != null
                            && (best == null || candidate.getTime() > best.getTime())) {
                        best = candidate;
                    }
                } catch (SecurityException | IllegalArgumentException ignored) {
                    // This provider is not allowed with the current permission (for example
                    // approximate-only location cannot read GPS). Try the next provider.
                }
            }
        } catch (SecurityException | IllegalArgumentException e) {
            return best;
        }
        return best;
    }

    /**
     * Prefers the network provider because it usually answers faster and the accuracy
     * circle shows its uncertainty. GPS is the fallback when network location is off.
     */
    private static String chooseProvider(LocationManager lm) {
        if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            return LocationManager.NETWORK_PROVIDER;
        }
        if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            return LocationManager.GPS_PROVIDER;
        }
        return null;
    }

    /** Keeps one in-flight request safe from double callbacks and long waits. */
    private static final class SingleRequest {
        private final LocationManager lm;
        private final Callback callback;
        private final Location fallback;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final boolean[] done = {false};
        private LocationListener listener;
        private CancellationSignal cancel;

        SingleRequest(LocationManager lm, Callback callback, Location fallback) {
            this.lm = lm;
            this.callback = callback;
            this.fallback = fallback;
        }

        @SuppressLint("MissingPermission")
        void start(String provider) {
            handler.postDelayed(() -> finish(fallback), TIMEOUT_MS);
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cancel = new CancellationSignal();
                    lm.getCurrentLocation(provider, cancel, handler::post,
                            location -> finish(location != null ? location : fallback));
                } else {
                    listener = new LocationListener() {
                        @Override
                        public void onLocationChanged(Location location) {
                            finish(location);
                        }

                        @Override
                        public void onProviderDisabled(String disabledProvider) {
                            finish(fallback);
                        }

                        @Override
                        public void onProviderEnabled(String enabledProvider) {
                            // Not needed for a single location request.
                        }

                        @Override
                        public void onStatusChanged(String changedProvider, int status,
                                                    Bundle extras) {
                            // Not needed for a single location request.
                        }
                    };
                    lm.requestSingleUpdate(provider, listener, Looper.getMainLooper());
                }
            } catch (SecurityException | IllegalArgumentException e) {
                finish(fallback);
            }
        }

        private void finish(Location location) {
            if (done[0]) {
                return;
            }
            done[0] = true;
            handler.removeCallbacksAndMessages(null);
            if (cancel != null) {
                cancel.cancel();
            }
            if (listener != null) {
                try {
                    lm.removeUpdates(listener);
                } catch (Exception ignored) {
                    // Already removed or permission changed.
                }
            }
            deliver(location, callback);
        }
    }
}
