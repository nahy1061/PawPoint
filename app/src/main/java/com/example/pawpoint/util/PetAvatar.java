package com.example.pawpoint.util;

import android.graphics.Bitmap;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import com.example.pawpoint.R;
import com.example.pawpoint.data.local.PhotoStore;
import com.example.pawpoint.model.Pet;

/**
 * Shows a pet's own copied photo, else the bundled avatar for its type
 * (dog, cat, bird, rabbit or other).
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
        int fallback;
        if (Pet.TYPE_DOG.equalsIgnoreCase(type)) {
            fallback = R.drawable.avatar_dog;
        } else if (Pet.TYPE_CAT.equalsIgnoreCase(type)) {
            fallback = R.drawable.avatar_cat;
        } else if (Pet.TYPE_BIRD.equalsIgnoreCase(type)) {
            fallback = R.drawable.avatar_bird;
        } else if (Pet.TYPE_RABBIT.equalsIgnoreCase(type)) {
            fallback = R.drawable.avatar_rabbit;
        } else {
            fallback = R.drawable.avatar_other;
        }
        image.setImageResource(fallback);
        image.setVisibility(View.VISIBLE);
        initial.setVisibility(View.GONE);
    }
}
