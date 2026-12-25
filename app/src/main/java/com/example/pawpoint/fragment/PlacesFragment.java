package com.example.pawpoint.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.R;
import com.example.pawpoint.adapter.PlaceAdapter;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.Place;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.data.repo.SyncRepository;
import com.example.pawpoint.util.PlaceActions;
import com.example.pawpoint.util.PlaceDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

/**
 * One list of places. Used for the Vets / Pet Shops / Shelters tabs, and also for the
 * Favourites and Emergency screens (see DBHelper.FILTER_*).
 */
public class PlacesFragment extends Fragment implements PlaceAdapter.Listener {

    private static final String ARG_FILTER = "filter";

    public static PlacesFragment newInstance(String filter) {
        PlacesFragment f = new PlacesFragment();
        Bundle args = new Bundle();
        args.putString(ARG_FILTER, filter);
        f.setArguments(args);
        return f;
    }

    private String filter;
    private DBHelper db;
    private PlaceAdapter adapter;
    private View emptyState;
    private String query = "";
    private String sortBy = DBHelper.SORT_NAME;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        filter = requireArguments().getString(ARG_FILTER, Place.VET);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_places, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        db = DBHelper.getInstance(requireContext());

        // Restore the last sort choice from SharedPreferences (Stage 2).
        String savedSort = new AppPrefs(requireContext()).getSavedFilters();
        sortBy = DBHelper.SORT_RATING.equals(savedSort) ? DBHelper.SORT_RATING : DBHelper.SORT_NAME;

        emptyState = view.findViewById(R.id.empty_state);
        TextView emptyText = view.findViewById(R.id.tv_empty);
        emptyText.setText(DBHelper.FILTER_FAVOURITES.equals(filter)
                ? R.string.empty_favourites : R.string.empty_places);

        RecyclerView recycler = view.findViewById(R.id.recycler_places);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new PlaceAdapter(this);
        recycler.setAdapter(adapter);

        // Options menu (A3). Only the visible fragment contributes its menu.
        requireActivity().addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
                inflater.inflate(R.menu.menu_places, menu);
                menu.findItem(R.id.action_add_place).setVisible(canAdd());

                MenuItem searchItem = menu.findItem(R.id.action_search);
                SearchView searchView = (SearchView) searchItem.getActionView();
                if (searchView != null) {
                    searchView.setQueryHint(getString(R.string.search_hint));
                    if (!query.isEmpty()) {
                        searchItem.expandActionView();
                        searchView.setQuery(query, false);
                    }
                    searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
                        @Override
                        public boolean onQueryTextSubmit(String text) {
                            return true;
                        }

                        @Override
                        public boolean onQueryTextChange(String text) {
                            query = text == null ? "" : text;
                            load();
                            return true;
                        }
                    });
                }
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem item) {
                int id = item.getItemId();
                if (id == R.id.action_sort_name) {
                    sortBy = DBHelper.SORT_NAME;
                    new AppPrefs(requireContext()).setSavedFilters(sortBy);
                    load();
                    return true;
                } else if (id == R.id.action_sort_rating) {
                    sortBy = DBHelper.SORT_RATING;
                    new AppPrefs(requireContext()).setSavedFilters(sortBy);
                    load();
                    return true;
                } else if (id == R.id.action_add_place) {
                    PlaceDialog.show(requireContext(), null, filter, PlacesFragment.this::load);
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
    }

    @Override
    public void onResume() {
        super.onResume();
        load();
    }

    /** Add is only possible inside a real category tab. */
    private boolean canAdd() {
        return !DBHelper.FILTER_FAVOURITES.equals(filter) && !DBHelper.FILTER_EMERGENCY.equals(filter);
    }

    private void load() {
        if (db == null || adapter == null) {
            return;
        }
        List<Place> places = db.getPlaces(filter, query, sortBy);
        adapter.submit(places);
        emptyState.setVisibility(places.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------------------- PlaceAdapter.Listener

    @Override
    public void onPlaceClick(Place p) {
        String hours = getString(p.isOpen24() ? R.string.hours_24 : R.string.hours_regular);
        StringBuilder msg = new StringBuilder();
        msg.append(getString(R.string.details_address, p.getAddress()));
        if (p.getPhone() != null && !p.getPhone().isEmpty()) {
            msg.append("\n").append(getString(R.string.details_phone, p.getPhone()));
        }
        msg.append("\n").append(getString(R.string.details_hours, hours));
        msg.append("\n").append(getString(R.string.details_rating, String.valueOf(p.getRating())));
        if (!p.isUserAdded()) {
            msg.append("\n\n").append(getString(R.string.details_sample));
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(p.getName())
                .setMessage(msg.toString())
                .setPositiveButton(R.string.close, null)
                .show();
    }

    @Override
    public void onEdit(Place p) {
        PlaceDialog.show(requireContext(), p, p.getCategory(), this::load);
    }

    @Override
    public void onDelete(Place p) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_place_title)
                .setMessage(getString(R.string.delete_place_message, p.getName()))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, which) -> {
                    db.deletePlace(p.getId());
                    // Also remove the owner's cloud copy, if there is one.
                    SyncRepository.deleteRemotePlace(requireContext(), p);
                    Toast.makeText(requireContext(), R.string.place_deleted, Toast.LENGTH_SHORT).show();
                    load();
                })
                .show();
    }

    @Override
    public void onCall(Place p) {
        PlaceActions.call(requireContext(), p);
    }

    @Override
    public void onDirections(Place p) {
        PlaceActions.directions(requireContext(), p);
    }

    @Override
    public void onToggleFavourite(Place p) {
        boolean newValue = !p.isFavourite();
        db.setFavourite(p.getId(), newValue);
        Toast.makeText(requireContext(),
                newValue ? R.string.favourite_added : R.string.favourite_removed,
                Toast.LENGTH_SHORT).show();
        load();
    }
}
