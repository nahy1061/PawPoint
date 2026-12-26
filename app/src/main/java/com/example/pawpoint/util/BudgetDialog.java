package com.example.pawpoint.util;

import android.content.Context;
import android.text.InputFilter;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.example.pawpoint.R;
import com.example.pawpoint.data.local.AppPrefs;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.math.BigDecimal;

/** Set or clear one pet's monthly budget in PKR (saved locally in SharedPreferences). */
public final class BudgetDialog {

    private BudgetDialog() {
    }

    public static void show(Context context, String uid, long petId, Runnable onChanged) {
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_budget, null);
        TextInputLayout tilBudget = view.findViewById(R.id.til_budget);
        TextInputEditText etBudget = view.findViewById(R.id.et_budget);
        etBudget.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12)});

        AppPrefs prefs = new AppPrefs(context);
        double current = prefs.getMonthlyBudget(uid, petId);
        if (current > 0) {
            etBudget.setText(BigDecimal.valueOf(current).stripTrailingZeros().toPlainString());
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.budget_dialog_title)
                .setView(view)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            tilBudget.setError(null);
            String raw = etBudget.getText() == null ? "" : etBudget.getText().toString().trim();
            if (raw.isEmpty()) {
                prefs.setMonthlyBudget(uid, petId, 0);
                Toast.makeText(context, R.string.spending_budget_cleared, Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                if (onChanged != null) {
                    onChanged.run();
                }
                return;
            }
            double amount = ExpenseRules.parseAmount(raw);
            if (amount < 0) {
                tilBudget.setError(context.getString(R.string.error_budget_amount));
                return;
            }
            prefs.setMonthlyBudget(uid, petId, amount);
            Toast.makeText(context, R.string.spending_budget_saved, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            if (onChanged != null) {
                onChanged.run();
            }
        });
    }
}
