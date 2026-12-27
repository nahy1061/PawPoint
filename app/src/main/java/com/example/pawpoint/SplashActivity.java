package com.example.pawpoint;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.graphics.drawable.AnimationDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.example.pawpoint.util.SessionManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Hosts two completely distinct splash screen designs behind a single toggle:
 * - USE_IMAGE_SPLASH = true  -> Variant 2 (activity_splash_image.xml, bespoke silk-wave reveal)
 * - USE_IMAGE_SPLASH = false -> Variant 1 (activity_splash.xml, navy-teal gradient + badge + ripples)
 */
public class SplashActivity extends AppCompatActivity {

    // Flip this single line to switch between Variant 2 (image bg) and Variant 1 (gradient bg).
    private static final boolean USE_IMAGE_SPLASH = true;

    private static final long DELAY_MS = 2800;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Animator> runningAnimators = new ArrayList<>();
    private AnimationDrawable backgroundAnimation;
    private boolean animationsStarted;

    private final Runnable goNext = () -> {
        boolean loggedIn = new SessionManager(this).isLoggedIn();
        // Explicit intent (A2)
        startActivity(new Intent(this, loggedIn ? MainActivity.class : LoginActivity.class));
        overrideFadeTransition();
        finish();
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(USE_IMAGE_SPLASH ? R.layout.activity_splash_image : R.layout.activity_splash);

        if (!USE_IMAGE_SPLASH) {
            View root = findViewById(R.id.root);
            Drawable bg = root.getBackground();
            if (bg instanceof AnimationDrawable) {
                backgroundAnimation = (AnimationDrawable) bg;
                backgroundAnimation.setEnterFadeDuration(950);
                backgroundAnimation.setExitFadeDuration(950);
            }
        }

        if (areAnimationsEnabled()) {
            if (USE_IMAGE_SPLASH) {
                prepareVariant2State();
            } else {
                prepareVariant1State();
            }
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (areAnimationsEnabled() && !animationsStarted) {
            animationsStarted = true;
            if (USE_IMAGE_SPLASH) {
                startVariant2Animations();
            } else {
                startVariant1Animations();
            }
        }
        handler.postDelayed(goNext, DELAY_MS);
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacks(goNext);
        if (backgroundAnimation != null) {
            backgroundAnimation.stop();
        }
        for (Animator animator : runningAnimators) {
            animator.cancel();
        }
        runningAnimators.clear();
        animationsStarted = false;
    }

    // =========================================================================
    // Variant 2 — Bespoke silk-wave reveal (activity_splash_image.xml)
    // =========================================================================

    private void prepareVariant2State() {
        View aura = findViewById(R.id.v2_aura);
        View spotlight = findViewById(R.id.v2_spotlight);
        View logo = findViewById(R.id.v2_logo);
        View divider = findViewById(R.id.v2_divider);
        View tagline = findViewById(R.id.v2_tagline);
        View footer = findViewById(R.id.v2_footer);

        aura.setAlpha(0f);
        aura.setScaleX(0.6f);
        aura.setScaleY(0.6f);

        spotlight.setAlpha(0f);
        spotlight.setScaleX(0.55f);
        spotlight.setScaleY(0.55f);

        // Starts slightly larger so it glides calmly into focus (no harsh bounce).
        logo.setAlpha(0f);
        logo.setScaleX(1.12f);
        logo.setScaleY(1.12f);

        divider.setScaleX(0f);

        tagline.setAlpha(0f);
        tagline.setTranslationY(14f);

        footer.setAlpha(0f);
    }

    private void startVariant2Animations() {
        View silkBg = findViewById(R.id.img_bg_silk);
        View aura = findViewById(R.id.v2_aura);
        View spotlight = findViewById(R.id.v2_spotlight);
        View logo = findViewById(R.id.v2_logo);
        View divider = findViewById(R.id.v2_divider);
        View tagline = findViewById(R.id.v2_tagline);
        View footer = findViewById(R.id.v2_footer);
        View pulseDot = findViewById(R.id.v2_pulse_dot);

        // 1. Slow diagonal silk glide across the splash artwork.
        AnimatorSet bgGlide = new AnimatorSet();
        bgGlide.playTogether(
                ObjectAnimator.ofFloat(silkBg, View.SCALE_X, 1.0f, 1.09f),
                ObjectAnimator.ofFloat(silkBg, View.SCALE_Y, 1.0f, 1.09f),
                ObjectAnimator.ofFloat(silkBg, View.TRANSLATION_Y, 16f, -10f)
        );
        bgGlide.setDuration(DELAY_MS + 400);
        bgGlide.setInterpolator(new AccelerateDecelerateInterpolator());
        trackAndStart(bgGlide);

        // 2. Ambient blue-cyan aura + seamless spotlight bloom open softly.
        AnimatorSet auraBloom = new AnimatorSet();
        auraBloom.playTogether(
                ObjectAnimator.ofFloat(aura, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(aura, View.SCALE_X, 0.6f, 1.05f),
                ObjectAnimator.ofFloat(aura, View.SCALE_Y, 0.6f, 1.05f)
        );
        auraBloom.setDuration(1100);
        auraBloom.setInterpolator(new DecelerateInterpolator());
        trackAndStart(auraBloom);

        AnimatorSet lightBloom = new AnimatorSet();
        lightBloom.playTogether(
                ObjectAnimator.ofFloat(spotlight, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(spotlight, View.SCALE_X, 0.55f, 1.0f),
                ObjectAnimator.ofFloat(spotlight, View.SCALE_Y, 0.55f, 1.0f)
        );
        lightBloom.setStartDelay(120);
        lightBloom.setDuration(950);
        lightBloom.setInterpolator(new DecelerateInterpolator());
        trackAndStart(lightBloom);

        // 3. Logo settles calmly into crisp focus inside the light bloom.
        AnimatorSet logoSettle = new AnimatorSet();
        logoSettle.playTogether(
                ObjectAnimator.ofFloat(logo, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(logo, View.SCALE_X, 1.12f, 1.0f),
                ObjectAnimator.ofFloat(logo, View.SCALE_Y, 1.12f, 1.0f)
        );
        logoSettle.setStartDelay(260);
        logoSettle.setDuration(900);
        logoSettle.setInterpolator(new DecelerateInterpolator());
        trackAndStart(logoSettle);

        // 4. Thin glowing cyan divider expands gracefully from the center.
        ObjectAnimator dividerDraw = ObjectAnimator.ofFloat(divider, View.SCALE_X, 0f, 1f);
        dividerDraw.setStartDelay(680);
        dividerDraw.setDuration(680);
        dividerDraw.setInterpolator(new AccelerateDecelerateInterpolator());
        trackAndStart(dividerDraw);

        // 5. Editorial tagline glides softly upward into place.
        AnimatorSet taglineReveal = new AnimatorSet();
        taglineReveal.playTogether(
                ObjectAnimator.ofFloat(tagline, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(tagline, View.TRANSLATION_Y, 14f, 0f)
        );
        taglineReveal.setStartDelay(820);
        taglineReveal.setDuration(650);
        taglineReveal.setInterpolator(new DecelerateInterpolator());
        trackAndStart(taglineReveal);

        // 6. Quiet footer fades in with a calm breathing cyan dot.
        ObjectAnimator footerIn = ObjectAnimator.ofFloat(footer, View.ALPHA, 0f, 1f);
        footerIn.setStartDelay(950);
        footerIn.setDuration(550);
        trackAndStart(footerIn);

        ObjectAnimator dotBreath = ObjectAnimator.ofFloat(pulseDot, View.ALPHA, 0.25f, 1.0f);
        dotBreath.setStartDelay(1050);
        dotBreath.setDuration(850);
        dotBreath.setRepeatCount(ValueAnimator.INFINITE);
        dotBreath.setRepeatMode(ValueAnimator.REVERSE);
        dotBreath.setInterpolator(new AccelerateDecelerateInterpolator());
        trackAndStart(dotBreath);

        // 7. Option A bridge: softly wash into @color/pp_background right before opening the next screen.
        View exitWash = findViewById(R.id.v2_exit_wash);
        if (exitWash != null) {
            exitWash.setAlpha(0f);
            ObjectAnimator washIn = ObjectAnimator.ofFloat(exitWash, View.ALPHA, 0f, 1f);
            washIn.setStartDelay(DELAY_MS - 380);
            washIn.setDuration(380);
            washIn.setInterpolator(new AccelerateDecelerateInterpolator());
            trackAndStart(washIn);
        }
    }

    // =========================================================================
    // Variant 1 — Saved navy-to-teal gradient splash (activity_splash.xml)
    // =========================================================================

    private void prepareVariant1State() {
        View badge = findViewById(R.id.logo_badge);
        View logo = findViewById(R.id.img_logo);
        View tagline = findViewById(R.id.tv_tagline);
        View glow = findViewById(R.id.img_glow);
        View progressFill = findViewById(R.id.progress_fill);

        badge.setAlpha(0f);
        badge.setScaleX(0.45f);
        badge.setScaleY(0.45f);

        logo.setAlpha(0f);
        logo.setTranslationY(-110f);
        logo.setScaleX(0.85f);
        logo.setScaleY(0.85f);

        tagline.setAlpha(0f);
        tagline.setTranslationY(22f);

        glow.setAlpha(0f);
        glow.setScaleX(0.5f);
        glow.setScaleY(0.5f);

        progressFill.setScaleX(0f);
    }

    private void startVariant1Animations() {
        if (backgroundAnimation != null) {
            backgroundAnimation.start();
        }

        View badge = findViewById(R.id.logo_badge);
        View logo = findViewById(R.id.img_logo);
        View tagline = findViewById(R.id.tv_tagline);
        View glow = findViewById(R.id.img_glow);
        View shimmer = findViewById(R.id.shimmer_band);
        View progressFill = findViewById(R.id.progress_fill);

        AnimatorSet badgePop = new AnimatorSet();
        badgePop.playTogether(
                ObjectAnimator.ofFloat(badge, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(badge, View.SCALE_X, 0.45f, 1f),
                ObjectAnimator.ofFloat(badge, View.SCALE_Y, 0.45f, 1f)
        );
        badgePop.setDuration(520);
        badgePop.setInterpolator(new OvershootInterpolator(1.7f));
        trackAndStart(badgePop);

        AnimatorSet logoDrop = new AnimatorSet();
        logoDrop.playTogether(
                ObjectAnimator.ofFloat(logo, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(logo, View.TRANSLATION_Y, -110f, 0f),
                ObjectAnimator.ofFloat(logo, View.SCALE_X, 0.85f, 1f),
                ObjectAnimator.ofFloat(logo, View.SCALE_Y, 0.85f, 1f)
        );
        logoDrop.setStartDelay(120);
        logoDrop.setDuration(620);
        logoDrop.setInterpolator(new OvershootInterpolator(1.5f));
        trackAndStart(logoDrop);

        AnimatorSet glowReveal = new AnimatorSet();
        glowReveal.playTogether(
                ObjectAnimator.ofFloat(glow, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(glow, View.SCALE_X, 0.5f, 1.05f),
                ObjectAnimator.ofFloat(glow, View.SCALE_Y, 0.5f, 1.05f)
        );
        glowReveal.setStartDelay(200);
        glowReveal.setDuration(800);
        glowReveal.setInterpolator(new DecelerateInterpolator());
        trackAndStart(glowReveal);

        AnimatorSet taglineIn = new AnimatorSet();
        taglineIn.playTogether(
                ObjectAnimator.ofFloat(tagline, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(tagline, View.TRANSLATION_Y, 22f, 0f)
        );
        taglineIn.setStartDelay(560);
        taglineIn.setDuration(520);
        taglineIn.setInterpolator(new DecelerateInterpolator());
        trackAndStart(taglineIn);

        int[] ringIds = {R.id.ring_1, R.id.ring_2, R.id.ring_3};
        for (int i = 0; i < ringIds.length; i++) {
            View ring = findViewById(ringIds[i]);
            long delay = 360L + (i * 290L);
            ObjectAnimator scaleX = ObjectAnimator.ofFloat(ring, View.SCALE_X, 0.95f, 1.95f);
            ObjectAnimator scaleY = ObjectAnimator.ofFloat(ring, View.SCALE_Y, 0.95f, 1.95f);
            ObjectAnimator fade = ObjectAnimator.ofFloat(ring, View.ALPHA, 0.8f, 0f);
            for (ObjectAnimator a : new ObjectAnimator[]{scaleX, scaleY, fade}) {
                a.setDuration(1400);
                a.setRepeatCount(ValueAnimator.INFINITE);
                a.setRepeatMode(ValueAnimator.RESTART);
                a.setInterpolator(new DecelerateInterpolator());
            }
            AnimatorSet ringSet = new AnimatorSet();
            ringSet.playTogether(scaleX, scaleY, fade);
            ringSet.setStartDelay(delay);
            trackAndStart(ringSet);
        }

        shimmer.setAlpha(0.95f);
        shimmer.setTranslationX(-420f);
        ObjectAnimator sweep = ObjectAnimator.ofFloat(shimmer, View.TRANSLATION_X, -420f, 420f);
        sweep.setStartDelay(880);
        sweep.setDuration(720);
        sweep.setInterpolator(new AccelerateDecelerateInterpolator());
        trackAndStart(sweep);

        int[] nodeIds = {
                R.id.node_1, R.id.node_2, R.id.node_3,
                R.id.node_4, R.id.node_5, R.id.node_6
        };
        float[] drifts = {16f, -14f, -18f, 20f, -12f, 15f};
        for (int i = 0; i < nodeIds.length; i++) {
            View node = findViewById(nodeIds[i]);
            long delay = i * 180L;
            ObjectAnimator fade = ObjectAnimator.ofFloat(node, View.ALPHA, 0.2f, 0.85f);
            fade.setDuration(1100 + (i * 120L));
            fade.setStartDelay(delay);
            fade.setRepeatCount(ValueAnimator.INFINITE);
            fade.setRepeatMode(ValueAnimator.REVERSE);
            fade.setInterpolator(new AccelerateDecelerateInterpolator());
            trackAndStart(fade);

            ObjectAnimator drift = ObjectAnimator.ofFloat(node, View.TRANSLATION_Y, 0f, drifts[i]);
            drift.setDuration(2100 + (i * 150L));
            drift.setStartDelay(delay);
            drift.setRepeatCount(ValueAnimator.INFINITE);
            drift.setRepeatMode(ValueAnimator.REVERSE);
            drift.setInterpolator(new AccelerateDecelerateInterpolator());
            trackAndStart(drift);
        }

        ObjectAnimator fill = ObjectAnimator.ofFloat(progressFill, View.SCALE_X, 0f, 1f);
        fill.setStartDelay(450);
        fill.setDuration(DELAY_MS - 600);
        fill.setInterpolator(new AccelerateDecelerateInterpolator());
        trackAndStart(fill);
    }

    private void trackAndStart(Animator animator) {
        runningAnimators.add(animator);
        animator.start();
    }

    private boolean areAnimationsEnabled() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return ValueAnimator.areAnimatorsEnabled();
        }
        return true;
    }

    @SuppressWarnings("deprecation")
    private void overrideFadeTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                    OVERRIDE_TRANSITION_OPEN,
                    android.R.anim.fade_in,
                    android.R.anim.fade_out
            );
        } else {
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        }
    }
}
