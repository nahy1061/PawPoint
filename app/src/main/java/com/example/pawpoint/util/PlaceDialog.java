package com.example.pawpoint.util;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.example.pawpoint.R;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.Place;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.data.repo.SyncRepository;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

/** Add / edit dialog for a place (Stage 3 adds optional WhatsApp, Stage 4 adds a map pin). */
public final class PlaceDialog {

    private static final double PAKISTAN_LAT = 30.3753;
    private static final double PAKISTAN_LNG = 69.3451;
    private static final double COUNTRY_ZOOM = 5.0;
    private static final double PICK_ZOOM = 15.0;

    private PlaceDialog() {
    }

    /**
     * @param existing        the place to edit, or null to add a new one
     * @param defaultCategory category pre-selected when adding (Place.VET, SHOP or SHELTER)
     * @param onSaved         called after the place was saved so the list can reload
     */
    public static void show(Context context, @Nullable Place existing, String defaultCategory,
                            Runnable onSaved) {
        show(context, existing, defaultCategory, null, onSaved);
    }

    /**
     * Stage 5 overload: defaultCity is the city currently being browsed in Explore
     * (or null to use the detected city). It is only used for a new place without a pin.
     */
    public static void show(Context context, @Nullable Place existing, String defaultCategory,
                            @Nullable String defaultCity, Runnable onSaved) {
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
        TextView tvLocation = view.findViewById(R.id.tv_place_location);
        View btnPickLocation = view.findViewById(R.id.btn_pick_location);

        // The map pin is optional. 0,0 means "not set" (same convention as Place).
        final boolean[] hasPicked = {existing != null && existing.hasCoordinates()};
        final double[] pickedLat = {existing == null ? 0 : existing.getLat()};
        final double[] pickedLng = {existing == null ? 0 : existing.getLng()};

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
        updateLocationLabel(context, tvLocation, hasPicked[0], pickedLat[0], pickedLng[0]);

        btnPickLocation.setOnClickListener(v -> openMapPicker(context, hasPicked, pickedLat, pickedLng,
                tvLocation));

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
            p.setLat(hasPicked[0] ? pickedLat[0] : 0);
            p.setLng(hasPicked[0] ? pickedLng[0] : 0);
            // Remember the browsed or detected city for a place without a map pin.
            // Pinned places are filtered by their actual coordinates and radius instead.
            if (p.getCity() == null || p.getCity().trim().isEmpty()) {
                String fallback = CityCoords.normalize(defaultCity);
                if (fallback == null) {
                    fallback = new AppPrefs(context).getDetectedCity();
                }
                if (fallback != null) {
                    p.setCity(fallback);
                }
            }
            boolean hasPin = hasPicked[0];
            if (existing == null) {
                p.setUserAdded(true);
                p.setSource(Place.SOURCE_USER);
                p.setOwnerUid(new SessionManager(context).getUid());
                p.setUpdatedAt(System.currentTimeMillis());
                db.insertPlace(p);
            } else {
                // Stage 2: bump updatedAt so the sync knows this row changed.
                p.setUpdatedAt(System.currentTimeMillis());
                db.updatePlace(p);
            }
            Toast.makeText(context,
                    hasPin ? R.string.place_saved : R.string.place_saved_no_pin,
                    Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            if (onSaved != null) {
                onSaved.run();
            }
            // Upload the change and refresh public places in the background.
            SyncRepository.syncIfSignedIn(context);
        });
    }

    private static void updateLocationLabel(Context context, TextView label, boolean hasPicked,
                                            double lat, double lng) {
        label.setText(hasPicked
                ? context.getString(R.string.place_location_set, lat, lng)
                : context.getString(R.string.place_location_none));
    }

    /**
     * Shows a small draggable map. The pin sits in the middle; when the user confirms,
     * the centre of the map becomes the place's saved latitude/longitude.
     */
    private static void openMapPicker(Context context, boolean[] hasPicked, double[] pickedLat,
                                     double[] pickedLng, TextView locationLabel) {
        View pickerView = LayoutInflater.from(context).inflate(R.layout.dialog_map_picker, null);
        MapView pickerMap = pickerView.findViewById(R.id.picker_map);

        double[] center = pickerCenter(context, hasPicked[0], pickedLat[0], pickedLng[0]);
        boolean hasStart = center != null;
        if (!hasStart) {
            center = new double[]{PAKISTAN_LAT, PAKISTAN_LNG};
        }
        pickerMap.setTileSource(OsmTileSource.get());
        pickerMap.setTilesScaledToDpi(true);
        pickerMap.setMultiTouchControls(true);
        pickerMap.setBuiltInZoomControls(false);
        pickerMap.setMinZoomLevel(COUNTRY_ZOOM);
        pickerMap.setMaxZoomLevel(19.0);
        pickerMap.getController().setZoom(hasStart ? PICK_ZOOM : COUNTRY_ZOOM);
        pickerMap.getController().setCenter(new GeoPoint(center[0], center[1]));

        AlertDialog picker = new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.map_picker_title)
                .setView(pickerView)
                .setPositiveButton(R.string.use_this_location, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        picker.show();
        pickerMap.onResume();

        picker.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            GeoPoint middle = (GeoPoint) pickerMap.getMapCenter();
            hasPicked[0] = true;
            pickedLat[0] = middle.getLatitude();
            pickedLng[0] = middle.getLongitude();
            updateLocationLabel(context, locationLabel, true, pickedLat[0], pickedLng[0]);
            picker.dismiss();
        });
        picker.setOnDismissListener(d -> {
            pickerMap.onPause();
            pickerMap.onDetach();
        });
    }

    /**
     * Picker start point: an existing pin, else a recent phone fix (only if permission is
     * already granted), else the detected city centre. Null means no location yet; the
     * picker then opens at the country level instead of guessing a preset city.
     */
    private static double[] pickerCenter(Context context, boolean hasPicked, double pickedLat,
                                         double pickedLng) {
        if (hasPicked && (pickedLat != 0 || pickedLng != 0)) {
            return new double[]{pickedLat, pickedLng};
        }
        double[] lastKnown = LocationHelper.getLastKnown(context);
        if (lastKnown != null && LocationHelper.isValidFix(lastKnown[0], lastKnown[1])) {
            return lastKnown;
        }
        CityCoords.Coords city = CityCoords.find(new AppPrefs(context).getDetectedCity());
        return city == null ? null : new double[]{city.lat, city.lng};
    }
}
