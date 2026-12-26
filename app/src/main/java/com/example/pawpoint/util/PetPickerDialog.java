package com.example.pawpoint.util;

import android.content.Context;
import android.widget.Toast;

import com.example.pawpoint.R;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.model.Pet;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

/** Small chooser used by Home quick actions when the user has at least one pet. */
public final class PetPickerDialog {

    public interface Listener {
        void onPetPicked(Pet pet);
    }

    private PetPickerDialog() {
    }

    /**
     * Shows the owner's pets. When there are none, tells the user and runs onNoPets.
     */
    public static void show(Context context, String uid, Runnable onNoPets, Listener listener) {
        List<Pet> pets = DBHelper.getInstance(context).getPets(uid);
        if (pets.isEmpty()) {
            Toast.makeText(context, R.string.pick_pet_empty, Toast.LENGTH_SHORT).show();
            if (onNoPets != null) {
                onNoPets.run();
            }
            return;
        }
        String[] names = new String[pets.size()];
        for (int i = 0; i < pets.size(); i++) {
            names[i] = pets.get(i).getName();
        }
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.pick_pet_title)
                .setItems(names, (dialog, which) -> {
                    if (listener != null && which >= 0 && which < pets.size()) {
                        listener.onPetPicked(pets.get(which));
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
