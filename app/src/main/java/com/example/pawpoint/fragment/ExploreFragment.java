package com.example.pawpoint.fragment;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.pawpoint.PlacesActivity;
import com.example.pawpoint.R;

/**
 * Explore screen shell (Stage 1). The full explore list, filters and map come later.
 * The button keeps the existing A3 place directory reachable.
 */
public class ExploreFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_explore, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        view.findViewById(R.id.btn_open_places).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), PlacesActivity.class)));
    }
}
