package com.example.pawpoint.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

import com.example.pawpoint.util.CityCoords;

/**
 * SharedPreferences (Stage 2): small user choices that are not rows in SQLite.
 * Stores: city, theme, onboarding done flag, the saved Explore filters and the
 * one-time location prompt flag.
 */
public class AppPrefs {

    private static final String PREFS = "pawpoint_prefs";
    private static final String KEY_CITY = "city";
    private static final String KEY_THEME = "theme";
    private static final String KEY_ONBOARDING_DONE = "onboarding_done";
    private static final String KEY_SAVED_FILTERS = "saved_filters";
    private static final String KEY_OSM_SYNC_CITY = "osm_sync_city";
    private static final String KEY_OSM_SYNC_AT = "osm_sync_at";
    private static final String KEY_LOCATION_PROMPT_DONE = "location_prompt_done";

    public static final String THEME_SYSTEM = "system";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";
    public static final String DEFAULT_CITY = "Rawalpindi";

    private final SharedPreferences prefs;

    public AppPrefs(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ------------------------------------------------------------------ city

    /** Always returns a city from the supported list; old gibberish falls back safely. */
    public String getCity() {
        String saved = prefs.getString(KEY_CITY, "");
        String city = CityCoords.normalize(saved);
        return city == null ? DEFAULT_CITY : city;
    }

    /** Only a supported city is stored; anything else is replaced by the default. */
    public void setCity(String city) {
        String safe = CityCoords.normalize(city);
        prefs.edit().putString(KEY_CITY, safe == null ? DEFAULT_CITY : safe).apply();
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

    /** City for the last successful Overpass fetch (so changing city fetches again). */
    public String getOsmSyncCity() {
        return prefs.getString(KEY_OSM_SYNC_CITY, "");
    }

    public long getOsmSyncAt() {
        return prefs.getLong(KEY_OSM_SYNC_AT, 0L);
    }

    public void setOsmSync(String city, long timestamp) {
        prefs.edit()
                .putString(KEY_OSM_SYNC_CITY, city == null ? "" : city.trim())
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
}
