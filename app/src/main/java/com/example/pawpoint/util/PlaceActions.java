package com.example.pawpoint.util;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import com.example.pawpoint.R;
import com.example.pawpoint.data.Place;

/** Implicit intents used by the places lists: call, WhatsApp and directions. */
public final class PlaceActions {

    private PlaceActions() {
    }

    /** Opens the dialer (no permission needed because the user presses the call button). */
    public static void call(Context context, Place place) {
        String phone = place.getPhone();
        if (phone == null || phone.trim().isEmpty()) {
            Toast.makeText(context, R.string.no_phone, Toast.LENGTH_SHORT).show();
            return;
        }
        start(context, new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone.trim()))));
    }

    /**
     * Opens a WhatsApp chat using the saved WhatsApp number, or the normal phone number
     * when no separate WhatsApp number was saved.
     */
    public static void whatsApp(Context context, Place place) {
        String raw = place.getWhatsapp();
        if (raw == null || raw.trim().isEmpty()) {
            raw = place.getPhone();
        }
        String digits = GeoUtils.whatsappDigits(raw);
        if (digits.isEmpty()) {
            Toast.makeText(context, R.string.no_whatsapp, Toast.LENGTH_SHORT).show();
            return;
        }
        start(context, new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + digits)));
    }

    /** Opens a maps app using coordinates when we have them, otherwise the name + address. */
    public static void directions(Context context, Place place) {
        Uri uri;
        if (place.hasCoordinates()) {
            String label = Uri.encode(place.getName() == null ? "" : place.getName());
            uri = Uri.parse("geo:" + place.getLat() + "," + place.getLng() + "?q="
                    + place.getLat() + "," + place.getLng() + "(" + label + ")");
        } else {
            String query = place.getName() + ", "
                    + (place.getAddress() == null ? "" : place.getAddress());
            uri = Uri.parse("geo:0,0?q=" + Uri.encode(query));
        }
        start(context, new Intent(Intent.ACTION_VIEW, uri));
    }

    private static void start(Context context, Intent intent) {
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.no_app_found, Toast.LENGTH_SHORT).show();
        }
    }
}
