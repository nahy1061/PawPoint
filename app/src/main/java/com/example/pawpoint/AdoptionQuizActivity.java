package com.example.pawpoint;

import android.os.Bundle;
import android.view.View;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.Toolbar;

import com.example.pawpoint.util.AdoptionQuizRules;
import com.example.pawpoint.util.UiUtils;
import com.google.android.material.card.MaterialCardView;

/**
 * Stage 7: four-question adoption readiness check with supportive guidance.
 * Answers are kept only for rotation; nothing is sent to a server.
 */
public class AdoptionQuizActivity extends AppCompatActivity {

    private static final String STATE_ANSWERS = "state_quiz_answers";
    private static final String STATE_RESULT_SHOWN = "state_quiz_result_shown";

    private static final int[][] RADIO_IDS = {
            {R.id.rb_quiz_budget_0, R.id.rb_quiz_budget_1, R.id.rb_quiz_budget_2},
            {R.id.rb_quiz_space_0, R.id.rb_quiz_space_1, R.id.rb_quiz_space_2},
            {R.id.rb_quiz_time_0, R.id.rb_quiz_time_1, R.id.rb_quiz_time_2},
            {R.id.rb_quiz_family_0, R.id.rb_quiz_family_1, R.id.rb_quiz_family_2}
    };

    private RadioGroup[] groups;
    private ScrollView scroll;
    private TextView tvError;
    private MaterialCardView resultCard;
    private TextView tvResultTitle;
    private TextView tvResultMessage;
    private TextView tvResultSteps;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_adoption_quiz);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar),
                R.string.guide_quiz_title);

        groups = new RadioGroup[]{
                findViewById(R.id.rg_quiz_budget),
                findViewById(R.id.rg_quiz_space),
                findViewById(R.id.rg_quiz_time),
                findViewById(R.id.rg_quiz_family)
        };
        scroll = findViewById(R.id.quiz_scroll);
        tvError = findViewById(R.id.tv_quiz_error);
        resultCard = findViewById(R.id.card_quiz_result);
        tvResultTitle = findViewById(R.id.tv_quiz_result_title);
        tvResultMessage = findViewById(R.id.tv_quiz_result_message);
        tvResultSteps = findViewById(R.id.tv_quiz_result_steps);
        AppCompatButton btnSubmit = findViewById(R.id.btn_quiz_submit);
        AppCompatButton btnRetake = findViewById(R.id.btn_quiz_retake);

        btnSubmit.setOnClickListener(v -> submit());
        btnRetake.setOnClickListener(v -> retake());

        if (savedInstanceState != null) {
            int[] savedAnswers = savedInstanceState.getIntArray(STATE_ANSWERS);
            boolean resultWasShown = savedInstanceState.getBoolean(STATE_RESULT_SHOWN, false);
            if (savedAnswers != null) {
                applyAnswers(savedAnswers);
                if (resultWasShown) {
                    showResult(savedAnswers, false);
                }
            }
        }
    }

    private int[] collectAnswers() {
        int[] answers = new int[AdoptionQuizRules.QUESTION_COUNT];
        for (int q = 0; q < groups.length; q++) {
            int checkedId = groups[q].getCheckedRadioButtonId();
            int selected = -1;
            for (int option = 0; option < RADIO_IDS[q].length; option++) {
                if (RADIO_IDS[q][option] == checkedId) {
                    selected = option;
                    break;
                }
            }
            answers[q] = selected;
        }
        return answers;
    }

    private void applyAnswers(int[] answers) {
        for (int q = 0; q < groups.length && q < answers.length; q++) {
            int option = answers[q];
            if (option >= 0 && option < RADIO_IDS[q].length) {
                groups[q].check(RADIO_IDS[q][option]);
            } else {
                groups[q].clearCheck();
            }
        }
    }

    private void submit() {
        int[] answers = collectAnswers();
        int score = AdoptionQuizRules.score(answers);
        if (score < 0) {
            resultCard.setVisibility(View.GONE);
            tvError.setVisibility(View.VISIBLE);
            scroll.post(() -> scroll.smoothScrollTo(0, tvError.getTop()));
            return;
        }
        tvError.setVisibility(View.GONE);
        showResult(answers, true);
    }

    private void showResult(int[] answers, boolean scrollToResult) {
        int result = AdoptionQuizRules.resultForScore(AdoptionQuizRules.score(answers));
        int titleRes;
        int messageRes;
        int stepsRes;
        if (result == AdoptionQuizRules.RESULT_READY) {
            titleRes = R.string.guide_quiz_result_ready_title;
            messageRes = R.string.guide_quiz_result_ready_message;
            stepsRes = R.string.guide_quiz_result_ready_steps;
        } else if (result == AdoptionQuizRules.RESULT_ALMOST_READY) {
            titleRes = R.string.guide_quiz_result_almost_title;
            messageRes = R.string.guide_quiz_result_almost_message;
            stepsRes = R.string.guide_quiz_result_almost_steps;
        } else if (result == AdoptionQuizRules.RESULT_PREPARE_FIRST) {
            titleRes = R.string.guide_quiz_result_prepare_title;
            messageRes = R.string.guide_quiz_result_prepare_message;
            stepsRes = R.string.guide_quiz_result_prepare_steps;
        } else {
            resultCard.setVisibility(View.GONE);
            return;
        }
        tvResultTitle.setText(titleRes);
        tvResultMessage.setText(messageRes);
        tvResultSteps.setText(stepsRes);
        resultCard.setVisibility(View.VISIBLE);
        if (scrollToResult) {
            scroll.post(() -> scroll.smoothScrollTo(0, resultCard.getTop()));
        }
    }

    private void retake() {
        for (RadioGroup group : groups) {
            group.clearCheck();
        }
        tvError.setVisibility(View.GONE);
        resultCard.setVisibility(View.GONE);
        scroll.smoothScrollTo(0, 0);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putIntArray(STATE_ANSWERS, collectAnswers());
        outState.putBoolean(STATE_RESULT_SHOWN,
                resultCard != null && resultCard.getVisibility() == View.VISIBLE);
    }
}
