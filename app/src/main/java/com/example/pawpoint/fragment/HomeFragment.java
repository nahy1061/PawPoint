package com.example.pawpoint.fragment;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.pawpoint.EmergencyActivity;
import com.example.pawpoint.MainActivity;
import com.example.pawpoint.PlacesActivity;
import com.example.pawpoint.ProfileActivity;
import com.example.pawpoint.R;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.util.SessionManager;

/**
 * Home screen (Stage 1): greeting, city, search, sample reminder, emergency banner,
 * 2x2 quick actions and tip of the day. Sample data is labelled "Sample".
 */
public class HomeFragment extends Fragment {

    private TextView tvCity;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SessionManager session = new SessionManager(requireContext());

        ((TextView) view.findViewById(R.id.tv_greeting))
                .setText(getString(R.string.home_greeting, firstName(session.getName())));
        tvCity = view.findViewById(R.id.tv_city);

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

        // Quick actions
        view.findViewById(R.id.card_add_reminder).setOnClickListener(v ->
                main.selectTab(R.id.nav_pets));
        view.findViewById(R.id.card_scan).setOnClickListener(v ->
                main.selectTab(R.id.nav_pets));
        view.findViewById(R.id.card_food).setOnClickListener(v ->
                main.selectTab(R.id.nav_explore));
        view.findViewById(R.id.card_adopt).setOnClickListener(v ->
                main.selectTab(R.id.nav_guide));
    }

    @Override
    public void onResume() {
        super.onResume();
        // Stage 5: show the city detected from phone location, or a waiting label.
        if (tvCity != null) {
            String city = new AppPrefs(requireContext()).getDetectedCity();
            tvCity.setText(city == null ? getString(R.string.home_city_not_detected) : city);
        }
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
