package com.example.pawpoint.dialog;

import android.app.DatePickerDialog;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.example.pawpoint.R;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.local.PhotoStore;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.util.PetAvatar;
import com.example.pawpoint.util.PetAge;
import com.example.pawpoint.util.ReminderFormat;
import com.example.pawpoint.util.ReminderRules;
import com.example.pawpoint.util.SessionManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.IOException;
import java.util.Calendar;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Add / edit a pet in a dialog. Photos are copied into app-private storage first,
 * so picked gallery images do not need long-term permissions.
 */
public class PetEditDialogFragment extends DialogFragment {

    public static final String RESULT_KEY = "pet_edit_result";
    private static final String ARG_PET_ID = "pet_id";

    private long petId = -1;
    private Pet existing;
    private String uid = "";
    private String selectedBirthDate = "";
    private String pendingPhoto = "";
    private boolean pendingPhotoIsNew = false;
    private boolean saved = false;
    private boolean dismissed = false;

    private File cameraFile;
    private Uri cameraUri;

    private AlertDialog alertDialog;
    private ImageView imgPhoto;
    private TextView tvInitial;
    private TextView tvBirthDate;
    private TextView btnClearBirth;
    private View btnRemovePhoto;
    private TextInputLayout tilName;
    private TextInputLayout tilBreed;
    private TextInputEditText etName;
    private TextInputEditText etBreed;
    private Spinner spinnerType;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    importPhotoInBackground(uri, null);
                }
            });

    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), ok -> {
                File file = cameraFile;
                cameraFile = null;
                cameraUri = null;
                if (ok && file != null) {
                    importPhotoInBackground(null, file);
                } else if (file != null) {
                    PhotoStore.deleteTempFile(file);
                }
            });

    public static PetEditDialogFragment newInstance(long petId) {
        PetEditDialogFragment fragment = new PetEditDialogFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_PET_ID, petId);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            petId = getArguments().getLong(ARG_PET_ID, -1);
        }
        uid = new SessionManager(requireContext()).getUid();
        if (petId > 0) {
            existing = DBHelper.getInstance(requireContext()).getPet(petId, uid);
        }
        if (existing != null) {
            selectedBirthDate = existing.getBirthDate();
            pendingPhoto = existing.getPhotoUri();
        }
    }

    @NonNull
    @Override
    public android.app.Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Context context = requireContext();
        if (petId > 0 && existing == null) {
            return new MaterialAlertDialogBuilder(context)
                    .setTitle(R.string.title_pet_details)
                    .setMessage(R.string.pet_not_found)
                    .setPositiveButton(android.R.string.ok, (d, w) -> dismiss())
                    .create();
        }

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_pet, null);
        imgPhoto = view.findViewById(R.id.img_pet_photo);
        tvInitial = view.findViewById(R.id.tv_pet_initial);
        tilName = view.findViewById(R.id.til_pet_name);
        tilBreed = view.findViewById(R.id.til_pet_breed);
        etName = view.findViewById(R.id.et_pet_name);
        etBreed = view.findViewById(R.id.et_pet_breed);
        spinnerType = view.findViewById(R.id.spinner_pet_type);
        tvBirthDate = view.findViewById(R.id.tv_birth_date);
        btnClearBirth = view.findViewById(R.id.btn_clear_birth);
        btnRemovePhoto = view.findViewById(R.id.btn_remove_photo);

        etName.setFilters(new InputFilter[]{new InputFilter.LengthFilter(50)});
        etBreed.setFilters(new InputFilter[]{new InputFilter.LengthFilter(50)});

        ArrayAdapter<CharSequence> typeAdapter = ArrayAdapter.createFromResource(context,
                R.array.pet_types, android.R.layout.simple_spinner_item);
        typeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerType.setAdapter(typeAdapter);
        spinnerType.setOnItemSelectedListener(new SimpleItemSelectedListener() {
            @Override
            public void onItemSelected() {
                renderAvatar();
            }
        });

        if (existing != null) {
            etName.setText(existing.getName());
            etBreed.setText(existing.getBreed());
            selectType(existing.getType());
        }
        updateBirthLabel();
        renderAvatar();

        view.findViewById(R.id.btn_pick_gallery).setOnClickListener(v -> {
            try {
                galleryLauncher.launch("image/*");
            } catch (RuntimeException e) {
                Toast.makeText(requireContext(), R.string.pet_photo_error, Toast.LENGTH_SHORT).show();
            }
        });
        view.findViewById(R.id.btn_take_photo).setOnClickListener(v -> openCamera());
        btnRemovePhoto.setOnClickListener(v -> removePhoto());
        tvBirthDate.setOnClickListener(v -> showBirthDatePicker());
        btnClearBirth.setOnClickListener(v -> {
            selectedBirthDate = "";
            updateBirthLabel();
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(existing == null ? R.string.add_pet : R.string.edit_pet)
                .setView(view)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        alertDialog = dialog;
        return dialog;
    }

    @Override
    public void onStart() {
        super.onStart();
        if (alertDialog != null && etName != null) {
            // Keep the dialog open when a field has an error.
            alertDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> save());
        }
    }

    private void selectType(String type) {
        String[] types = getResources().getStringArray(R.array.pet_types);
        for (int i = 0; i < types.length; i++) {
            if (types[i].equalsIgnoreCase(type)) {
                spinnerType.setSelection(i);
                return;
            }
        }
        spinnerType.setSelection(types.length - 1);
    }

    private String selectedType() {
        Object item = spinnerType == null ? null : spinnerType.getSelectedItem();
        return item == null ? Pet.TYPE_OTHER : item.toString();
    }

    private void renderAvatar() {
        if (imgPhoto == null || tvInitial == null) {
            return;
        }
        String name = etName == null || etName.getText() == null
                ? "" : etName.getText().toString().trim();
        String initial = name.isEmpty()
                ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
        PetAvatar.bind(imgPhoto, tvInitial, pendingPhoto, selectedType(), initial);
        if (btnRemovePhoto != null) {
            btnRemovePhoto.setVisibility(pendingPhoto.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    private void openCamera() {
        try {
            Context context = requireContext();
            cameraFile = PhotoStore.createCameraFile(context);
            cameraUri = PhotoStore.contentUriFor(context, cameraFile);
            cameraLauncher.launch(cameraUri);
        } catch (IOException | RuntimeException e) {
            if (cameraFile != null) {
                PhotoStore.deleteTempFile(cameraFile);
                cameraFile = null;
                cameraUri = null;
            }
            Toast.makeText(requireContext(), R.string.pet_photo_error, Toast.LENGTH_SHORT).show();
        }
    }

    private void importPhotoInBackground(@Nullable Uri galleryUri, @Nullable File sourceFile) {
        final Context app = requireContext().getApplicationContext();
        Callable<String> task;
        if (sourceFile != null) {
            File temp = sourceFile;
            task = () -> {
                try {
                    return PhotoStore.importFromFile(app, temp);
                } finally {
                    PhotoStore.deleteTempFile(temp);
                }
            };
        } else {
            task = () -> PhotoStore.importFromUri(app, galleryUri);
        }
        io.execute(() -> {
            try {
                String path = task.call();
                mainHandler.post(() -> applyImportedPhoto(app, path));
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (isAdded() && !dismissed) {
                        Toast.makeText(requireContext(), R.string.pet_photo_error,
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private void applyImportedPhoto(Context app, String path) {
        if (saved || dismissed || !isAdded()) {
            PhotoStore.deleteOwnedPhoto(app, path);
            return;
        }
        if (pendingPhotoIsNew && !pendingPhoto.isEmpty()) {
            PhotoStore.deleteOwnedPhoto(app, pendingPhoto);
        }
        pendingPhoto = path;
        pendingPhotoIsNew = true;
        renderAvatar();
    }

    private void removePhoto() {
        if (pendingPhotoIsNew && !pendingPhoto.isEmpty()) {
            PhotoStore.deleteOwnedPhoto(requireContext().getApplicationContext(), pendingPhoto);
        }
        pendingPhoto = "";
        pendingPhotoIsNew = false;
        renderAvatar();
    }

    private void showBirthDatePicker() {
        Context context = getContext();
        if (context == null) {
            return;
        }
        Calendar initial = Calendar.getInstance();
        long parsed = PetAge.parseBirthDate(selectedBirthDate);
        if (parsed > 0) {
            initial.setTimeInMillis(parsed);
        }
        DatePickerDialog picker = new DatePickerDialog(context, (pickerView, year, month, day) -> {
            Calendar chosen = Calendar.getInstance();
            chosen.clear();
            chosen.set(year, month, day, 12, 0, 0);
            selectedBirthDate = PetAge.formatBirthDate(chosen.getTimeInMillis());
            updateBirthLabel();
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH),
                initial.get(Calendar.DAY_OF_MONTH));
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        picker.show();
    }

    private void updateBirthLabel() {
        if (tvBirthDate == null) {
            return;
        }
        if (selectedBirthDate.isEmpty()) {
            tvBirthDate.setText(R.string.pet_birth_date_none);
        } else {
            long parsed = PetAge.parseBirthDate(selectedBirthDate);
            String date = parsed > 0 ? ReminderFormat.shortDate(requireContext(), parsed)
                    : selectedBirthDate;
            tvBirthDate.setText(date);
        }
        if (btnClearBirth != null) {
            btnClearBirth.setVisibility(selectedBirthDate.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    private void save() {
        Context context = getContext();
        if (context == null || spinnerType == null) {
            return;
        }
        tilName.setError(null);
        tilBreed.setError(null);

        String name = etName.getText() == null ? "" : etName.getText().toString().trim();
        String breed = etBreed.getText() == null ? "" : etBreed.getText().toString().trim();
        if (name.isEmpty() || name.length() > 50) {
            tilName.setError(context.getString(R.string.error_pet_name));
            return;
        }
        if (selectedBirthDate.length() > 10
                || (!selectedBirthDate.isEmpty() && PetAge.parseBirthDate(selectedBirthDate) <= 0)) {
            Toast.makeText(context, R.string.error_pet_birth_date, Toast.LENGTH_SHORT).show();
            return;
        }
        long birthMillis = PetAge.parseBirthDate(selectedBirthDate);
        if (birthMillis > 0 && ReminderRules.startOfDay(birthMillis)
                > ReminderRules.startOfDay(System.currentTimeMillis())) {
            Toast.makeText(context, R.string.error_pet_birth_date, Toast.LENGTH_SHORT).show();
            return;
        }

        DBHelper db = DBHelper.getInstance(context);
        Pet pet = existing == null ? new Pet() : existing;
        String oldPhoto = existing == null ? "" : existing.getPhotoUri();
        pet.setName(name);
        pet.setType(selectedType());
        pet.setBreed(breed);
        pet.setBirthDate(selectedBirthDate);
        pet.setPhotoUri(pendingPhoto);
        pet.setOwnerUid(uid);
        pet.setUpdatedAt(System.currentTimeMillis());

        boolean ok;
        if (existing == null) {
            ok = db.insertPet(pet) >= 0;
        } else {
            ok = db.updatePet(pet) > 0;
        }
        if (!ok) {
            Toast.makeText(context, R.string.error_save_changed, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!oldPhoto.isEmpty() && !oldPhoto.equals(pendingPhoto)) {
            PhotoStore.deleteOwnedPhoto(context.getApplicationContext(), oldPhoto);
        }
        saved = true;
        Toast.makeText(context, R.string.pet_saved, Toast.LENGTH_SHORT).show();
        if (getParentFragmentManager() != null) {
            getParentFragmentManager().setFragmentResult(RESULT_KEY, new Bundle());
        }
        dismiss();
    }

    @Override
    public void onDismiss(@NonNull android.content.DialogInterface dialog) {
        dismissed = true;
        Context context = getContext();
        if (!saved && context != null) {
            Context app = context.getApplicationContext();
            if (pendingPhotoIsNew && !pendingPhoto.isEmpty()) {
                PhotoStore.deleteOwnedPhoto(app, pendingPhoto);
            }
            if (cameraFile != null) {
                PhotoStore.deleteTempFile(cameraFile);
                cameraFile = null;
            }
        }
        super.onDismiss(dialog);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    /** Small adapter to avoid implementing the empty methods every time. */
    private abstract static class SimpleItemSelectedListener
            implements android.widget.AdapterView.OnItemSelectedListener {
        @Override
        public void onItemSelected(android.widget.AdapterView<?> parent, View view,
                                   int position, long id) {
            onItemSelected();
        }

        @Override
        public void onNothingSelected(android.widget.AdapterView<?> parent) {
        }

        public abstract void onItemSelected();
    }
}
