package com.example.pawpoint.fragment;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.PetDetailActivity;
import com.example.pawpoint.R;
import com.example.pawpoint.adapter.ReminderAdapter;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.local.PhotoStore;
import com.example.pawpoint.model.Reminder;
import com.example.pawpoint.notify.NotificationHelper;
import com.example.pawpoint.notify.ReminderScheduler;
import com.example.pawpoint.util.NetworkUtils;
import com.example.pawpoint.util.OcrConfirmDialog;
import com.example.pawpoint.util.ReminderDialog;
import com.example.pawpoint.util.ReminderFormat;
import com.example.pawpoint.util.ReminderRules;
import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.SwipeToDelete;
import com.example.pawpoint.util.VaccineCardParser;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Reminders tab for one pet: list, add/edit/delete, mark done, and scan a vaccine
 * card with offline ML Kit OCR. OCR dates always need confirmation by the user.
 */
public class RemindersFragment extends Fragment implements ReminderAdapter.Listener {

    private static final String TAG = "RemindersFragment";
    private static final String ARG_PET_ID = "pet_id";
    private static final String ARG_ACTION = "auto_action";

    public static RemindersFragment newInstance(long petId, String action) {
        RemindersFragment fragment = new RemindersFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_PET_ID, petId);
        if (action != null && !action.isEmpty()) {
            args.putString(ARG_ACTION, action);
        }
        fragment.setArguments(args);
        return fragment;
    }

    private long petId = -1;
    private String uid = "";
    private DBHelper db;
    private ReminderAdapter adapter;
    private RecyclerView recycler;
    private View stateContainer;
    private ProgressBar progress;
    private TextView stateTitle;
    private TextView stateMessage;
    private AppCompatButton retry;
    private TextView offlineNote;
    private TextView permissionNote;
    private View scanProgress;
    private View cardScan;
    private AppCompatButton btnAdd;
    private boolean ocrBusy = false;

    private File cameraFile;
    private Uri cameraUri;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private int loadToken = 0;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(),
                    granted -> updatePermissionNote());

    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), ok -> {
                File file = cameraFile;
                Uri uri = cameraUri;
                cameraFile = null;
                cameraUri = null;
                if (ok && uri != null) {
                    recognizeFromUri(uri, file);
                } else if (file != null) {
                    PhotoStore.deleteTempFile(file);
                }
            });

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    recognizeFromUri(uri, null);
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_reminders, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Bundle args = getArguments();
        if (args != null) {
            petId = args.getLong(ARG_PET_ID, -1);
            // Read the one-time quick action once, then forget it so rotation does not repeat it.
            String action = args.getString(ARG_ACTION, "");
            args.remove(ARG_ACTION);
            if (PetDetailActivity.ACTION_ADD_REMINDER.equals(action)) {
                view.post(this::openAddReminder);
            } else if (PetDetailActivity.ACTION_SCAN_CARD.equals(action)) {
                view.post(this::showScanChooser);
            }
        }
        db = DBHelper.getInstance(requireContext());
        uid = new SessionManager(requireContext()).getUid();

        recycler = view.findViewById(R.id.recycler_reminders);
        stateContainer = view.findViewById(R.id.state_container);
        progress = view.findViewById(R.id.progress_reminders);
        stateTitle = view.findViewById(R.id.tv_state_title);
        stateMessage = view.findViewById(R.id.tv_state_message);
        retry = view.findViewById(R.id.btn_retry);
        offlineNote = view.findViewById(R.id.tv_offline_note);
        permissionNote = view.findViewById(R.id.tv_permission_note);
        scanProgress = view.findViewById(R.id.scan_progress);
        cardScan = view.findViewById(R.id.card_scan);
        btnAdd = view.findViewById(R.id.btn_add_reminder);

        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ReminderAdapter(this);
        recycler.setAdapter(adapter);
        SwipeToDelete.attach(recycler, position -> {
            Reminder reminder = adapter.getItem(position);
            if (reminder != null) {
                onDelete(reminder);
            }
        });

        btnAdd.setOnClickListener(v -> openAddReminder());
        cardScan.setOnClickListener(v -> showScanChooser());
        permissionNote.setOnClickListener(v -> requestNotifications());
        retry.setOnClickListener(v -> loadReminders());
    }

    @Override
    public void onResume() {
        super.onResume();
        updatePermissionNote();
        loadReminders();
    }

    private boolean petExists() {
        return db != null && db.getPet(petId, uid) != null;
    }

    private void openAddReminder() {
        if (ocrBusy || !isAdded() || getContext() == null) {
            return;
        }
        if (!petExists()) {
            Toast.makeText(requireContext(), R.string.error_reminder_choose_pet,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        ReminderDialog.show(requireContext(), null, petId, 0, this::loadReminders);
    }

    private void loadReminders() {
        if (db == null || getView() == null) {
            return;
        }
        final int token = ++loadToken;
        updateOfflineNote();
        showLoading();
        io.execute(() -> {
            List<Reminder> reminders = null;
            boolean failed = false;
            try {
                reminders = db.getRemindersForPet(uid, petId);
            } catch (RuntimeException e) {
                failed = true;
            }
            final List<Reminder> result = reminders;
            final boolean error = failed;
            mainHandler.post(() -> {
                if (!isAdded() || getView() == null || token != loadToken) {
                    return;
                }
                render(result, error);
            });
        });
    }

    private void render(@Nullable List<Reminder> reminders, boolean error) {
        if (error || reminders == null) {
            adapter.submit(java.util.Collections.emptyList());
            showError();
            return;
        }
        adapter.submit(reminders);
        if (reminders.isEmpty()) {
            showEmpty();
        } else {
            recycler.setVisibility(View.VISIBLE);
            stateContainer.setVisibility(View.GONE);
        }
    }

    private void showLoading() {
        recycler.setVisibility(View.INVISIBLE);
        stateContainer.setVisibility(View.VISIBLE);
        progress.setVisibility(View.VISIBLE);
        stateTitle.setVisibility(View.GONE);
        stateMessage.setVisibility(View.GONE);
        retry.setVisibility(View.GONE);
    }

    private void showEmpty() {
        recycler.setVisibility(View.GONE);
        stateContainer.setVisibility(View.VISIBLE);
        progress.setVisibility(View.GONE);
        stateTitle.setVisibility(View.VISIBLE);
        stateTitle.setText(R.string.reminders_empty_title);
        stateMessage.setVisibility(View.VISIBLE);
        stateMessage.setText(R.string.reminders_empty_message);
        retry.setVisibility(View.GONE);
    }

    private void showError() {
        recycler.setVisibility(View.GONE);
        stateContainer.setVisibility(View.VISIBLE);
        progress.setVisibility(View.GONE);
        stateTitle.setVisibility(View.VISIBLE);
        stateTitle.setText(R.string.reminders_error);
        stateMessage.setVisibility(View.GONE);
        retry.setVisibility(View.VISIBLE);
    }

    private void updateOfflineNote() {
        if (offlineNote != null && getContext() != null) {
            offlineNote.setVisibility(NetworkUtils.isOnline(requireContext())
                    ? View.GONE : View.VISIBLE);
        }
    }

    private void updatePermissionNote() {
        if (permissionNote != null && getContext() != null) {
            permissionNote.setVisibility(NotificationHelper.canNotify(requireContext())
                    ? View.GONE : View.VISIBLE);
        }
    }

    private void requestNotifications() {
        if (getContext() == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        try {
            Intent settingsIntent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName());
            startActivity(settingsIntent);
        } catch (RuntimeException e) {
            try {
                Intent details = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + requireContext().getPackageName()));
                startActivity(details);
            } catch (RuntimeException ignored) {
                // No settings screen on this phone; the in-app list still works.
            }
        }
    }

    // ------------------------------------------------------------- reminders list

    @Override
    public void onDone(Reminder reminder) {
        if (db == null || !isAdded()) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean finished;
        try {
            finished = ReminderRules.markDone(reminder, now);
            reminder.setUpdatedAt(now);
            if (db.updateReminder(reminder) <= 0) {
                Toast.makeText(requireContext(), R.string.error_save_changed,
                        Toast.LENGTH_SHORT).show();
                loadReminders();
                return;
            }
        } catch (RuntimeException e) {
            Toast.makeText(requireContext(), R.string.error_save_changed,
                    Toast.LENGTH_SHORT).show();
            loadReminders();
            return;
        }
        if (finished) {
            ReminderScheduler.cancel(requireContext(), reminder.getId());
            Toast.makeText(requireContext(), R.string.reminder_done_toast,
                    Toast.LENGTH_SHORT).show();
        } else {
            NotificationHelper.cancel(requireContext(), reminder.getId());
            ReminderScheduler.schedule(requireContext(), reminder);
            Toast.makeText(requireContext(), getString(R.string.reminder_done_next_toast,
                    ReminderFormat.shortDate(requireContext(), reminder.getDueDate())),
                    Toast.LENGTH_SHORT).show();
        }
        loadReminders();
    }

    @Override
    public void onEdit(Reminder reminder) {
        if (getContext() == null) {
            return;
        }
        ReminderDialog.show(requireContext(), reminder, petId, reminder.getDueDate(),
                this::loadReminders);
    }

    @Override
    public void onDelete(Reminder reminder) {
        if (getContext() == null) {
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_reminder_title)
                .setMessage(getString(R.string.delete_reminder_message, reminder.getTitle()))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> deleteReminder(reminder))
                .show();
    }

    private void deleteReminder(Reminder reminder) {
        if (db == null || !isAdded()) {
            return;
        }
        try {
            int rows = db.deleteReminder(reminder.getId(), uid);
            if (rows > 0) {
                ReminderScheduler.cancel(requireContext(), reminder.getId());
                Toast.makeText(requireContext(), R.string.reminder_deleted,
                        Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(requireContext(), R.string.error_save_changed,
                        Toast.LENGTH_SHORT).show();
            }
        } catch (RuntimeException e) {
            Toast.makeText(requireContext(), R.string.error_save_changed,
                    Toast.LENGTH_SHORT).show();
        }
        loadReminders();
    }

    // ---------------------------------------------------------- vaccine-card OCR

    private void showScanChooser() {
        if (ocrBusy || !isAdded() || getContext() == null) {
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.reminder_scan_choose_title)
                .setMessage(R.string.reminder_scan_choose_message)
                .setPositiveButton(R.string.reminder_scan_camera, (d, w) -> takeCardPhoto())
                .setNeutralButton(R.string.reminder_scan_gallery, (d, w) -> chooseCardImage())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void takeCardPhoto() {
        if (!isAdded() || getContext() == null) {
            return;
        }
        try {
            if (cameraFile != null) {
                PhotoStore.deleteTempFile(cameraFile);
            }
            cameraFile = PhotoStore.createCameraFile(requireContext());
            cameraUri = PhotoStore.contentUriFor(requireContext(), cameraFile);
            cameraLauncher.launch(cameraUri);
        } catch (IOException | RuntimeException e) {
            if (cameraFile != null) {
                PhotoStore.deleteTempFile(cameraFile);
                cameraFile = null;
                cameraUri = null;
            }
            Toast.makeText(requireContext(), R.string.reminder_scan_error_message,
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void chooseCardImage() {
        if (!isAdded() || getContext() == null) {
            return;
        }
        try {
            galleryLauncher.launch("image/*");
        } catch (RuntimeException e) {
            Toast.makeText(requireContext(), R.string.reminder_scan_error_message,
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void recognizeFromUri(Uri uri, @Nullable File tempFile) {
        if (!isAdded() || getView() == null) {
            if (tempFile != null) {
                PhotoStore.deleteTempFile(tempFile);
            }
            return;
        }
        if (ocrBusy) {
            if (tempFile != null) {
                PhotoStore.deleteTempFile(tempFile);
            }
            return;
        }
        setOcrBusy(true);
        final android.content.Context app = requireContext().getApplicationContext();
        io.execute(() -> {
            Bitmap bitmap = PhotoStore.loadFromUri(app, uri, 2400);
            if (tempFile != null) {
                PhotoStore.deleteTempFile(tempFile);
            }
            mainHandler.post(() -> {
                if (!isAdded() || getView() == null) {
                    recycle(bitmap);
                    setOcrBusy(false);
                    return;
                }
                if (bitmap == null) {
                    setOcrBusy(false);
                    showScanError();
                    return;
                }
                startOcr(bitmap);
            });
        });
    }

    private void startOcr(Bitmap bitmap) {
        TextRecognizer recognizer =
                TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        InputImage image = InputImage.fromBitmap(bitmap, 0);
        recognizer.process(image)
                .addOnSuccessListener(text -> {
                    recognizer.close();
                    recycle(bitmap);
                    setOcrBusy(false);
                    if (!isAdded() || getView() == null) {
                        return;
                    }
                    handleScanText(text);
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "ML Kit OCR failed", e);
                    recognizer.close();
                    recycle(bitmap);
                    setOcrBusy(false);
                    if (!isAdded() || getView() == null) {
                        return;
                    }
                    showScanError();
                });
    }

    private static void recycle(@Nullable Bitmap bitmap) {
        if (bitmap != null && !bitmap.isRecycled()) {
            bitmap.recycle();
        }
    }

    private void handleScanText(Text text) {
        String rawText = text == null ? "" : text.getText();
        List<Long> dates = VaccineCardParser.findDates(rawText);
        Log.d(TAG, "OCR read " + rawText.length() + " characters and found " + dates.size()
                + " date(s)");
        if (!isAdded() || getContext() == null) {
            return;
        }
        OcrConfirmDialog.show(requireContext(), dates, dueDate -> {
            if (!isAdded() || getContext() == null) {
                return;
            }
            ReminderDialog.show(requireContext(), null, petId, dueDate, this::loadReminders);
        });
    }

    private void showScanError() {
        if (!isAdded() || getContext() == null) {
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.reminder_scan_error_title)
                .setMessage(R.string.reminder_scan_error_message)
                .setPositiveButton(android.R.string.ok, null)
                .setNeutralButton(R.string.reminder_scan_enter_manual, (d, w) -> {
                    if (isAdded() && getContext() != null) {
                        ReminderDialog.show(requireContext(), null, petId, 0, this::loadReminders);
                    }
                })
                .show();
    }

    private void setOcrBusy(boolean busy) {
        ocrBusy = busy;
        if (getView() == null) {
            return;
        }
        scanProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        cardScan.setEnabled(!busy);
        btnAdd.setEnabled(!busy);
        cardScan.setAlpha(busy ? 0.6f : 1f);
        btnAdd.setAlpha(busy ? 0.6f : 1f);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        loadToken++;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }
}
