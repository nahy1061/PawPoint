package com.example.pawpoint;

import android.app.Application;

import com.example.pawpoint.data.local.AppPrefs;

/** Applies the saved theme (SharedPreferences) before the first screen is created. */
public class PawPointApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        new AppPrefs(this).applyTheme();
    }
}
