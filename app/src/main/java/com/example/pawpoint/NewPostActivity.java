package com.example.pawpoint;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.Toolbar;

import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.data.repo.CommunityRepository;
import com.example.pawpoint.model.Post;
import com.example.pawpoint.util.CityCoords;
import com.example.pawpoint.util.CommunityFormat;
import com.example.pawpoint.util.CommunityRules;
import com.example.pawpoint.util.NetworkUtils;
import com.example.pawpoint.util.UiUtils;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

/** Stage 8: text-only community post composer, also reused to edit an own post. */
public class NewPostActivity extends AppCompatActivity {

    private static final String EXTRA_POST_ID = "extra_edit_post_id";
    private static final String EXTRA_CATEGORY = "extra_new_post_category";
    private static final String EXTRA_PET = "extra_new_post_pet";
    private static final String EXTRA_CITY = "extra_new_post_city";
    private static final String EXTRA_TEXT = "extra_new_post_text";
    private static final String STATE_CATEGORY = "state_new_category";
    private static final String STATE_PET = "state_new_pet";
    private static final String STATE_CITY = "state_new_city";
    private static final String STATE_TEXT = "state_new_text";

    private Spinner spinnerCategory;
    private Spinner spinnerPet;
    private Spinner spinnerCity;
    private TextInputLayout tilText;
    private TextInputEditText etText;
    private TextView tvError;
    private AppCompatButton btnPublish;

    private final List<String> cityValues = new ArrayList<>();
    private boolean saving;
    private boolean editMode;
    private String editPostId = "";

    public static Intent intentFor(Context context, String city) {
        Intent intent = new Intent(context, NewPostActivity.class);
        intent.putExtra(EXTRA_CITY, city);
        return intent;
    }

