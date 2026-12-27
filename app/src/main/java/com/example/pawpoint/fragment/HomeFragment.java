package com.example.pawpoint.fragment;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.AllRemindersActivity;
import com.example.pawpoint.EmergencyActivity;
import com.example.pawpoint.MainActivity;
import com.example.pawpoint.PetDetailActivity;
import com.example.pawpoint.PlacesActivity;
import com.example.pawpoint.ProfileActivity;
import com.example.pawpoint.R;
import com.example.pawpoint.adapter.HomeReminderAdapter;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.model.Reminder;
import com.example.pawpoint.model.ReminderWithPet;
import com.example.pawpoint.util.PetPickerDialog;
import com.example.pawpoint.util.SessionManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Home screen: greeting, city, swipeable next reminders, emergency banner,
 * 2x2 quick actions and a clearly labelled sample tip.
 */
public class HomeFragment extends Fragment {

    private TextView tvCity;
    private TextView reminderTitle;
    private TextView reminderWhen;
    private View reminderEmpty;
    private RecyclerView reminderRecycler;
    private HomeReminderAdapter reminderAdapter;
    private SessionManager session;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private int reminderToken = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = new SessionManager(requireContext());

        ((TextView) view.findViewById(R.id.tv_greeting))
                .setText(getString(R.string.home_greeting, firstName(session.getName())));
        tvCity = view.findViewById(R.id.tv_city);
        reminderTitle = view.findViewById(R.id.tv_reminder_title);
        reminderWhen = view.findViewById(R.id.tv_reminder_when);
        reminderEmpty = view.findViewById(R.id.home_reminder_empty);
        reminderRecycler = view.findViewById(R.id.recycler_home_reminders);

        reminderAdapter = new HomeReminderAdapter(this::openAllReminders);
        reminderRecycler.setLayoutManager(new LinearLayoutManager(requireContext(),
                LinearLayoutManager.HORIZONTAL, false));
        reminderRecycler.setAdapter(reminderAdapter);
        new PagerSnapHelper().attachToRecyclerView(reminderRecycler);

        MainActivity main = (MainActivity) requireActivity();

        // Header buttons
        view.findViewById(R.id.btn_menu).setOnClickListener(v -> main.openDrawer());
        view.findViewById(R.id.tv_profile).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ProfileActivity.class)));

        // Search opens the existing place directory until Explore is built
        view.findViewById(R.id.btn_search).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), PlacesActivity.class)));

        // The reminder card and each page open the ranked list of all pet reminders.
        view.findViewById(R.id.card_reminder).setOnClickListener(v -> openAllReminders());

        // Emergency banner opens the emergency screen
        view.findViewById(R.id.banner_emergency).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EmergencyActivity.class)));

        // Quick actions: pick a pet, or go to My Pets when there are none yet.
        view.findViewById(R.id.card_add_reminder).setOnClickListener(v ->
                openForPet(main, PetDetailActivity.ACTION_ADD_REMINDER));
        view.findViewById(R.id.card_scan).setOnClickListener(v ->
                openForPet(main, PetDetailActivity.ACTION_SCAN_CARD));
        view.findViewById(R.id.card_food).setOnClickListener(v ->
                main.selectTab(R.id.nav_explore));
        view.findViewById(R.id.card_adopt).setOnClickListener(v ->
                main.selectTab(R.id.nav_guide));
    }

    private void openAllReminders() {
        if (getContext() == null) {
            return;
        }
        startActivity(new Intent(requireContext(), AllRemindersActivity.class));
    }

    private void openForPet(MainActivity main, String action) {
        if (session == null || getContext() == null) {
            return;
        }
        PetPickerDialog.show(requireContext(), session.getUid(),
                () -> main.selectTab(R.id.nav_pets),
                pet -> startActivity(PetDetailActivity.intentForAction(
                        requireContext(), pet.getId(), action)));
    }

    @Override
    public void onResume() {
        super.onResume();
        // Stage 5: show the city detected from phone location, or a waiting label.
        if (tvCity != null) {
            String city = new AppPrefs(requireContext()).getDetectedCity();
            tvCity.setText(city == null ? getString(R.string.home_city_not_detected) : city);
        }
        refreshReminder();
    }

    /** Home card shows all reminders tied for the nearest due date, one swipeable page each. */
    private void refreshReminder() {
        if (reminderTitle == null || reminderWhen == null || reminderRecycler == null
                || session == null || getContext() == null) {
            return;
        }
        final int token = ++reminderToken;
        final String ownerUid = session.getUid();
        final Context app = requireContext().getApplicationContext();
        io.execute(() -> {
            List<ReminderWithPet> entries = new ArrayList<>();
            boolean failed = false;
            try {
                DBHelper db = DBHelper.getInstance(app);
                List<Reminder> reminders = db.getNearestReminders(ownerUid);
                List<Pet> pets = db.getPets(ownerUid);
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
                if (!isAdded() || getView() == null || token != reminderToken) {
                    return;
                }
                renderReminder(result, error);
            });
        });
    }

    private void renderReminder(List<ReminderWithPet> entries, boolean error) {
        if (reminderRecycler == null || reminderEmpty == null || reminderAdapter == null) {
            return;
        }
        if (error || entries == null || entries.isEmpty()) {
            reminderAdapter.submit(Collections.emptyList());
            reminderRecycler.setVisibility(View.GONE);
            reminderEmpty.setVisibility(View.VISIBLE);
            reminderTitle.setText(R.string.home_no_reminders_title);
            reminderWhen.setText(R.string.home_no_reminders_sub);
            return;
        }
        reminderEmpty.setVisibility(View.GONE);
        reminderRecycler.setVisibility(View.VISIBLE);
        reminderAdapter.submit(entries);
        reminderRecycler.scrollToPosition(0);
    }

    /** "Demo User" becomes "Demo" for a friendly greeting. */
    private static String firstName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            return "friend";
        }
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        reminderToken++;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }
}
