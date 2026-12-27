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
import com.google.android.material.tabs.TabLayout;

import java.util.List;
import java.util.Set;

/**
 * Stage 7: Guide dashboard. One pet-type tab controls the checklist, guide text,
 * calculator totals and the pet type passed to the rule-based plan.
 */
public class GuideFragment extends Fragment implements GuideCostDialogFragment.Listener {

    private DBHelper db;
    private AppPrefs prefs;
    private String selectedType = GuidePlanRules.PET_TYPES[0];

    private TabLayout tabPetType;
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
        selectedType = prefs.getGuidePetType();

        tabPetType = view.findViewById(R.id.tab_guide_pet);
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

        setupPetTabs();
        bindPakistanTips();

        AppCompatButton btnOpenPlan = view.findViewById(R.id.btn_open_plan);
        AppCompatButton btnOpenQuiz = view.findViewById(R.id.btn_open_quiz);
        AppCompatButton btnOpenCost = view.findViewById(R.id.btn_open_cost);
        AppCompatButton btnResetChecklist = view.findViewById(R.id.btn_reset_checklist);

        btnOpenPlan.setOnClickListener(v -> startActivity(
                GuidePlanActivity.intentFor(requireContext(), selectedType)));
        btnOpenQuiz.setOnClickListener(v -> startActivity(
                new Intent(requireContext(), AdoptionQuizActivity.class)));
        btnOpenCost.setOnClickListener(v -> openCostDialog());
        btnResetChecklist.setOnClickListener(v -> confirmResetChecklist());

        renderPetType();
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

    private void setupPetTabs() {
        for (String type : GuidePlanRules.PET_TYPES) {
            tabPetType.addTab(tabPetType.newTab().setText(GuideContent.typeLabelRes(type)));
        }
        int selectedIndex = 0;
        for (int i = 0; i < GuidePlanRules.PET_TYPES.length; i++) {
            if (GuidePlanRules.PET_TYPES[i].equals(selectedType)) {
                selectedIndex = i;
                break;
            }
        }
        TabLayout.Tab tab = tabPetType.getTabAt(selectedIndex);
        if (tab != null) {
            tab.select();
        }
        tabPetType.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                int position = tab == null ? -1 : tab.getPosition();
                if (position < 0 || position >= GuidePlanRules.PET_TYPES.length) {
                    return;
                }
                String nextType = GuidePlanRules.PET_TYPES[position];
                if (!nextType.equals(selectedType)) {
                    selectedType = nextType;
                    prefs.setGuidePetType(selectedType);
                    renderPetType();
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
    }

    private void renderPetType() {
        renderChecklist();
        renderCostSummary();
        renderGuideText();
    }

    private void renderGuideText() {
        tvGuideTitle.setText(getString(R.string.guide_pet_guide_title,
                getString(GuideContent.typeLabelRes(selectedType))));
        int[] paragraphs = GuideContent.guideParagraphs(selectedType);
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
        List<String> keys = GuidePlanRules.firstWeekKeys(selectedType);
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
        tvChecklistProgress.setText(getString(R.string.guide_checklist_progress,
                getString(GuideContent.typeLabelRes(selectedType)),
                done, checklistContainer.getChildCount()));
    }

    private void renderCostSummary() {
        if (tvCostTotal == null || prefs == null) {
            return;
        }
        double total = GuidePlanRules.costTotal(prefs.getGuideCosts(selectedType));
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
        GuideCostDialogFragment.newInstance(selectedType)
                .show(getChildFragmentManager(), GuideCostDialogFragment.TAG);
    }

    private void confirmResetChecklist() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.guide_checklist_reset_title)
                .setMessage(getString(R.string.guide_checklist_reset_message,
                        getString(GuideContent.typeLabelRes(selectedType))))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.guide_checklist_reset_yes, (dialog, which) -> {
                    db.clearChecklistForType(selectedType);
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
