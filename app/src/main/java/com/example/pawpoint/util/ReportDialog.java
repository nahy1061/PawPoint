package com.example.pawpoint.util;

import android.content.Context;
import android.widget.Toast;

import com.example.pawpoint.R;
import com.example.pawpoint.data.Place;
import com.example.pawpoint.data.repo.PlaceReportRepository;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Small report dialog: pick a reason and send it to Firestore for the owner to review. */
public final class ReportDialog {

    private ReportDialog() {
    }

    public static void show(Context context, Place place) {
        final Context app = context.getApplicationContext();
        final String[] reasons = context.getResources().getStringArray(R.array.report_reasons);
        final int[] selected = {0};
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.report_title)
                .setSingleChoiceItems(R.array.report_reasons, 0,
                        (dialog, which) -> selected[0] = which)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.report_send, (dialog, which) -> {
                    String reason = reasons[selected[0]];
                    PlaceReportRepository.report(app, place, reason,
                            new PlaceReportRepository.Callback() {
                                @Override
                                public void onSuccess() {
                                    Toast.makeText(app, R.string.report_sent,
                                            Toast.LENGTH_SHORT).show();
                                }

                                @Override
                                public void onError(String message) {
                                    Toast.makeText(app, message, Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .show();
    }
}
