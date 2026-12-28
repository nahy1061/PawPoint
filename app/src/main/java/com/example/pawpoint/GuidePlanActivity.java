package com.example.pawpoint;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;

import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.Place;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.data.repo.OverpassRepository;
import com.example.pawpoint.util.CityCoords;
import com.example.pawpoint.util.GeoUtils;
import com.example.pawpoint.util.GuideContent;
import com.example.pawpoint.util.GuidePlanRules;
import com.example.pawpoint.util.MoneyFormat;
import com.example.pawpoint.util.NetworkUtils;
import com.example.pawpoint.util.PlaceBadges;
import com.example.pawpoint.util.PlaceDetailsDialog;
import com.example.pawpoint.util.SyncPolicy;
import com.example.pawpoint.util.UiUtils;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Stage 7: rule-based pet plan.
 * Takes pet type, age, first-month budget and city, then shows a checklist,
 * a first-month estimate from the shared saved calculator amounts, and nearby places.
 * The plan itself works offline from saved data; nearby places can also be
 * refreshed from OpenStreetMap when the phone is online.
 */
public class GuidePlanActivity extends AppCompatActivity {

    private static final String EXTRA_PET_TYPE = "extra_pet_type";
    private static final long OSM_CACHE_MS = 24L * 60 * 60 * 1000;
    private static final int PLACE_LIMIT = 5;

    private static final String STATE_FORM_TYPE = "state_plan_form_type";
    private static final String STATE_FORM_CITY = "state_plan_form_city";
    private static final String STATE_AGE_TEXT = "state_plan_age_text";
    private static final String STATE_BUDGET_TEXT = "state_plan_budget_text";
    private static final String STATE_HAS_PLAN = "state_plan_has_plan";
    private static final String STATE_BUILT_TYPE = "state_plan_built_type";
    private static final String STATE_BUILT_AGE = "state_plan_built_age";
    private static final String STATE_BUILT_BUDGET = "state_plan_built_budget";
    private static final String STATE_BUILT_CITY = "state_plan_built_city";

    private DBHelper db;
    private AppPrefs prefs;

    private ScrollView planScroll;
    private Spinner spinnerType;
    private Spinner spinnerCity;
    private TextInputLayout tilAge;
    private TextInputLayout tilBudget;
    private TextInputEditText etAge;
    private TextInputEditText etBudget;
    private AppCompatButton btnRefresh;

    private View resultContainer;
    private TextView tvSummary;
    private TextView tvAgeBand;
    private TextView tvBudgetStatus;
    private TextView tvEstimateTotal;
    private TextView tvPlacesSub;
    private TextView tvPlacesStatus;
    private TextView tvPlacesEmpty;
    private LinearLayout breakdownContainer;
    private LinearLayout checklistContainer;
    private LinearLayout placesContainer;

    private boolean hasPlan;
    private String builtType = GuidePlanRules.PET_TYPES[0];
    private int builtAge;
    private double builtBudget;
    private String builtCity = "";
    private boolean fetching;

