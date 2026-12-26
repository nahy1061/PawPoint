package com.example.pawpoint;

import android.app.Application;
import android.preference.PreferenceManager;

import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.notify.NotificationHelper;
import com.example.pawpoint.util.OverpassQuery;

import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;

import java.io.File;

/** Applies the saved theme before the first screen and prepares the free OpenStreetMap map. */
public class PawPointApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        new AppPrefs(this).applyTheme();
        NotificationHelper.createChannel(this);
        initOsmdroid();
    }

    /**
     * OpenStreetMap usage policy: identify the app with a clear User-Agent, keep a local
     * tile cache, and never download bulk tiles. The cache lives in app-specific storage,
     * so no storage permission is needed.
     */
    private void initOsmdroid() {
        IConfigurationProvider config = Configuration.getInstance();
        config.load(this, PreferenceManager.getDefaultSharedPreferences(this));
        config.setUserAgentValue(OverpassQuery.USER_AGENT);

        File base = getExternalFilesDir(null);
        if (base == null) {
            base = getFilesDir();
        }
        File root = new File(base, "osmdroid");
        config.setOsmdroidBasePath(root);
        config.setOsmdroidTileCache(new File(root, "tiles"));
        config.setTileFileSystemCacheMaxBytes(100L * 1024L * 1024L);
        config.setTileFileSystemCacheTrimBytes(80L * 1024L * 1024L);
    }
}
