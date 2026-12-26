package com.example.pawpoint.util;

import android.graphics.Bitmap;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import com.example.pawpoint.R;
import com.example.pawpoint.data.local.PhotoStore;
import com.example.pawpoint.model.Pet;

/**
 * Shows a pet's own copied photo, else the bundled dog/cat avatar,
 * else the pet's initial (docs/DESIGN.md).
 */
public final class PetAvatar {

    private PetAvatar() {
    }

    public static void bind(ImageView image, TextView initial, Pet pet) {
        bind(image, initial, pet.getPhotoUri(), pet.getType(), pet.getInitial());
    }

    public static void bind(ImageView image, TextView initial, String photoPath,
                            String type, String initialText) {
        Bitmap bitmap = PhotoStore.loadFromPath(photoPath, 256);
        if (bitmap != null) {
            image.setImageBitmap(bitmap);
            image.setVisibility(View.VISIBLE);
            initial.setVisibility(View.GONE);
            return;
        }
        image.setImageDrawable(null);
        if (Pet.TYPE_DOG.equalsIgnoreCase(type)) {
            image.setImageResource(R.drawable.avatar_dog);
            image.setVisibility(View.VISIBLE);
            initial.setVisibility(View.GONE);
        } else if (Pet.TYPE_CAT.equalsIgnoreCase(type)) {
            image.setImageResource(R.drawable.avatar_cat);
            image.setVisibility(View.VISIBLE);
            initial.setVisibility(View.GONE);
        } else {
            image.setVisibility(View.GONE);
            String letter = initialText == null || initialText.trim().isEmpty()
                    ? "?" : initialText.trim().substring(0, 1).toUpperCase();
            initial.setText(letter);
            initial.setVisibility(View.VISIBLE);
        }
    }
}
