package com.example.pawpoint.util;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.example.pawpoint.R;
import com.example.pawpoint.data.repo.CommunityRepository;
import com.example.pawpoint.model.Post;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Stage 8: asks for a short reason, then sends one report for the post. */
public final class CommunityReportDialog {

    public interface Listener {
        void onReported(boolean hiddenNow);
    }

    private CommunityReportDialog() {
    }

    public static void show(Context context, Post post, Listener listener) {
        if (context == null || post == null || post.getId() == null
                || post.getId().isEmpty()) {
            return;
        }
        final Context app = context.getApplicationContext();
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_report, null, false);
        final TextInputLayout tilReason = view.findViewById(R.id.til_report_reason);
        final TextInputEditText etReason = view.findViewById(R.id.et_report_reason);

        final AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.community_report_title)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.community_report_send, null)
                .create();

        dialog.setOnShowListener(unused -> {
            Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (positive == null) {
                return;
            }
            positive.setOnClickListener(v -> {
                tilReason.setError(null);
                String reason = UiUtils.text(etReason).trim();
                if (!CommunityRules.isValidReportReason(reason)) {
                    tilReason.setError(context.getString(
                            R.string.community_report_error_reason));
                    return;
                }
                if (!NetworkUtils.isOnline(context)) {
                    tilReason.setError(context.getString(R.string.error_offline_write));
                    return;
                }
                positive.setEnabled(false);
                CommunityRepository.reportPost(app, post.getId(), reason,
                        new CommunityRepository.ReportCallback() {
                            @Override
                            public void onSuccess(boolean hiddenNow) {
                                if (dialog.isShowing()) {
                                    dialog.dismiss();
                                }
                                Toast.makeText(context, hiddenNow
                                        ? R.string.community_report_hidden
                                        : R.string.community_report_sent,
                                        Toast.LENGTH_SHORT).show();
                                if (listener != null) {
                                    listener.onReported(hiddenNow);
                                }
                            }

                            @Override
                            public void onError(String message) {
                                if (dialog.isShowing()) {
                                    positive.setEnabled(true);
                                    tilReason.setError(message);
                                }
                            }
                        });
            });
        });
        dialog.show();
    }
}
