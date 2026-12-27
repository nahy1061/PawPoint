package com.example.pawpoint;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.Toolbar;

import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.data.repo.PriceBoardRepository;
import com.example.pawpoint.model.PriceReport;
import com.example.pawpoint.util.CityCoords;
import com.example.pawpoint.util.NetworkUtils;
import com.example.pawpoint.util.PriceBoardRules;
import com.example.pawpoint.util.UiUtils;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Stage 8: form for one user-reported shop price. All fields are required. */
public class AddPriceActivity extends AppCompatActivity {

    private static final String EXTRA_CITY = "extra_price_city";
    private static final String STATE_ITEM = "state_price_item";
    private static final String STATE_BRAND = "state_price_brand";
    private static final String STATE_WEIGHT = "state_price_weight";
    private static final String STATE_PRICE = "state_price_price";
    private static final String STATE_SHOP = "state_price_shop";
    private static final String STATE_DATE = "state_price_date";

    private TextInputLayout tilItem;
    private TextInputLayout tilBrand;
    private TextInputLayout tilWeight;
    private TextInputLayout tilPrice;
    private TextInputLayout tilShop;
    private TextInputLayout tilDate;
    private TextInputEditText etItem;
    private TextInputEditText etBrand;
    private TextInputEditText etWeight;
    private TextInputEditText etPrice;
    private TextInputEditText etShop;
    private TextInputEditText etDate;
    private TextView tvCity;
    private TextView tvFormError;
    private AppCompatButton btnSave;

    private String city = "";
    private long reportDate;
    private boolean saving;

