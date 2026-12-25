package com.example.pawpoint.util;

import android.content.Context;

import com.example.pawpoint.R;
import com.example.pawpoint.data.Place;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Shared place details dialog used by Explore and the old A3 place lists. */
public final class PlaceDetailsDialog {

    private PlaceDetailsDialog() {
    }

    public static void show(Context context, Place p) {
        String hours = context.getString(p.isOpen24() ? R.string.hours_24 : R.string.hours_regular);
        StringBuilder msg = new StringBuilder();
        msg.append(context.getString(R.string.details_address,
                p.getAddress() == null ? "" : p.getAddress()));
        boolean hasPhone = GeoUtils.hasPhone(p);
        boolean hasWhatsApp = GeoUtils.hasWhatsApp(p);
        if (hasPhone) {
            msg.append("\n").append(context.getString(R.string.details_phone, p.getPhone()));
        }
        if (p.getWhatsapp() != null && !p.getWhatsapp().isEmpty()) {
            msg.append("\n").append(context.getString(R.string.details_whatsapp, p.getWhatsapp()));
        }
        if (!hasPhone && !hasWhatsApp) {
            msg.append("\n").append(context.getString(R.string.details_no_contact));
        }
        msg.append("\n").append(context.getString(R.string.details_hours, hours));
        if (p.getRating() > 0) {
            msg.append("\n").append(context.getString(R.string.details_rating,
                    String.valueOf(p.getRating())));
        }
        if (Place.SOURCE_SAMPLE.equals(p.getSource())) {
            msg.append("\n\n").append(context.getString(R.string.details_sample));
        } else if (Place.SOURCE_OSM.equals(p.getSource())) {
            msg.append("\n\n").append(context.getString(R.string.details_osm_source));
        }

        new MaterialAlertDialogBuilder(context)
                .setTitle(p.getName())
                .setMessage(msg.toString())
                .setPositiveButton(R.string.close, null)
                .show();
    }
}
