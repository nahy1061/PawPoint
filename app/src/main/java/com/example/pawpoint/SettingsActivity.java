package com.example.pawpoint;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.util.UiUtils;

import java.util.Collections;

/** Settings (Stages 2-5): read-only detected city and theme saved in SharedPreferences. */
public class SettingsActivity extends AppCompatActivity {

    private AppPrefs prefs;
    private Spinner spinnerCity;
    private RadioGroup rgTheme;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_settings);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar), R.string.title_settings);

        prefs = new AppPrefs(this);
        spinnerCity = findViewById(R.id.spinner_city);
        rgTheme = findViewById(R.id.rg_theme);
        // Stage 5: the city is detected from the phone fix and cannot be changed here.
        spinnerCity.setEnabled(false);
        spinnerCity.setClickable(false);
        spinnerCity.setFocusable(false);
        showDetectedCity();

        showSavedTheme(prefs.getTheme());
        findViewById(R.id.btn_save_settings).setOnClickListener(v -> saveSettings());
    }

    @Override
    protected void onResume() {
        super.onResume();
        // A location fix in Explore may have detected the city while Settings was open.
        showDetectedCity();
    }

    /** Shows the one detected city greyed out, or a clear waiting state before detection. */
    private void showDetectedCity() {
        String city = prefs.getDetectedCity();
        String shown = city == null
                ? getString(R.string.settings_city_pending_value)
                : city;
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, Collections.singletonList(shown));
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCity.setAdapter(adapter);
        spinnerCity.setSelection(0, false);
        spinnerCity.setAlpha(city == null ? 0.55f : 0.7f);
    }

    private void showSavedTheme(String theme) {
        int id = R.id.rb_theme_system;
        if (AppPrefs.THEME_LIGHT.equals(theme)) {
            id = R.id.rb_theme_light;
        } else if (AppPrefs.THEME_DARK.equals(theme)) {
            id = R.id.rb_theme_dark;
        }
        rgTheme.check(id);
    }

    private String selectedTheme() {
        int id = rgTheme.getCheckedRadioButtonId();
        if (id == R.id.rb_theme_light) {
            return AppPrefs.THEME_LIGHT;
        }
        if (id == R.id.rb_theme_dark) {
            return AppPrefs.THEME_DARK;
        }
        return AppPrefs.THEME_SYSTEM;
    }

    private void saveSettings() {
        // The city is not saved here: it only changes when a phone fix detects it.
        prefs.setTheme(selectedTheme());
        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show();
    }
}
