package com.example.pawpoint;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.adapter.AllReminderAdapter;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.model.Reminder;
import com.example.pawpoint.model.ReminderWithPet;
import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.UiUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Every reminder from every pet, nearest date first. Tapping one opens that pet. */
public class AllRemindersActivity extends AppCompatActivity {

    private DBHelper db;
    private String uid = "";
    private AllReminderAdapter adapter;
    private RecyclerView recycler;
    private View stateContainer;
    private ProgressBar progress;
    private TextView stateTitle;
    private TextView stateMessage;
    private AppCompatButton retry;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private int loadToken = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_all_reminders);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar),
                R.string.title_all_reminders);

        db = DBHelper.getInstance(this);
        uid = new SessionManager(this).getUid();

        recycler = findViewById(R.id.recycler_all_reminders);
        stateContainer = findViewById(R.id.state_container);
        progress = findViewById(R.id.progress_all_reminders);
        stateTitle = findViewById(R.id.tv_state_title);
        stateMessage = findViewById(R.id.tv_state_message);
        retry = findViewById(R.id.btn_retry);

        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AllReminderAdapter(entry -> startActivity(
                PetDetailActivity.intentFor(this, entry.getPet().getId())));
        recycler.setAdapter(adapter);
        retry.setOnClickListener(v -> loadReminders());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadReminders();
    }

    private void loadReminders() {
        if (db == null || uid.isEmpty()) {
            adapter.submit(Collections.emptyList());
            showEmpty();
            return;
        }
        final int token = ++loadToken;
        showLoading();
        io.execute(() -> {
            List<ReminderWithPet> entries = new ArrayList<>();
            boolean failed = false;
            try {
                List<Reminder> reminders = db.getAllReminders(uid);
                List<Pet> pets = db.getPets(uid);
                Map<Long, Pet> petById = new HashMap<>();
                for (Pet pet : pets) {
                    petById.put(pet.getId(), pet);
                }
                for (Reminder reminder : reminders) {
                    Pet pet = petById.get(reminder.getPetId());
                    if (pet != null) {
                        entries.add(new ReminderWithPet(reminder, pet));
                    }
                }
            } catch (RuntimeException e) {
                failed = true;
            }
            final List<ReminderWithPet> result = entries;
            final boolean error = failed;
            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed() || token != loadToken) {
                    return;
                }
                render(result, error);
            });
        });
    }

    private void render(List<ReminderWithPet> entries, boolean error) {
        if (error) {
            adapter.submit(Collections.emptyList());
            showError();
            return;
        }
        adapter.submit(entries);
        if (entries.isEmpty()) {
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
        stateTitle.setText(R.string.all_reminders_empty_title);
        stateMessage.setVisibility(View.VISIBLE);
        stateMessage.setText(R.string.all_reminders_empty_message);
        retry.setVisibility(View.GONE);
    }

    private void showError() {
        recycler.setVisibility(View.GONE);
        stateContainer.setVisibility(View.VISIBLE);
        progress.setVisibility(View.GONE);
        stateTitle.setVisibility(View.VISIBLE);
        stateTitle.setText(R.string.all_reminders_error);
        stateMessage.setVisibility(View.GONE);
        retry.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        loadToken++;
        io.shutdownNow();
    }
}
