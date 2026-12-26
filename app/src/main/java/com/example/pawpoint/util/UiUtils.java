package com.example.pawpoint.util;

import android.app.Activity;
import android.content.Intent;
import android.provider.Settings;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.pawpoint.LoginActivity;
import com.example.pawpoint.R;
import com.example.pawpoint.data.repo.AuthRepository;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

/** Small helpers shared by all screens. */
public final class UiUtils {

    private UiUtils() {
    }

    /** Keeps the screen content out from under the status bar, navigation bar and keyboard. */
    public static void applyInsets(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return WindowInsetsCompat.CONSUMED;
        });
    }

    /** Sets the toolbar as the action bar and shows a back arrow that closes the screen. */
    public static void setupBackToolbar(AppCompatActivity activity, Toolbar toolbar, int titleRes) {
        activity.setSupportActionBar(toolbar);
        if (activity.getSupportActionBar() != null) {
            activity.getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            activity.getSupportActionBar().setTitle(titleRes);
        }
        toolbar.setNavigationOnClickListener(v -> activity.finish());
    }

    public static String text(TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    /** Password fields are not trimmed. */
    public static String rawText(TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString();
    }

    public static void toast(Activity activity, int resId) {
        Toast.makeText(activity, resId, Toast.LENGTH_SHORT).show();
    }

    /** Explains why location helps and offers the phone's Location settings screen. */
    public static void showLocationSettingsDialog(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.location_turn_on_title)
                .setMessage(R.string.location_turn_on_message)
                .setNegativeButton(R.string.location_not_now, null)
                .setPositiveButton(R.string.location_open_settings, (d, which) -> {
                    try {
                        activity.startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                    } catch (RuntimeException ignored) {
                        // Some phones hide the settings screen; the app still uses the chosen city.
                    }
                })
                .show();
    }

    /** Asks for confirmation, then clears the session and returns to the login screen. */
    public static void confirmLogout(Activity activity) {
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.logout_title)
                .setMessage(R.string.logout_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.logout, (d, which) -> {
                    // Sign out of Firebase Auth too, then clear the local session cache.
                    new AuthRepository(activity).signOut();
                    new SessionManager(activity).logout();
                    Intent i = new Intent(activity, LoginActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    activity.startActivity(i);
                })
                .show();
    }
}
