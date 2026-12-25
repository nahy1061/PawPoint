package com.example.pawpoint.util;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.example.pawpoint.R;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.Place;
import com.example.pawpoint.data.repo.SyncRepository;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Add / edit dialog for a place (Stage 3 adds optional WhatsApp). */
public final class PlaceDialog {

    private PlaceDialog() {
    }

    /**
     * @param existing        the place to edit, or null to add a new one
     * @param defaultCategory category pre-selected when adding (Place.VET, SHOP or SHELTER)
     * @param onSaved         called after the place was saved so the list can reload
     */
    public static void show(Context context, @Nullable Place existing, String defaultCategory,
                            Runnable onSaved) {
        // Only the owner can edit a user-added place. Sample and OpenStreetMap rows are read-only.
        if (existing != null
                && !existing.isOwnedBy(new SessionManager(context).getUid())) {
            Toast.makeText(context, R.string.error_place_not_owner, Toast.LENGTH_SHORT).show();
            return;
        }
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_place, null);
        TextInputLayout tilName = view.findViewById(R.id.til_place_name);
        TextInputLayout tilAddress = view.findViewById(R.id.til_place_address);
        TextInputLayout tilPhone = view.findViewById(R.id.til_place_phone);
        TextInputLayout tilWhatsApp = view.findViewById(R.id.til_place_whatsapp);
        TextInputEditText etName = view.findViewById(R.id.et_place_name);
        TextInputEditText etAddress = view.findViewById(R.id.et_place_address);
        TextInputEditText etPhone = view.findViewById(R.id.et_place_phone);
        TextInputEditText etWhatsApp = view.findViewById(R.id.et_place_whatsapp);
        Spinner spinner = view.findViewById(R.id.spinner_category);
        CheckBox cbOpen24 = view.findViewById(R.id.cb_open24);

        spinner.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_spinner_dropdown_item,
                context.getResources().getStringArray(R.array.category_labels)));

        if (existing != null) {
            etName.setText(existing.getName());
            etAddress.setText(existing.getAddress());
            etPhone.setText(existing.getPhone());
            etWhatsApp.setText(existing.getWhatsapp());
            spinner.setSelection(Place.categoryIndex(existing.getCategory()));
            cbOpen24.setChecked(existing.isOpen24());
        } else {
            spinner.setSelection(Place.categoryIndex(defaultCategory));
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(existing == null ? R.string.add_place : R.string.edit_place)
                .setView(view)
                .setPositiveButton(R.string.save, null) // set below so the dialog stays open on errors
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            tilName.setError(null);
            tilAddress.setError(null);
            tilPhone.setError(null);
            tilWhatsApp.setError(null);

            String name = UiUtils.text(etName);
            String address = UiUtils.text(etAddress);
            String phone = UiUtils.text(etPhone);
            String whatsapp = UiUtils.text(etWhatsApp);

            boolean ok = true;
            if (!Validators.isValidName(name)) {
                tilName.setError(context.getString(R.string.error_place_name));
                ok = false;
            }
            if (address.isEmpty()) {
                tilAddress.setError(context.getString(R.string.error_place_address));
                ok = false;
            }
            if (!Validators.isValidOptionalPhone(phone)) {
                tilPhone.setError(context.getString(R.string.error_phone));
                ok = false;
            }
            if (!Validators.isValidOptionalPhone(whatsapp)) {
                tilWhatsApp.setError(context.getString(R.string.error_whatsapp));
                ok = false;
            }
            if (!ok) {
                return;
            }

            DBHelper db = DBHelper.getInstance(context);
            Place p = existing != null ? existing : new Place();
            p.setName(name);
            p.setAddress(address);
            p.setPhone(phone);
            p.setWhatsapp(whatsapp);
            p.setCategory(Place.CATEGORIES[spinner.getSelectedItemPosition()]);
            p.setOpen24(cbOpen24.isChecked());
            if (existing == null) {
                p.setUserAdded(true);
                p.setSource(Place.SOURCE_USER);
                p.setOwnerUid(new SessionManager(context).getUid());
                p.setUpdatedAt(System.currentTimeMillis());
                // Coordinates come from the map pin in Stage 4.
                p.setLat(0);
                p.setLng(0);
                db.insertPlace(p);
            } else {
                // Stage 2: bump updatedAt so the sync knows this row changed.
                p.setUpdatedAt(System.currentTimeMillis());
                db.updatePlace(p);
            }
            Toast.makeText(context, R.string.place_saved, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            if (onSaved != null) {
                onSaved.run();
            }
            // Upload the change and refresh public places in the background.
            SyncRepository.syncIfSignedIn(context);
        });
    }
}
