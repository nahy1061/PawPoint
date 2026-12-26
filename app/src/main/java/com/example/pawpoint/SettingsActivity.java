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
import com.example.pawpoint.util.CityCoords;
import com.example.pawpoint.util.UiUtils;

import java.util.List;

/** Settings (Stages 2-4): city from a fixed list and theme, saved with SharedPreferences. */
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

        List<String> cities = CityCoords.supportedCities();
        ArrayAdapter<String> cityAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, cities);
        cityAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCity.setAdapter(cityAdapter);
        int selected = cities.indexOf(prefs.getCity());
        spinnerCity.setSelection(selected < 0 ? 0 : selected);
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
        Object selected = spinnerCity.getSelectedItem();
        String city = CityCoords.normalize(selected == null ? null : selected.toString());
        if (city == null) {
            Toast.makeText(this, R.string.error_city, Toast.LENGTH_SHORT).show();
            return;
        }

        prefs.setCity(city);
        prefs.setTheme(selectedTheme());
        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show();
    }
}
