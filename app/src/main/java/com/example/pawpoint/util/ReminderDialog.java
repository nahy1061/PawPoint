package com.example.pawpoint.util;

import android.app.DatePickerDialog;
import android.content.Context;
import android.text.InputFilter;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.example.pawpoint.R;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.model.Reminder;
import com.example.pawpoint.notify.ReminderScheduler;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Calendar;
import java.util.Locale;

/** Add / edit a vaccine or deworming reminder. Also used after OCR date confirmation. */
public final class ReminderDialog {

    private ReminderDialog() {
    }

    public static void show(Context context, Reminder existing, long petId,
                            long initialDue, Runnable onSaved) {
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_reminder, null);
        Spinner spinnerKind = view.findViewById(R.id.spinner_reminder_kind);
        Spinner spinnerRepeat = view.findViewById(R.id.spinner_reminder_repeat);
        TextInputLayout tilDetails = view.findViewById(R.id.til_reminder_details);
        TextInputEditText etDetails = view.findViewById(R.id.et_reminder_details);
        TextView tvDate = view.findViewById(R.id.tv_reminder_date);

        etDetails.setFilters(new InputFilter[]{new InputFilter.LengthFilter(60)});

        ArrayAdapter<CharSequence> kindAdapter = ArrayAdapter.createFromResource(context,
                R.array.reminder_kinds, android.R.layout.simple_spinner_item);
        kindAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerKind.setAdapter(kindAdapter);

        ArrayAdapter<CharSequence> repeatAdapter = ArrayAdapter.createFromResource(context,
                R.array.repeat_options, android.R.layout.simple_spinner_item);
        repeatAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerRepeat.setAdapter(repeatAdapter);

        final long[] selectedDue = {0};
        if (existing != null) {
            String title = existing.getTitle();
            if (title.toLowerCase(Locale.ROOT).startsWith("deworming")) {
                spinnerKind.setSelection(1);
            } else {
                spinnerKind.setSelection(0);
            }
            int colon = title.indexOf(':');
            if (colon > 0 && colon < title.length() - 1) {
                etDetails.setText(title.substring(colon + 1).trim());
            }
            int repeatIndex = repeatIndex(ReminderRules.normalizeRepeatDays(existing.getRepeatDays()));
            spinnerRepeat.setSelection(repeatIndex);
            selectedDue[0] = ReminderRules.atNineAm(existing.getDueDate());
        } else {
            long start = initialDue > 0 ? initialDue
                    : ReminderRules.atNineAm(System.currentTimeMillis());
            selectedDue[0] = ReminderRules.atNineAm(start);
        }
        tvDate.setText(ReminderFormat.shortDate(context, selectedDue[0]));

        tvDate.setOnClickListener(v -> openDatePicker(context, selectedDue, tvDate));

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(existing == null ? R.string.add_reminder : R.string.edit_reminder)
                .setView(view)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            tilDetails.setError(null);
            String details = etDetails.getText() == null
                    ? "" : etDetails.getText().toString().trim();
            if (details.length() > 60) {
                tilDetails.setError(context.getString(R.string.error_reminder_details));
                return;
            }
            long now = System.currentTimeMillis();
            if (ReminderRules.isBeforeToday(selectedDue[0], now)) {
                Toast.makeText(context, R.string.error_reminder_date, Toast.LENGTH_SHORT).show();
                return;
            }
            int kindPosition = Math.max(0, spinnerKind.getSelectedItemPosition());
            String kind = context.getResources().getStringArray(R.array.reminder_kinds)[kindPosition];
            String title = details.isEmpty()
                    ? kind
                    : context.getString(R.string.reminder_title_with_details, kind, details);
            int repeatPosition = Math.max(0, spinnerRepeat.getSelectedItemPosition());
            int repeatDays = ReminderRules.REPEAT_OPTIONS_DAYS[repeatPosition];

            Reminder reminder = existing == null ? new Reminder() : existing;
            reminder.setPetId(petId);
            if (existing == null) {
                reminder.setOwnerUid(new SessionManager(context).getUid());
            }
            reminder.setTitle(title);
            reminder.setDueDate(ReminderRules.atNineAm(selectedDue[0]));
            reminder.setRepeatDays(ReminderRules.repeatDaysValue(repeatDays));
            reminder.setDone(false);
            reminder.setUpdatedAt(now);

            DBHelper db = DBHelper.getInstance(context);
            boolean saved = existing == null
                    ? db.insertReminder(reminder) >= 0
                    : db.updateReminder(reminder) > 0;
            if (!saved) {
                Toast.makeText(context, R.string.error_save_changed, Toast.LENGTH_SHORT).show();
                return;
            }
            ReminderScheduler.schedule(context, reminder);
            Toast.makeText(context, R.string.reminder_saved, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            if (onSaved != null) {
                onSaved.run();
            }
        });
    }

    private static int repeatIndex(int repeatDays) {
        for (int i = 0; i < ReminderRules.REPEAT_OPTIONS_DAYS.length; i++) {
            if (ReminderRules.REPEAT_OPTIONS_DAYS[i] == repeatDays) {
                return i;
            }
        }
        return 0;
    }

    private static void openDatePicker(Context context, long[] selectedDue, TextView label) {
        long todayStart = ReminderRules.startOfDay(System.currentTimeMillis());
        long shown = selectedDue[0] > 0 ? selectedDue[0] : System.currentTimeMillis();
        Calendar initial = Calendar.getInstance();
        initial.setTimeInMillis(Math.max(todayStart, shown));
        DatePickerDialog picker = new DatePickerDialog(context, (pickerView, year, month, day) -> {
            selectedDue[0] = ReminderRules.atNineAm(year, month, day);
            label.setText(ReminderFormat.shortDate(context, selectedDue[0]));
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH),
                initial.get(Calendar.DAY_OF_MONTH));
        picker.getDatePicker().setMinDate(todayStart);
        picker.show();
    }
}
