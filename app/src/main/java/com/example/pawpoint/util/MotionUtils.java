package com.example.pawpoint.util;

import android.content.Context;
import android.provider.Settings;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;

import com.example.pawpoint.R;

/**
 * Stage 9: tiny motion helpers. Every animation checks the phone's animator
 * duration scale first, so motion is skipped when system animations are off
 * (DESIGN.md: "Turn off when system animations are disabled").
 */
public final class MotionUtils {

    private MotionUtils() {
    }

    /**
     * Pure rule: animations run only when the animator duration scale is above
     * zero. Kept separate from Android so it can be unit tested.
     */
    public static boolean animationsEnabled(float animatorDurationScale) {
        return animatorDurationScale > 0f;
    }

    /** Reads the phone's animator duration scale; unreadable values count as enabled. */
    public static boolean animationsEnabled(Context context) {
        try {
            float scale = Settings.Global.getFloat(context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            return animationsEnabled(scale);
        } catch (Exception e) {
            return true;
        }
    }

    /** Small heart pop on a like icon. No-op when the icon is null or motion is off. */
    public static void popHeart(View view) {
        if (view == null || !animationsEnabled(view.getContext())) {
            return;
        }
        view.clearAnimation();
        Animation pop = AnimationUtils.loadAnimation(view.getContext(), R.anim.heart_pop);
        view.startAnimation(pop);
    }
}
