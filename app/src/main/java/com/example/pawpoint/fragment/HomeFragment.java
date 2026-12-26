package com.example.pawpoint.fragment;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.pawpoint.EmergencyActivity;
import com.example.pawpoint.MainActivity;
import com.example.pawpoint.PetDetailActivity;
import com.example.pawpoint.PlacesActivity;
import com.example.pawpoint.ProfileActivity;
import com.example.pawpoint.R;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.model.Reminder;
import com.example.pawpoint.util.PetAvatar;
import com.example.pawpoint.util.PetPickerDialog;
import com.example.pawpoint.util.ReminderFormat;
import com.example.pawpoint.util.SessionManager;

/**
 * Home screen: greeting, city, next real reminder, emergency banner, 2x2 quick
 * actions and a clearly labelled sample tip.
 */
public class HomeFragment extends Fragment {

    private TextView tvCity;
    private TextView reminderTitle;
    private TextView reminderWhen;
    private TextView reminderReview;
    private View reminderAvatarFrame;
    private ImageView reminderAvatar;
    private TextView reminderInitial;
    private SessionManager session;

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
        reminderReview = view.findViewById(R.id.tv_reminder_review);
        reminderAvatarFrame = view.findViewById(R.id.reminder_avatar_frame);
        reminderAvatar = view.findViewById(R.id.img_reminder_pet);
        reminderInitial = view.findViewById(R.id.tv_reminder_initial);

        MainActivity main = (MainActivity) requireActivity();

        // Header buttons
        view.findViewById(R.id.btn_menu).setOnClickListener(v -> main.openDrawer());
        view.findViewById(R.id.tv_profile).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ProfileActivity.class)));

        // Search opens the existing place directory until Explore is built
        view.findViewById(R.id.btn_search).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), PlacesActivity.class)));

        // Next reminder preview opens My Pets
        view.findViewById(R.id.card_reminder).setOnClickListener(v ->
                main.selectTab(R.id.nav_pets));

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

    /** Home card shows the owner's real next reminder; sample data is gone. */
    private void refreshReminder() {
        if (reminderTitle == null || session == null || getContext() == null) {
            return;
        }
        DBHelper db = DBHelper.getInstance(requireContext());
        Reminder next = db.getNextReminder(session.getUid());
        Pet pet = next == null ? null : db.getPet(next.getPetId(), session.getUid());
        if (next == null || pet == null) {
            reminderTitle.setText(R.string.home_no_reminders_title);
            reminderWhen.setText(R.string.home_no_reminders_sub);
            reminderReview.setVisibility(View.GONE);
            reminderAvatarFrame.setVisibility(View.GONE);
            return;
        }
        reminderTitle.setText(next.getTitle());
        reminderWhen.setText(getString(R.string.notification_reminder_text,
                pet.getName(), ReminderFormat.dueText(requireContext(),
                        next.getDueDate(), System.currentTimeMillis())));
        reminderReview.setVisibility(View.VISIBLE);
        reminderAvatarFrame.setVisibility(View.VISIBLE);
        PetAvatar.bind(reminderAvatar, reminderInitial, pet);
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
}
