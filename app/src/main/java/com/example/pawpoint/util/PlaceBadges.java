package com.example.pawpoint.util;

import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.pawpoint.R;
import com.example.pawpoint.data.Place;

/**
 * Colours the small tags on place cards. Each tag has a soft background and a matching
 * readable ink. Interactive controls (tabs, chips, buttons) stay green; only these badges
 * use the gentle accent colours.
 */
public final class PlaceBadges {

    private PlaceBadges() {
    }

    /** Category tag + icon: Vet = mint, Pet shop = peach, Shelter = rose. */
    public static void bindCategory(TextView badge, ImageView icon, String category) {
        int iconRes;
        int labelRes;
        int backgroundRes;
        int textColorRes;

        if (Place.SHOP.equals(category)) {
            iconRes = R.drawable.ic_store;
            labelRes = R.string.category_shop;
            backgroundRes = R.drawable.bg_chip_peach;
            textColorRes = R.color.pp_peach_text;
        } else if (Place.SHELTER.equals(category)) {
            iconRes = R.drawable.ic_home;
            labelRes = R.string.category_shelter;
            backgroundRes = R.drawable.bg_chip_rose;
            textColorRes = R.color.pp_rose_text;
        } else {
            iconRes = R.drawable.ic_vet;
            labelRes = R.string.category_vet;
            backgroundRes = R.drawable.bg_chip;
            textColorRes = R.color.pp_mint_text;
        }

        if (icon != null) {
            icon.setImageResource(iconRes);
            icon.setColorFilter(ContextCompat.getColor(icon.getContext(), R.color.pp_mint_text));
        }
        if (badge != null) {
            badge.setText(labelRes);
            badge.setBackgroundResource(backgroundRes);
            badge.setTextColor(ContextCompat.getColor(badge.getContext(), textColorRes));
        }
    }

    /** Source tag: OSM = sage, Sample = peach, user-added places have no source tag. */
    public static void bindSource(TextView badge, String source) {
        if (badge == null) {
            return;
        }
        if (Place.SOURCE_OSM.equals(source)) {
            badge.setVisibility(View.VISIBLE);
            badge.setText(R.string.label_osm);
            badge.setBackgroundResource(R.drawable.bg_chip_sage);
            badge.setTextColor(ContextCompat.getColor(badge.getContext(), R.color.pp_sage_text));
        } else if (Place.SOURCE_SAMPLE.equals(source)) {
            badge.setVisibility(View.VISIBLE);
            badge.setText(R.string.label_sample);
            badge.setBackgroundResource(R.drawable.bg_chip_peach);
            badge.setTextColor(ContextCompat.getColor(badge.getContext(), R.color.pp_peach_text));
        } else {
            badge.setVisibility(View.GONE);
        }
    }

    /** 24-hour tag: warm honey, easy to notice without shouting. */
    public static void bind24h(TextView badge) {
        if (badge == null) {
            return;
        }
        badge.setBackgroundResource(R.drawable.bg_chip_sun);
        badge.setTextColor(ContextCompat.getColor(badge.getContext(), R.color.pp_sun_text));
    }
}
