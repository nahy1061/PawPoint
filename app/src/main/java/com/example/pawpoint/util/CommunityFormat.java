package com.example.pawpoint.util;

import android.content.Context;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;

import com.example.pawpoint.R;
import com.example.pawpoint.model.Pet;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Stage 8: small display helpers shared by Community adapters and screens. */
public final class CommunityFormat {

    private CommunityFormat() {
    }

    @StringRes
    public static int categoryLabelRes(String category) {
        if (CommunityRules.CATEGORY_QUESTIONS.equals(category)) {
            return R.string.community_tab_questions;
        }
        if (CommunityRules.CATEGORY_EXPERIENCES.equals(category)) {
            return R.string.community_tab_experiences;
        }
        if (CommunityRules.CATEGORY_ADOPTION.equals(category)) {
            return R.string.community_tab_adoption;
        }
        return R.string.community_tab_advice;
    }

    /** Soft tag background for a category: each category gets its own colour. */
    @DrawableRes
    public static int categoryBackgroundRes(String category) {
        if (CommunityRules.CATEGORY_QUESTIONS.equals(category)) {
            return R.drawable.bg_chip_sun;
        }
        if (CommunityRules.CATEGORY_EXPERIENCES.equals(category)) {
            return R.drawable.bg_chip_peach;
        }
        if (CommunityRules.CATEGORY_ADOPTION.equals(category)) {
            return R.drawable.bg_chip_rose;
        }
        return R.drawable.bg_chip_sage;
    }

    @ColorRes
    public static int categoryTextColorRes(String category) {
        if (CommunityRules.CATEGORY_QUESTIONS.equals(category)) {
            return R.color.pp_sun_text;
        }
        if (CommunityRules.CATEGORY_EXPERIENCES.equals(category)) {
            return R.color.pp_peach_text;
        }
        if (CommunityRules.CATEGORY_ADOPTION.equals(category)) {
            return R.color.pp_rose_text;
        }
        return R.color.pp_sage_text;
    }

    /** Applies the category's tag colour to a TextView used as a badge. */
    public static void applyCategoryTag(TextView view, String category) {
        if (view == null) {
            return;
        }
        view.setBackgroundResource(categoryBackgroundRes(category));
        view.setTextColor(ContextCompat.getColor(view.getContext(),
                categoryTextColorRes(category)));
    }

    @StringRes
    public static int petLabelRes(String petType) {
        if (Pet.TYPE_DOG.equals(petType)) {
            return R.string.community_pet_dog;
        }
        if (Pet.TYPE_CAT.equals(petType)) {
            return R.string.community_pet_cat;
        }
        if (Pet.TYPE_BIRD.equals(petType)) {
            return R.string.community_pet_bird;
        }
        if (Pet.TYPE_RABBIT.equals(petType)) {
            return R.string.community_pet_rabbit;
        }
        if (Pet.TYPE_OTHER.equals(petType)) {
            return R.string.community_pet_other;
        }
        return R.string.community_pet_general;
    }

    public static String authorCity(Context context, String username, String city) {
        return context.getString(R.string.community_author_line,
                username == null ? "" : username, city == null ? "" : city);
    }

    public static String petCity(Context context, String petType, String city) {
        String pet = context.getString(petLabelRes(petType));
        return context.getString(R.string.community_author_line, pet,
                city == null ? "" : city);
    }

    public static String likeCount(Context context, int count) {
        int safe = Math.max(0, count);
        if (safe == 0) {
            return context.getString(R.string.community_likes_count, 0);
        }
        if (safe == 1) {
            return context.getString(R.string.community_likes_one);
        }
        return context.getString(R.string.community_likes_count, safe);
    }

    /** Short relative time for fresh posts, then a simple date. */
    public static String timeAgo(Context context, long createdAt, long now) {
        long diff = Math.max(0L, now - createdAt);
        long minute = 60L * 1000L;
        long hour = 60L * minute;
        long day = 24L * hour;
        if (diff < minute) {
            return context.getString(R.string.community_time_just_now);
        }
        if (diff < hour) {
            return context.getString(R.string.community_time_minutes,
                    (int) (diff / minute));
        }
        if (diff < day) {
            return context.getString(R.string.community_time_hours,
                    (int) (diff / hour));
        }
        if (diff < 7L * day) {
            return context.getString(R.string.community_time_days,
                    (int) (diff / day));
        }
        return new SimpleDateFormat("d MMM yyyy", Locale.getDefault())
                .format(new Date(createdAt));
    }
}
