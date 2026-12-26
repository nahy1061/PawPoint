package com.example.pawpoint.util;

import android.app.DatePickerDialog;
import android.content.Context;
import android.text.InputFilter;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.example.pawpoint.R;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.model.Expense;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Calendar;

/** Add / edit one spending entry in Pakistani rupees. */
public final class ExpenseDialog {

    private ExpenseDialog() {
    }

    public static void show(Context context, Expense existing, long petId,
                            long defaultDate, Runnable onSaved) {
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_expense, null);
        TextInputLayout tilLabel = view.findViewById(R.id.til_expense_label);
        TextInputLayout tilAmount = view.findViewById(R.id.til_expense_amount);
        TextInputEditText etLabel = view.findViewById(R.id.et_expense_label);
        TextInputEditText etAmount = view.findViewById(R.id.et_expense_amount);
        TextView tvDate = view.findViewById(R.id.tv_expense_date);

        etLabel.setFilters(new InputFilter[]{new InputFilter.LengthFilter(50)});
        etAmount.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12)});

        final long[] selectedDate = {0};
        if (existing != null) {
            etLabel.setText(existing.getLabel());
            etAmount.setText(trimAmount(existing.getAmount()));
            selectedDate[0] = existing.getDate();
        } else {
            selectedDate[0] = defaultDate > 0 ? defaultDate : System.currentTimeMillis();
        }
        tvDate.setText(ReminderFormat.shortDate(context, selectedDate[0]));

        tvDate.setOnClickListener(v -> openDatePicker(context, selectedDate, tvDate));

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(existing == null ? R.string.add_expense : R.string.edit_expense)
                .setView(view)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            tilLabel.setError(null);
            tilAmount.setError(null);

            String label = etLabel.getText() == null ? "" : etLabel.getText().toString().trim();
            String amountRaw = etAmount.getText() == null ? "" : etAmount.getText().toString();
            if (label.isEmpty() || label.length() > 50) {
                tilLabel.setError(context.getString(R.string.error_expense_label));
                return;
            }
            double amount = ExpenseRules.parseAmount(amountRaw);
            if (amount < 0) {
                tilAmount.setError(context.getString(R.string.error_expense_amount));
                return;
            }
            long now = System.currentTimeMillis();
            if (MonthUtils.isFutureDate(selectedDate[0], now)) {
                Toast.makeText(context, R.string.error_expense_date, Toast.LENGTH_SHORT).show();
                return;
            }

            Expense expense = existing == null ? new Expense() : existing;
            expense.setPetId(petId);
            if (existing == null) {
                expense.setOwnerUid(new SessionManager(context).getUid());
            }
            expense.setLabel(label);
            expense.setAmount(amount);
            expense.setDate(selectedDate[0]);
            expense.setUpdatedAt(now);

            DBHelper db = DBHelper.getInstance(context);
            boolean saved = existing == null
                    ? db.insertExpense(expense) >= 0
                    : db.updateExpense(expense) > 0;
            if (!saved) {
                Toast.makeText(context, R.string.error_save_changed, Toast.LENGTH_SHORT).show();
                return;
            }
            Toast.makeText(context, R.string.expense_saved, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            if (onSaved != null) {
                onSaved.run();
            }
        });
    }

    private static String trimAmount(double amount) {
        if (amount == Math.rint(amount)) {
            return String.valueOf((long) amount);
        }
        String text = String.format(java.util.Locale.US, "%.2f", amount);
        while (text.endsWith("0")) {
            text = text.substring(0, text.length() - 1);
        }
        return text.endsWith(".") ? text.substring(0, text.length() - 1) : text;
    }

    private static void openDatePicker(Context context, long[] selectedDate, TextView label) {
        Calendar initial = Calendar.getInstance();
        initial.setTimeInMillis(selectedDate[0]);
        DatePickerDialog picker = new DatePickerDialog(context, (view, year, month, day) -> {
            Calendar chosen = Calendar.getInstance();
            chosen.clear();
            chosen.set(year, month, day, 12, 0, 0);
            selectedDate[0] = chosen.getTimeInMillis();
            label.setText(ReminderFormat.shortDate(context, selectedDate[0]));
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH),
                initial.get(Calendar.DAY_OF_MONTH));
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        picker.show();
    }
}