    public static Intent intentFor(Context context, String city) {
        Intent intent = new Intent(context, AddPriceActivity.class);
        intent.putExtra(EXTRA_CITY, city);
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_add_price);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar),
                R.string.add_price_title);

        bindViews();
        city = resolveCity();
        tvCity.setText(getString(R.string.add_price_city_value, city));
        reportDate = PriceBoardRules.localDayStart(System.currentTimeMillis());

        if (savedInstanceState != null) {
            etItem.setText(savedText(savedInstanceState.getString(STATE_ITEM)));
            etBrand.setText(savedText(savedInstanceState.getString(STATE_BRAND)));
            etWeight.setText(savedText(savedInstanceState.getString(STATE_WEIGHT)));
            etPrice.setText(savedText(savedInstanceState.getString(STATE_PRICE)));
            etShop.setText(savedText(savedInstanceState.getString(STATE_SHOP)));
            long savedDate = savedInstanceState.getLong(STATE_DATE, 0L);
            if (savedDate > 0) {
                reportDate = savedDate;
            }
        }
        renderDate();

        etDate.setOnClickListener(v -> openDatePicker());
        tilDate.setOnClickListener(v -> openDatePicker());
        btnSave.setOnClickListener(v -> save());
    }

    private void bindViews() {
        tilItem = findViewById(R.id.til_price_item);
        tilBrand = findViewById(R.id.til_price_brand);
        tilWeight = findViewById(R.id.til_price_weight);
        tilPrice = findViewById(R.id.til_price_price);
        tilShop = findViewById(R.id.til_price_shop);
        tilDate = findViewById(R.id.til_price_date);
        etItem = findViewById(R.id.et_price_item);
        etBrand = findViewById(R.id.et_price_brand);
        etWeight = findViewById(R.id.et_price_weight);
        etPrice = findViewById(R.id.et_price_price);
        etShop = findViewById(R.id.et_price_shop);
        etDate = findViewById(R.id.et_price_date);
        tvCity = findViewById(R.id.tv_add_price_city);
        tvFormError = findViewById(R.id.tv_price_form_error);
        btnSave = findViewById(R.id.btn_save_price);
    }

    private String resolveCity() {
        String normalized = CityCoords.normalize(getIntent() == null
                ? null : getIntent().getStringExtra(EXTRA_CITY));
        if (normalized != null) {
            return normalized;
        }
        String detected = CityCoords.normalize(new AppPrefs(this).getDetectedCity());
        if (detected != null) {
            return detected;
        }
        List<String> supported = CityCoords.supportedCities();
        return supported.isEmpty() ? "" : supported.get(0);
    }

    private static String savedText(String value) {
        return value == null ? "" : value;
    }

    private void openDatePicker() {
        Calendar current = Calendar.getInstance();
        current.setTimeInMillis(reportDate);
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, day) -> {
            Calendar picked = Calendar.getInstance();
            picked.set(year, month, day, 0, 0, 0);
            picked.set(Calendar.MILLISECOND, 0);
            reportDate = picked.getTimeInMillis();
            tilDate.setError(null);
            renderDate();
        }, current.get(Calendar.YEAR), current.get(Calendar.MONTH),
                current.get(Calendar.DAY_OF_MONTH));
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }

    private void renderDate() {
        SimpleDateFormat format = new SimpleDateFormat("d MMM yyyy", Locale.getDefault());
        etDate.setText(format.format(new Date(reportDate)));
    }

    private void save() {
        if (saving) {
            return;
        }
        clearErrors();
        tvFormError.setVisibility(View.GONE);
        if (city.isEmpty()) {
            showFormError(getString(R.string.prices_error_city));
            return;
        }

        String item = UiUtils.text(etItem);
        String brand = UiUtils.text(etBrand);
        String shop = UiUtils.text(etShop);
        String weightText = UiUtils.text(etWeight);
        String priceText = UiUtils.text(etPrice);
        double weightKg = PriceBoardRules.parsePositive(weightText,
                PriceBoardRules.MAX_WEIGHT_KG);
        double price = PriceBoardRules.parsePositive(priceText, PriceBoardRules.MAX_PRICE);
        boolean valid = true;

        if (!PriceBoardRules.isValidText(item, PriceBoardRules.MAX_ITEM)) {
            tilItem.setError(getString(R.string.prices_error_item));
            valid = false;
        }
        if (!PriceBoardRules.isValidText(brand, PriceBoardRules.MAX_BRAND)) {
            tilBrand.setError(getString(R.string.prices_error_brand));
            valid = false;
        }
        if (weightKg <= 0) {
            tilWeight.setError(getString(R.string.prices_error_weight));
            valid = false;
        }
        if (price <= 0) {
            tilPrice.setError(getString(R.string.prices_error_price));
            valid = false;
        }
        if (!PriceBoardRules.isValidText(shop, PriceBoardRules.MAX_SHOP)) {
            tilShop.setError(getString(R.string.prices_error_shop));
            valid = false;
        }
        if (!PriceBoardRules.isValidReportDate(reportDate, System.currentTimeMillis())) {
            tilDate.setError(getString(R.string.prices_error_date));
            valid = false;
        }
        if (!valid) {
            return;
        }
        if (!NetworkUtils.isOnline(this)) {
            showFormError(getString(R.string.error_offline_write));
            return;
        }

        PriceReport report = new PriceReport();
        report.setItem(item);
        report.setBrand(brand);
        report.setWeightKg(weightKg);
        report.setPrice(price);
        report.setShop(shop);
        report.setCity(city);
        report.setReportedAt(reportDate);

        setSaving(true);
        PriceBoardRepository.addPrice(this, report, new PriceBoardRepository.ActionCallback() {
            @Override
            public void onSuccess() {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setSaving(false);
                setResult(RESULT_OK);
                UiUtils.toast(AddPriceActivity.this, R.string.prices_added);
                finish();
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setSaving(false);
                showFormError(message);
            }
        });
    }

    private void clearErrors() {
        tilItem.setError(null);
        tilBrand.setError(null);
        tilWeight.setError(null);
        tilPrice.setError(null);
        tilShop.setError(null);
        tilDate.setError(null);
    }

    private void showFormError(String message) {
        tvFormError.setText(message);
        tvFormError.setVisibility(View.VISIBLE);
    }

    private void setSaving(boolean busy) {
        saving = busy;
        btnSave.setEnabled(!busy);
        btnSave.setText(busy ? R.string.saving : R.string.prices_save);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_ITEM, UiUtils.text(etItem));
        outState.putString(STATE_BRAND, UiUtils.text(etBrand));
        outState.putString(STATE_WEIGHT, UiUtils.text(etWeight));
        outState.putString(STATE_PRICE, UiUtils.text(etPrice));
        outState.putString(STATE_SHOP, UiUtils.text(etShop));
        outState.putLong(STATE_DATE, reportDate);
    }
}
