package com.example.pawpoint.dialog;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.example.pawpoint.R;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.util.GuidePlanRules;
import com.example.pawpoint.util.MoneyFormat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Stage 7: editable first-month cost calculator. Every line can be changed;
 * Save stores the six amounts for the shared Guide scope in SharedPreferences.
 */
public class GuideCostDialogFragment extends DialogFragment {

    public static final String TAG = "guide_cost_dialog";
    private static final String ARG_PET_TYPE = "pet_type";
    private static final String STATE_AMOUNT_TEXTS = "state_amount_texts";

    private static final int[] LAYOUT_IDS = {
            R.id.til_cost_food, R.id.til_cost_bedding, R.id.til_cost_vet,
            R.id.til_cost_carrier, R.id.til_cost_toys, R.id.til_cost_other
    };
    private static final int[] FIELD_IDS = {
            R.id.et_cost_food, R.id.et_cost_bedding, R.id.et_cost_vet,
            R.id.et_cost_carrier, R.id.et_cost_toys, R.id.et_cost_other
    };

    public interface Listener {
        void onGuideCostsChanged();
    }

    private TextInputLayout[] layouts;
    private TextInputEditText[] fields;
    private TextView tvTotal;

    public static GuideCostDialogFragment newInstance(String petType) {
        GuideCostDialogFragment fragment = new GuideCostDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_PET_TYPE, GuidePlanRules.normalizeType(petType));
        fragment.setArguments(args);
        return fragment;
    }

    private String petType() {
        Bundle args = getArguments();
        return GuidePlanRules.normalizeType(args == null ? null : args.getString(ARG_PET_TYPE));
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Context context = requireContext();
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_guide_cost, null);
        layouts = new TextInputLayout[LAYOUT_IDS.length];
        fields = new TextInputEditText[FIELD_IDS.length];
        tvTotal = view.findViewById(R.id.tv_cost_dialog_total);

        double[] values = new AppPrefs(context).getGuideCosts(petType());
        // Unsaved edits survive rotation; without this the dialog would reload saved prefs.
        String[] restoredTexts = savedInstanceState == null ? null
                : savedInstanceState.getStringArray(STATE_AMOUNT_TEXTS);
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateTotal();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        };
        for (int i = 0; i < fields.length; i++) {
            layouts[i] = view.findViewById(LAYOUT_IDS[i]);
            fields[i] = view.findViewById(FIELD_IDS[i]);
            String initialText = restoredTexts != null && i < restoredTexts.length
                    && restoredTexts[i] != null
                    ? restoredTexts[i] : GuidePlanRules.plainAmount(values[i]);
            fields[i].setText(initialText);
            fields[i].addTextChangedListener(watcher);
        }
        updateTotal();

        return new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.guide_cost_title)
                .setView(view)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton(R.string.guide_cost_reset, null)
                .create();
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (!(dialog instanceof AlertDialog)) {
            return;
        }
        AlertDialog alert = (AlertDialog) dialog;
        alert.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> save());
        alert.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> resetToSample());
    }

    private void updateTotal() {
        if (fields == null || tvTotal == null) {
            return;
        }
        double total = 0;
        boolean valid = true;
        for (TextInputEditText field : fields) {
            String raw = field.getText() == null ? "" : field.getText().toString();
            double amount = GuidePlanRules.parseAmount(raw);
            if (amount < 0) {
                valid = false;
            } else {
                total += amount;
            }
        }
        if (valid) {
            tvTotal.setText(getString(R.string.guide_cost_total, MoneyFormat.pkr(total)));
        } else {
            tvTotal.setText(R.string.guide_cost_total_invalid);
        }
    }

    /** Shows a field error under the first bad line and saves only when all six are valid. */
    private void save() {
        double[] amounts = new double[fields.length];
        boolean valid = true;
        for (int i = 0; i < fields.length; i++) {
            layouts[i].setError(null);
            String raw = fields[i].getText() == null ? "" : fields[i].getText().toString();
            double amount = GuidePlanRules.parseAmount(raw);
            if (amount < 0) {
                layouts[i].setError(getString(R.string.error_guide_cost_amount));
                valid = false;
            } else {
                amounts[i] = amount;
            }
        }
        if (!valid) {
            return;
        }
        new AppPrefs(requireContext()).setGuideCosts(petType(), amounts);
        Toast.makeText(requireContext(), R.string.guide_cost_saved, Toast.LENGTH_SHORT).show();
        if (getParentFragment() instanceof Listener) {
            ((Listener) getParentFragment()).onGuideCostsChanged();
        }
        dismiss();
    }

    private void resetToSample() {
        double[] defaults = GuidePlanRules.defaultCosts(petType());
        for (int i = 0; i < fields.length; i++) {
            layouts[i].setError(null);
            fields[i].setText(GuidePlanRules.plainAmount(defaults[i]));
        }
        updateTotal();
        Toast.makeText(requireContext(), R.string.guide_cost_reset_done, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (fields == null) {
            return;
        }
        String[] rawTexts = new String[fields.length];
        for (int i = 0; i < fields.length; i++) {
            rawTexts[i] = fields[i].getText() == null ? "" : fields[i].getText().toString();
        }
        outState.putStringArray(STATE_AMOUNT_TEXTS, rawTexts);
    }
}
