package com.example.pawpoint;

import android.os.Bundle;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.util.UiUtils;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Settings (Stage 2): city and theme, saved with SharedPreferences. */
public class SettingsActivity extends AppCompatActivity {

    private AppPrefs prefs;
    private TextInputLayout tilCity;
    private TextInputEditText etCity;
    private RadioGroup rgTheme;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_settings);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar), R.string.title_settings);

        prefs = new AppPrefs(this);
        tilCity = findViewById(R.id.til_city);
        etCity = findViewById(R.id.et_city);
        rgTheme = findViewById(R.id.rg_theme);

        etCity.setText(prefs.getCity());
        showSavedTheme(prefs.getTheme());

        findViewById(R.id.btn_save_settings).setOnClickListener(v -> saveSettings());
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
        tilCity.setError(null);
        String city = UiUtils.text(etCity);
        if (city.length() < 2) {
            tilCity.setError(getString(R.string.error_city));
            return;
        }

        prefs.setCity(city);
        prefs.setTheme(selectedTheme());
        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show();
    }
}
