package com.example.pawpoint.util;

import android.app.DatePickerDialog;
import android.content.Context;

import androidx.appcompat.app.AlertDialog;

import com.example.pawpoint.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Calendar;
import java.util.List;

/**
 * Mandatory human confirmation after OCR. OCR only suggests dates; the user chooses
 * one (or another date from the card) before the reminder form opens.
 */
public final class OcrConfirmDialog {

    public interface Listener {
        void onDateConfirmed(long dueMillis);
    }

    private OcrConfirmDialog() {
    }

    public static void show(Context context, List<Long> dates, Listener listener) {
        final String chooseAnother = context.getString(R.string.reminder_scan_choose_another);
        final int count = dates == null ? 0 : dates.size();
        final String[] items = new String[count + 1];
        long todayStart = ReminderRules.startOfDay(System.currentTimeMillis());
        int defaultIndex = count;
        for (int i = 0; i < count; i++) {
            long date = dates.get(i);
            items[i] = ReminderFormat.shortDate(context, date);
            if (defaultIndex == count && date >= todayStart) {
                defaultIndex = i;
            }
        }
        items[count] = chooseAnother;

        String message = context.getString(R.string.reminder_scan_confirm_intro)
                + "\n\n" + context.getString(count == 0
                ? R.string.reminder_scan_no_dates : R.string.reminder_scan_found_dates)
                + "\n" + context.getString(R.string.reminder_scan_needs_review);

        final int[] selected = {defaultIndex};
        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.reminder_scan_confirm_title)
                .setMessage(message)
                .setSingleChoiceItems(items, defaultIndex,
                        (d, which) -> selected[0] = which)
                .setPositiveButton(R.string.reminder_scan_continue, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int choice = selected[0];
            if (choice >= 0 && choice < count) {
                dialog.dismiss();
                if (listener != null) {
                    listener.onDateConfirmed(dates.get(choice));
                }
                return;
            }
            openManualDatePicker(context, dialog, listener);
        });
    }

    private static void openManualDatePicker(Context context, AlertDialog confirmDialog,
                                             Listener listener) {
        Calendar initial = Calendar.getInstance();
        DatePickerDialog picker = new DatePickerDialog(context, (view, year, month, day) -> {
            confirmDialog.dismiss();
            if (listener != null) {
                listener.onDateConfirmed(ReminderRules.atNineAm(year, month, day));
            }
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH),
                initial.get(Calendar.DAY_OF_MONTH));
        picker.getDatePicker().setMinDate(ReminderRules.startOfDay(System.currentTimeMillis()));
        picker.show();
    }
}