    public static Intent intentForEdit(Context context, Post post) {
        Intent intent = new Intent(context, NewPostActivity.class);
        if (post == null) {
            return intent;
        }
        intent.putExtra(EXTRA_POST_ID, post.getId());
        intent.putExtra(EXTRA_CATEGORY, post.getCategory());
        intent.putExtra(EXTRA_PET, post.getPetType());
        intent.putExtra(EXTRA_CITY, post.getCity());
        intent.putExtra(EXTRA_TEXT, post.getText());
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_new_post);
        UiUtils.applyInsets(findViewById(R.id.root));
        Intent launchIntent = getIntent();
        editPostId = launchIntent == null || launchIntent.getStringExtra(EXTRA_POST_ID) == null
                ? "" : launchIntent.getStringExtra(EXTRA_POST_ID).trim();
        editMode = !editPostId.isEmpty();
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar),
                editMode ? R.string.edit_post_title : R.string.new_post_title);

        spinnerCategory = findViewById(R.id.spinner_new_category);
        spinnerPet = findViewById(R.id.spinner_new_pet);
        spinnerCity = findViewById(R.id.spinner_new_city);
        tilText = findViewById(R.id.til_new_post_text);
        etText = findViewById(R.id.et_new_post_text);
        tvError = findViewById(R.id.tv_new_post_error);
        btnPublish = findViewById(R.id.btn_publish_post);

        setupSpinners();
        if (savedInstanceState != null) {
            spinnerCategory.setSelection(clamp(savedInstanceState.getInt(STATE_CATEGORY, 0),
                    0, CommunityRules.CATEGORIES.length - 1));
            spinnerPet.setSelection(clamp(savedInstanceState.getInt(STATE_PET, 0),
                    0, CommunityRules.PET_TYPES.length - 1));
            spinnerCity.setSelection(clamp(savedInstanceState.getInt(STATE_CITY, 0),
                    0, cityValues.size()));
            etText.setText(savedInstanceState.getString(STATE_TEXT, ""));
        } else if (editMode) {
            spinnerCategory.setSelection(indexOf(CommunityRules.CATEGORIES,
                    launchIntent.getStringExtra(EXTRA_CATEGORY)));
            spinnerPet.setSelection(indexOf(CommunityRules.PET_TYPES,
                    launchIntent.getStringExtra(EXTRA_PET)));
            spinnerCity.setSelection(initialCityPosition());
            etText.setText(launchIntent.getStringExtra(EXTRA_TEXT));
        } else {
            spinnerCity.setSelection(initialCityPosition());
        }

        btnPublish.setText(editMode ? R.string.edit_post_save : R.string.new_post_publish);
        btnPublish.setOnClickListener(v -> publish());
    }

    private int indexOf(String[] values, String wanted) {
        if (wanted != null) {
            for (int i = 0; i < values.length; i++) {
                if (values[i].equalsIgnoreCase(wanted.trim())) {
                    return i;
                }
            }
        }
        return 0;
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private void setupSpinners() {
        List<String> categoryLabels = new ArrayList<>();
        for (String category : CommunityRules.CATEGORIES) {
            categoryLabels.add(getString(CommunityFormat.categoryLabelRes(category)));
        }
        ArrayAdapter<String> categoryAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, categoryLabels);
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCategory.setAdapter(categoryAdapter);

        List<String> petLabels = new ArrayList<>();
        for (String petType : CommunityRules.PET_TYPES) {
            petLabels.add(getString(CommunityFormat.petLabelRes(petType)));
        }
        ArrayAdapter<String> petAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, petLabels);
        petAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerPet.setAdapter(petAdapter);

        cityValues.clear();
        cityValues.addAll(CityCoords.supportedCities());
        List<String> cityLabels = new ArrayList<>();
        cityLabels.add(getString(R.string.new_post_choose_city));
        cityLabels.addAll(cityValues);
        ArrayAdapter<String> cityAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, cityLabels);
        cityAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCity.setAdapter(cityAdapter);
    }

    private int initialCityPosition() {
        String raw = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_CITY);
        String city = CityCoords.normalize(raw);
        if (city == null) {
            city = CityCoords.normalize(new AppPrefs(this).getDetectedCity());
        }
        if (city == null) {
            return 0;
        }
        int index = cityValues.indexOf(city);
        return index >= 0 ? index + 1 : 0;
    }

    private String selectedCity() {
        int position = spinnerCity.getSelectedItemPosition();
        if (position <= 0 || position - 1 >= cityValues.size()) {
            return "";
        }
        return cityValues.get(position - 1);
    }

    private String selectedValue(String[] values, Spinner spinner) {
        int position = spinner.getSelectedItemPosition();
        if (position < 0 || position >= values.length) {
            return "";
        }
        return values[position];
    }

    private void publish() {
        if (saving) {
            return;
        }
        tilText.setError(null);
        tvError.setVisibility(View.GONE);

        String category = selectedValue(CommunityRules.CATEGORIES, spinnerCategory);
        String petType = selectedValue(CommunityRules.PET_TYPES, spinnerPet);
        String city = selectedCity();
        String text = UiUtils.text(etText).trim();

        boolean valid = true;
        if (!CommunityRules.isValidCategory(category)) {
            showError(getString(R.string.new_post_error_category));
            valid = false;
        }
        if (!CommunityRules.isValidPetType(petType)) {
            showError(getString(R.string.new_post_error_pet));
            valid = false;
        }
        if (city.isEmpty()) {
            showError(getString(R.string.new_post_error_city));
            valid = false;
        }
        if (!CommunityRules.isValidPostText(text)) {
            tilText.setError(getString(R.string.new_post_error_text));
            valid = false;
        }
        if (!valid) {
            return;
        }
        if (!NetworkUtils.isOnline(this)) {
            showError(getString(R.string.error_offline_write));
            return;
        }

        setSaving(true);
        CommunityRepository.ActionCallback callback = new CommunityRepository.ActionCallback() {
            @Override
            public void onSuccess() {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setSaving(false);
                UiUtils.toast(NewPostActivity.this, editMode
                        ? R.string.edit_post_saved : R.string.new_post_published);
                setResult(RESULT_OK);
                finish();
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setSaving(false);
                showError(message);
            }
        };
        if (editMode) {
            CommunityRepository.updatePost(this, editPostId, category, petType, city, text,
                    callback);
        } else {
            CommunityRepository.createPost(this, category, petType, city, text, callback);
        }
    }

    private void showError(String message) {
        tvError.setText(message);
        tvError.setVisibility(View.VISIBLE);
    }

    private void setSaving(boolean busy) {
        saving = busy;
        btnPublish.setEnabled(!busy);
        btnPublish.setText(busy ? R.string.saving
                : (editMode ? R.string.edit_post_save : R.string.new_post_publish));
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_CATEGORY, spinnerCategory.getSelectedItemPosition());
        outState.putInt(STATE_PET, spinnerPet.getSelectedItemPosition());
        outState.putInt(STATE_CITY, spinnerCity.getSelectedItemPosition());
        outState.putString(STATE_TEXT, UiUtils.text(etText));
    }
}
