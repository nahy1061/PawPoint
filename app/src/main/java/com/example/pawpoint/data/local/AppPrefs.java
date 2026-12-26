package com.example.pawpoint.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

import com.example.pawpoint.util.CityCoords;
import com.example.pawpoint.util.PlaceArea;

/**
 * SharedPreferences (Stage 2): small user choices that are not rows in SQLite.
 * Stage 5: the city is detected from the phone location and kept read-only; the
 * Explore radius is saved here too.
 */
public class AppPrefs {

    private static final String PREFS = "pawpoint_prefs";
    private static final String KEY_DETECTED_CITY = "detected_city";
    private static final String KEY_RADIUS_KM = "search_radius_km";
    private static final String KEY_THEME = "theme";
    private static final String KEY_ONBOARDING_DONE = "onboarding_done";
    private static final String KEY_SAVED_FILTERS = "saved_filters";
    private static final String KEY_OSM_SYNC_KEY = "osm_sync_key";
    private static final String KEY_OSM_SYNC_AT = "osm_sync_at";
    private static final String KEY_LOCATION_PROMPT_DONE = "location_prompt_done";

    public static final String THEME_SYSTEM = "system";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";

    private final SharedPreferences prefs;

    public AppPrefs(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ---------------------------------------------------------- detected city

    /**
     * The supported city nearest the latest phone fix, or null until the phone has
     * given a location. Settings cannot change it; only a fresh fix updates it.
     */
    public String getDetectedCity() {
        String saved = prefs.getString(KEY_DETECTED_CITY, "");
        return CityCoords.normalize(saved);
    }

    /** Used only by location handlers, never by a manual Settings dropdown. */
    public void setDetectedCity(String city) {
        String safe = CityCoords.normalize(city);
        if (safe == null) {
            prefs.edit().remove(KEY_DETECTED_CITY).apply();
        } else {
            prefs.edit().putString(KEY_DETECTED_CITY, safe).apply();
        }
    }

    /** Detects the nearest supported city for a fix and saves it. Returns null if invalid. */
    public String detectCityFromLocation(double lat, double lng) {
        String city = CityCoords.detectCity(lat, lng);
        if (city != null) {
            setDetectedCity(city);
        }
        return city;
    }

    // ------------------------------------------------------- Explore search

    /** Saved Explore radius: 5, 10, 15, 20, 25 or 30 km (default 10 km). */
    public int getRadiusKm() {
        return PlaceArea.normalizeRadiusKm(
                prefs.getInt(KEY_RADIUS_KM, PlaceArea.DEFAULT_RADIUS_KM));
    }

    public void setRadiusKm(int radiusKm) {
        prefs.edit().putInt(KEY_RADIUS_KM,
                PlaceArea.normalizeRadiusKm(radiusKm)).apply();
    }

    // ----------------------------------------------------------------- theme

    public String getTheme() {
        return prefs.getString(KEY_THEME, THEME_SYSTEM);
    }

    /** Saves the choice and applies it to every screen immediately. */
    public void setTheme(String theme) {
        prefs.edit().putString(KEY_THEME, theme).apply();
        applyTheme();
    }

    /** Called at app start and when the user changes the theme. */
    public void applyTheme() {
        AppCompatDelegate.setDefaultNightMode(nightModeFor(getTheme()));
    }

    /** Pure mapping from a saved theme name to AppCompatDelegate night mode. */
    public static int nightModeFor(String theme) {
        if (THEME_LIGHT.equals(theme)) {
            return AppCompatDelegate.MODE_NIGHT_NO;
        }
        if (THEME_DARK.equals(theme)) {
            return AppCompatDelegate.MODE_NIGHT_YES;
        }
        return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
    }

    // ------------------------------------------------------ onboarding/filters

    public boolean isOnboardingDone() {
        return prefs.getBoolean(KEY_ONBOARDING_DONE, false);
    }

    public void setOnboardingDone(boolean done) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply();
    }

    /** Saved Explore sort/filter choice, for example "name" or "rating". */
    public String getSavedFilters() {
        return prefs.getString(KEY_SAVED_FILTERS, "");
    }

    public void setSavedFilters(String value) {
        prefs.edit().putString(KEY_SAVED_FILTERS, value == null ? "" : value).apply();
    }

    // ------------------------------------------------------- Overpass cache state

    /** Search key (city or GPS + radius) for the last successful Overpass fetch. */
    public String getOsmSyncKey() {
        return prefs.getString(KEY_OSM_SYNC_KEY, "");
    }

    public long getOsmSyncAt() {
        return prefs.getLong(KEY_OSM_SYNC_AT, 0L);
    }

    public void setOsmSync(String key, long timestamp) {
        prefs.edit()
                .putString(KEY_OSM_SYNC_KEY, key == null ? "" : key.trim())
                .putLong(KEY_OSM_SYNC_AT, timestamp)
                .apply();
    }

    // ------------------------------------------------------- location prompt

    /** True after the one-time post-login location prompt has been shown. */
    public boolean isLocationPromptDone() {
        return prefs.getBoolean(KEY_LOCATION_PROMPT_DONE, false);
    }

    public void setLocationPromptDone(boolean done) {
        prefs.edit().putBoolean(KEY_LOCATION_PROMPT_DONE, done).apply();
    }

    // ------------------------------------------------------ pet spending

    /** Monthly spending budget for one pet in PKR; 0 means no budget is set. */
    public double getMonthlyBudget(String uid, long petId) {
        String key = budgetKey(uid, petId);
        try {
            double value = Double.parseDouble(prefs.getString(key, "0"));
            return Double.isFinite(value) && value > 0 ? value : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public void setMonthlyBudget(String uid, long petId, double budget) {
        String key = budgetKey(uid, petId);
        if (!Double.isFinite(budget) || budget <= 0) {
            prefs.edit().remove(key).apply();
        } else {
            prefs.edit().putString(key, String.valueOf(budget)).apply();
        }
    }

    private static String budgetKey(String uid, long petId) {
        String safeUid = uid == null ? "local" : uid.replaceAll("[^A-Za-z0-9_-]", "_");
        return "pet_budget_" + safeUid + "_" + petId;
    }
}
