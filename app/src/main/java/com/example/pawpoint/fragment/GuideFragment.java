package com.example.pawpoint.fragment;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.fragment.app.Fragment;

import com.example.pawpoint.AdoptionQuizActivity;
import com.example.pawpoint.GuidePlanActivity;
import com.example.pawpoint.R;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.dialog.GuideCostDialogFragment;
import com.example.pawpoint.util.GuideContent;
import com.example.pawpoint.util.GuidePlanRules;
import com.example.pawpoint.util.MoneyFormat;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;
import java.util.Set;

/**
 * Stage 7: shared Guide dashboard. One generic checklist, guide text and cost
 * calculator apply to every pet; plans still keep their own pet type.
 */
public class GuideFragment extends Fragment implements GuideCostDialogFragment.Listener {

    private DBHelper db;
    private AppPrefs prefs;

    private LinearLayout checklistContainer;
    private TextView tvChecklistProgress;
    private TextView tvCostTotal;
    private TextView tvGuideTitle;
    private TextView tvGuideP1;
    private TextView tvGuideP2;
    private TextView tvGuideP3;
    private TextView tvGuideTip1;
    private TextView tvGuideTip2;
    private TextView tvGuideTip3;
    private TextView tvGuideTip4;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_guide, container, false);
        db = DBHelper.getInstance(requireContext());
        prefs = new AppPrefs(requireContext());

        checklistContainer = view.findViewById(R.id.checklist_container);
        tvChecklistProgress = view.findViewById(R.id.tv_checklist_progress);
        tvCostTotal = view.findViewById(R.id.tv_cost_total);
        tvGuideTitle = view.findViewById(R.id.tv_guide_title);
        tvGuideP1 = view.findViewById(R.id.tv_guide_p1);
        tvGuideP2 = view.findViewById(R.id.tv_guide_p2);
        tvGuideP3 = view.findViewById(R.id.tv_guide_p3);
        tvGuideTip1 = view.findViewById(R.id.tv_guide_tip_1);
        tvGuideTip2 = view.findViewById(R.id.tv_guide_tip_2);
        tvGuideTip3 = view.findViewById(R.id.tv_guide_tip_3);
        tvGuideTip4 = view.findViewById(R.id.tv_guide_tip_4);

        bindPakistanTips();

        AppCompatButton btnOpenPlan = view.findViewById(R.id.btn_open_plan);
        AppCompatButton btnOpenQuiz = view.findViewById(R.id.btn_open_quiz);
        AppCompatButton btnOpenCost = view.findViewById(R.id.btn_open_cost);
        AppCompatButton btnResetChecklist = view.findViewById(R.id.btn_reset_checklist);

        btnOpenPlan.setOnClickListener(v -> startActivity(
                GuidePlanActivity.intentFor(requireContext(), prefs.getGuidePetType())));
        btnOpenQuiz.setOnClickListener(v -> startActivity(
                new Intent(requireContext(), AdoptionQuizActivity.class)));
        btnOpenCost.setOnClickListener(v -> openCostDialog());
        btnResetChecklist.setOnClickListener(v -> confirmResetChecklist());

        renderGuide();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (getView() == null) {
            return;
        }
        // Checklist ticks may have changed in the plan screen or another session.
        renderChecklist();
        renderCostSummary();
    }

    private void renderGuide() {
        renderChecklist();
        renderCostSummary();
        renderGuideText();
    }

    private void renderGuideText() {
        tvGuideTitle.setText(R.string.guide_general_title);
        int[] paragraphs = GuideContent.generalGuideParagraphs();
        tvGuideP1.setText(paragraphs[0]);
        tvGuideP2.setText(paragraphs[1]);
        tvGuideP3.setText(paragraphs[2]);
    }

    private void bindPakistanTips() {
        int[] tips = GuideContent.pakistanTips();
        tvGuideTip1.setText(tips[0]);
        tvGuideTip2.setText(tips[1]);
        tvGuideTip3.setText(tips[2]);
        tvGuideTip4.setText(tips[3]);
    }

    private void renderChecklist() {
        if (getView() == null || checklistContainer == null) {
            return;
        }
        List<String> keys = GuidePlanRules.sharedFirstWeekKeys();
        Set<String> doneKeys = db.getDoneChecklistKeys();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        checklistContainer.removeAllViews();
        for (final String key : keys) {
            View row = inflater.inflate(R.layout.item_guide_check, checklistContainer, false);
            MaterialCheckBox check = row.findViewById(R.id.cb_guide_check);
            check.setText(GuideContent.checklistTitleRes(key));
            check.setChecked(doneKeys.contains(key));
            check.setOnCheckedChangeListener((buttonView, isChecked) -> {
                db.setChecklistDone(key, isChecked);
                updateChecklistProgress();
            });
            checklistContainer.addView(row);
        }
        updateChecklistProgress();
    }

    private void updateChecklistProgress() {
        if (checklistContainer == null || tvChecklistProgress == null) {
            return;
        }
        int done = 0;
        for (int i = 0; i < checklistContainer.getChildCount(); i++) {
            View row = checklistContainer.getChildAt(i);
            MaterialCheckBox check = row.findViewById(R.id.cb_guide_check);
            if (check != null && check.isChecked()) {
                done++;
            }
        }
        tvChecklistProgress.setText(getString(R.string.guide_checklist_progress_general,
                done, checklistContainer.getChildCount()));
    }

    private void renderCostSummary() {
        if (tvCostTotal == null || prefs == null) {
            return;
        }
        double total = GuidePlanRules.costTotal(
                prefs.getGuideCosts(GuidePlanRules.SHARED_COST_TYPE));
        if (total < 0) {
            total = 0;
        }
        tvCostTotal.setText(getString(R.string.guide_cost_total, MoneyFormat.pkr(total)));
    }

    private void openCostDialog() {
        // Show on the child manager so the dialog's getParentFragment() is this GuideFragment.
        if (getChildFragmentManager().findFragmentByTag(GuideCostDialogFragment.TAG) != null) {
            return;
        }
        GuideCostDialogFragment.newInstance(GuidePlanRules.SHARED_COST_TYPE)
                .show(getChildFragmentManager(), GuideCostDialogFragment.TAG);
    }

    private void confirmResetChecklist() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.guide_checklist_reset_title)
                .setMessage(R.string.guide_checklist_reset_message_general)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.guide_checklist_reset_yes, (dialog, which) -> {
                    db.clearChecklistForType(GuidePlanRules.SHARED_GUIDE_TYPE);
                    renderChecklist();
                    Toast.makeText(requireContext(), R.string.guide_checklist_reset_done,
                            Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    @Override
    public void onGuideCostsChanged() {
        if (getView() != null) {
            renderCostSummary();
        }
    }
}
