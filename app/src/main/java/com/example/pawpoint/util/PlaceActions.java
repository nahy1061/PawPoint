package com.example.pawpoint.util;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import com.example.pawpoint.R;
import com.example.pawpoint.data.Place;

/** Implicit intents used by the places lists: call and directions. */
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

    /** Opens a maps app searching for the place. */
    public static void directions(Context context, Place place) {
        String query = place.getName() + ", " + (place.getAddress() == null ? "" : place.getAddress());
        start(context, new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(query))));
    }

    private static void start(Context context, Intent intent) {
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.no_app_found, Toast.LENGTH_SHORT).show();
        }
    }
}