    public static Intent intentFor(Context context, String petType) {
        Intent intent = new Intent(context, GuidePlanActivity.class);
        intent.putExtra(EXTRA_PET_TYPE, GuidePlanRules.normalizeType(petType));
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_plan);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar),
                R.string.guide_plan_screen_title);

        db = DBHelper.getInstance(this);
        prefs = new AppPrefs(this);
        bindViews();

        // Form values: restore what the user typed, otherwise start with the Guide tab type
        // and the auto-detected city (or the first supported city if none is detected yet).
        String formType = prefs.getGuidePetType();
        if (getIntent() != null && getIntent().hasExtra(EXTRA_PET_TYPE)) {
            formType = getIntent().getStringExtra(EXTRA_PET_TYPE);
        }
        formType = GuidePlanRules.normalizeType(formType);
        String formCity = defaultCity();
        String ageText = "";
        String budgetText = "";
        if (savedInstanceState != null) {
            formType = GuidePlanRules.normalizeType(
                    savedInstanceState.getString(STATE_FORM_TYPE, formType));
            String savedCity = CityCoords.normalize(savedInstanceState.getString(STATE_FORM_CITY));
            if (savedCity != null) {
                formCity = savedCity;
            }
            ageText = savedText(savedInstanceState.getString(STATE_AGE_TEXT));
            budgetText = savedText(savedInstanceState.getString(STATE_BUDGET_TEXT));
            restoreBuiltPlan(savedInstanceState);
        }

        setupTypeSpinner(formType);
        setupCitySpinner(formCity);
        etAge.setText(ageText);
        etBudget.setText(budgetText);

        AppCompatButton btnBuild = findViewById(R.id.btn_plan_build);
        btnBuild.setOnClickListener(v -> buildPlan());
        btnRefresh.setOnClickListener(v -> maybeRefreshPlaces(true));

        if (hasPlan) {
            renderPlan();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!hasPlan || db == null) {
            return;
        }
        renderPlacesFromCache();
        maybeRefreshPlaces(false);
    }

    private void bindViews() {
        planScroll = findViewById(R.id.plan_scroll);
        spinnerType = findViewById(R.id.spinner_plan_type);
        spinnerCity = findViewById(R.id.spinner_plan_city);
        tilAge = findViewById(R.id.til_plan_age);
        tilBudget = findViewById(R.id.til_plan_budget);
        etAge = findViewById(R.id.et_plan_age);
        etBudget = findViewById(R.id.et_plan_budget);
        btnRefresh = findViewById(R.id.btn_plan_refresh);

        resultContainer = findViewById(R.id.plan_result_container);
        tvSummary = findViewById(R.id.tv_plan_summary);
        tvAgeBand = findViewById(R.id.tv_plan_age_band);
        tvBudgetStatus = findViewById(R.id.tv_plan_budget_status);
        tvEstimateTotal = findViewById(R.id.tv_plan_estimate_total);
        tvPlacesSub = findViewById(R.id.tv_plan_places_sub);
        tvPlacesStatus = findViewById(R.id.tv_plan_places_status);
        tvPlacesEmpty = findViewById(R.id.tv_plan_places_empty);
        breakdownContainer = findViewById(R.id.plan_breakdown_container);
        checklistContainer = findViewById(R.id.plan_checklist_container);
        placesContainer = findViewById(R.id.plan_places_container);
    }

    private void setupTypeSpinner(String selectedType) {
        List<String> labels = new ArrayList<>();
        for (String type : GuidePlanRules.PET_TYPES) {
            labels.add(getString(GuideContent.typeLabelRes(type)));
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerType.setAdapter(adapter);
        int selectedIndex = 0;
        for (int i = 0; i < GuidePlanRules.PET_TYPES.length; i++) {
            if (GuidePlanRules.PET_TYPES[i].equals(selectedType)) {
                selectedIndex = i;
                break;
            }
        }
        spinnerType.setSelection(selectedIndex, false);
    }

    private void setupCitySpinner(String selectedCity) {
        List<String> cities = new ArrayList<>(CityCoords.supportedCities());
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, cities);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCity.setAdapter(adapter);
        int selectedIndex = cities.indexOf(selectedCity);
        if (selectedIndex < 0) {
            selectedIndex = 0;
        }
        spinnerCity.setSelection(selectedIndex, false);
    }

    private String defaultCity() {
        String detected = CityCoords.normalize(prefs.getDetectedCity());
        if (detected != null) {
            return detected;
        }
        List<String> cities = CityCoords.supportedCities();
        return cities.isEmpty() ? "" : cities.get(0);
    }

    private String selectedType() {
        int position = spinnerType.getSelectedItemPosition();
        if (position >= 0 && position < GuidePlanRules.PET_TYPES.length) {
            return GuidePlanRules.PET_TYPES[position];
        }
        return GuidePlanRules.PET_TYPES[0];
    }

    private String selectedCity() {
        Object item = spinnerCity.getSelectedItem();
        String city = CityCoords.normalize(item == null ? null : item.toString());
        if (city != null) {
            return city;
        }
        return defaultCity();
    }

    private static String savedText(String text) {
        return text == null ? "" : text;
    }

    private void restoreBuiltPlan(Bundle state) {
        if (!state.getBoolean(STATE_HAS_PLAN, false)) {
            return;
        }
        String type = GuidePlanRules.normalizeType(state.getString(STATE_BUILT_TYPE));
        int age = state.getInt(STATE_BUILT_AGE, -1);
        double budget = state.getDouble(STATE_BUILT_BUDGET, -1);
        String city = CityCoords.normalize(state.getString(STATE_BUILT_CITY));
        if (GuidePlanRules.isValidAge(age) && GuidePlanRules.isValidBudget(budget)
                && city != null) {
            builtType = type;
            builtAge = age;
            builtBudget = budget;
            builtCity = city;
            hasPlan = true;
        }
    }

    // ------------------------------------------------------------- building the plan

    private void buildPlan() {
        tilAge.setError(null);
        tilBudget.setError(null);

        String ageRaw = UiUtils.text(etAge);
        int age = -1;
        try {
            int parsed = Integer.parseInt(ageRaw);
            if (GuidePlanRules.isValidAge(parsed)) {
                age = parsed;
            }
        } catch (NumberFormatException ignored) {
            // Error shown below.
        }
        double budget = GuidePlanRules.parseAmount(UiUtils.text(etBudget));
        boolean ageOk = age >= 0;
        boolean budgetOk = budget >= 0 && GuidePlanRules.isValidBudget(budget);

        if (!ageOk) {
            tilAge.setError(getString(R.string.guide_plan_age_error));
        }
        if (!budgetOk) {
            tilBudget.setError(getString(R.string.guide_plan_budget_error));
        }
        if (!ageOk || !budgetOk) {
            if (!ageOk) {
                etAge.requestFocus();
            } else {
                etBudget.requestFocus();
            }
            return;
        }

        builtType = selectedType();
        builtAge = age;
        builtBudget = budget;
        builtCity = selectedCity();
        prefs.setGuidePetType(builtType);
        hasPlan = true;

        renderPlan();
        renderPlacesFromCache();
        maybeRefreshPlaces(false);
        planScroll.post(() -> planScroll.smoothScrollTo(0, resultContainer.getTop()));
    }

    private void renderPlan() {
        if (!hasPlan) {
            resultContainer.setVisibility(View.GONE);
            return;
        }
        resultContainer.setVisibility(View.VISIBLE);

        tvSummary.setText(getString(R.string.guide_plan_summary,
                getString(GuideContent.typeLabelRes(builtType)), builtAge, builtCity));
        tvAgeBand.setText(getString(R.string.guide_plan_age_band,
                getString(GuideContent.ageBandLabelRes(GuidePlanRules.ageBand(builtAge)))));

        double[] costs = prefs.getGuideCosts(GuidePlanRules.SHARED_COST_TYPE);
        double total = GuidePlanRules.costTotal(costs);
        if (total < 0) {
            // Defensive fallback; AppPrefs normally always returns valid amounts.
            costs = GuidePlanRules.defaultCosts(GuidePlanRules.SHARED_COST_TYPE);
            total = GuidePlanRules.costTotal(costs);
        }
        tvEstimateTotal.setText(MoneyFormat.pkr(total));
        renderBreakdown(costs);
        renderBudgetStatus(total);
        renderChecklist();
    }

    private void renderBreakdown(double[] costs) {
        breakdownContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < GuidePlanRules.COST_KEYS.length && i < costs.length; i++) {
            View row = inflater.inflate(R.layout.item_plan_line, breakdownContainer, false);
            TextView label = row.findViewById(R.id.tv_plan_line_label);
            TextView amount = row.findViewById(R.id.tv_plan_line_amount);
            label.setText(GuideContent.costLabelRes(GuidePlanRules.COST_KEYS[i]));
            amount.setText(MoneyFormat.pkr(costs[i]));
            breakdownContainer.addView(row);
        }
    }

    private void renderBudgetStatus(double estimate) {
        int status = GuidePlanRules.budgetStatus(estimate, builtBudget);
        if (status == GuidePlanRules.BUDGET_WITHIN) {
            tvBudgetStatus.setText(getString(R.string.guide_plan_budget_within,
                    MoneyFormat.pkr(Math.max(0, builtBudget - estimate))));
            tvBudgetStatus.setTextColor(ContextCompat.getColor(this, R.color.pp_secondary));
        } else if (status == GuidePlanRules.BUDGET_OVER) {
            tvBudgetStatus.setText(getString(R.string.guide_plan_budget_over,
                    MoneyFormat.pkr(estimate - builtBudget)));
            tvBudgetStatus.setTextColor(ContextCompat.getColor(this, R.color.pp_error));
        } else {
            tvBudgetStatus.setText("");
        }
    }

    private void renderChecklist() {
        List<String> keys = GuidePlanRules.planChecklistKeys(builtType, builtAge);
        Set<String> doneKeys = db.getDoneChecklistKeys();
        LayoutInflater inflater = LayoutInflater.from(this);
        checklistContainer.removeAllViews();
        for (final String key : keys) {
            View row = inflater.inflate(R.layout.item_guide_check, checklistContainer, false);
            MaterialCheckBox check = row.findViewById(R.id.cb_guide_check);
            check.setText(GuideContent.checklistTitleRes(key));
            check.setChecked(doneKeys.contains(key));
            check.setOnCheckedChangeListener((buttonView, isChecked) ->
                    db.setChecklistDone(key, isChecked));
            checklistContainer.addView(row);
        }
    }

    // -------------------------------------------------------------- nearby places

    /** Returns true when at least one saved place was shown. */
    private boolean renderPlacesFromCache() {
        if (!hasPlan || db == null || prefs == null) {
            return false;
        }
        int radius = prefs.getRadiusKm();
        tvPlacesSub.setText(getString(R.string.guide_plan_places_sub, radius, builtCity));

        List<Place> all = db.getExplorePlaces();
        List<Place> nearby = GuidePlanRules.nearbyPlaces(all, builtCity, radius, PLACE_LIMIT);
        placesContainer.removeAllViews();

        CityCoords.Coords centre = CityCoords.find(builtCity);
        LayoutInflater inflater = LayoutInflater.from(this);
        for (final Place place : nearby) {
            View row = inflater.inflate(R.layout.item_plan_place, placesContainer, false);
            ImageView icon = row.findViewById(R.id.img_plan_place_category);
            TextView name = row.findViewById(R.id.tv_plan_place_name);
            TextView meta = row.findViewById(R.id.tv_plan_place_meta);

            PlaceBadges.bindCategory(null, icon, place.getCategory());
            String categoryLabel = getString(GuideContent.placeCategoryRes(place.getCategory()));
            String rawName = place.getName() == null ? "" : place.getName().trim();
            name.setText(rawName.isEmpty() ? categoryLabel : rawName);

            String distanceLabel;
            if (place.hasCoordinates() && centre != null) {
                distanceLabel = getString(R.string.distance_away,
                        GeoUtils.distanceKm(centre.lat, centre.lng, place));
            } else {
                distanceLabel = getString(R.string.guide_plan_place_no_distance);
            }
            meta.setText(getString(R.string.guide_plan_place_meta,
                    categoryLabel, distanceLabel));
            row.setOnClickListener(v -> PlaceDetailsDialog.show(GuidePlanActivity.this, place));
            placesContainer.addView(row);
        }

        if (nearby.isEmpty()) {
            tvPlacesEmpty.setText(getString(R.string.guide_plan_places_empty,
                    builtCity, radius));
            tvPlacesEmpty.setVisibility(View.VISIBLE);
        } else {
            tvPlacesEmpty.setVisibility(View.GONE);
        }
        return !nearby.isEmpty();
    }

    private String currentCacheKey() {
        return SyncPolicy.exploreCacheKey(builtCity, prefs.getDetectedCity(), false,
                0, 0, prefs.getRadiusKm());
    }

    /**
     * Shows saved places first, then asks Overpass for fresher nearby rows when online.
     * Uses the same cache key and 24-hour rule as Explore for the same city and radius.
     */
    private void maybeRefreshPlaces(boolean force) {
        if (!hasPlan || fetching || isFinishing() || isDestroyed()) {
            return;
        }
        final CityCoords.Coords centre = CityCoords.find(builtCity);
        if (centre == null) {
            setPlacesStatusText(getString(R.string.error_places_city));
            return;
        }
        if (!NetworkUtils.isOnline(this)) {
            setPlacesStatusText(getString(R.string.guide_plan_places_offline));
            return;
        }

        final String queryKey = currentCacheKey();
        final int radius = prefs.getRadiusKm();
        long now = System.currentTimeMillis();
        boolean needsFetch = SyncPolicy.shouldRefreshOsm(
                prefs.getOsmSyncKey(), prefs.getOsmSyncAt(), queryKey, now, OSM_CACHE_MS, force);
        if (!needsFetch) {
            clearPlacesStatus();
            return;
        }

        final String cityLabel = builtCity;
        String originName = getString(R.string.city_centre_label, cityLabel);
        String fallbackAddress = getString(R.string.osm_address_fallback, originName);

        fetching = true;
        updateRefreshButton();
        setPlacesStatusText(getString(R.string.guide_plan_places_fetching, cityLabel));

        OverpassRepository.fetchAndCache(getApplicationContext(),
                centre.lat, centre.lng, radius, cityLabel, fallbackAddress,
                new OverpassRepository.Callback() {
                    @Override
                    public void onSuccess(int fetchedCount) {
                        fetching = false;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        updateRefreshButton();
                        if (!hasPlan || !queryKey.equals(currentCacheKey())) {
                            if (hasPlan) {
                                renderPlacesFromCache();
                                maybeRefreshPlaces(false);
                            }
                            return;
                        }
                        prefs.setOsmSync(queryKey, System.currentTimeMillis());
                        boolean hasAny = renderPlacesFromCache();
                        if (fetchedCount == 0 || !hasAny) {
                            setPlacesStatusText(getString(R.string.guide_plan_places_no_results));
                        } else {
                            setPlacesStatusText(getString(R.string.guide_plan_places_refreshed));
                        }
                    }

                    @Override
                    public void onError(String message) {
                        fetching = false;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        updateRefreshButton();
                        if (!hasPlan || !queryKey.equals(currentCacheKey())) {
                            if (hasPlan) {
                                renderPlacesFromCache();
                                maybeRefreshPlaces(false);
                            }
                            return;
                        }
                        setPlacesStatusText(message);
                    }
                });
    }

    private void updateRefreshButton() {
        if (btnRefresh == null) {
            return;
        }
        btnRefresh.setEnabled(!fetching);
        btnRefresh.setAlpha(fetching ? 0.5f : 1f);
    }

    private void setPlacesStatusText(String message) {
        if (tvPlacesStatus == null) {
            return;
        }
        tvPlacesStatus.setText(message == null ? "" : message);
        tvPlacesStatus.setVisibility(View.VISIBLE);
    }

    private void clearPlacesStatus() {
        if (tvPlacesStatus != null) {
            tvPlacesStatus.setVisibility(View.GONE);
        }
    }

    // ------------------------------------------------------------------ rotation

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_FORM_TYPE, selectedType());
        outState.putString(STATE_FORM_CITY, selectedCity());
        outState.putString(STATE_AGE_TEXT, UiUtils.text(etAge));
        outState.putString(STATE_BUDGET_TEXT, UiUtils.text(etBudget));
        outState.putBoolean(STATE_HAS_PLAN, hasPlan);
        if (hasPlan) {
            outState.putString(STATE_BUILT_TYPE, builtType);
            outState.putInt(STATE_BUILT_AGE, builtAge);
            outState.putDouble(STATE_BUILT_BUDGET, builtBudget);
            outState.putString(STATE_BUILT_CITY, builtCity);
        }
    }
}
