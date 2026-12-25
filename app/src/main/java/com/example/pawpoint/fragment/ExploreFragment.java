package com.example.pawpoint.fragment;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.R;
import com.example.pawpoint.adapter.PlaceAdapter;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.Place;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.data.repo.OverpassRepository;
import com.example.pawpoint.data.repo.SyncRepository;
import com.example.pawpoint.util.CityCoords;
import com.example.pawpoint.util.NetworkUtils;
import com.example.pawpoint.util.PlaceActions;
import com.example.pawpoint.util.PlaceDetailsDialog;
import com.example.pawpoint.util.PlaceDialog;
import com.example.pawpoint.util.PlaceFilter;
import com.example.pawpoint.util.ReportDialog;
import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.SyncPolicy;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

/**
 * Stage 3 Explore screen.
 * - Tabs: Places (live) / Prices (placeholder until the price board stage).
 * - Filter chips, 24-hour filter, search, sort by distance/name/rating.
 * - Overpass API via Retrofit fills the SQLite cache; cached rows show offline.
 * - Options menu (search, add, sort, refresh), context menu own edit/delete,
 *   popup menu actions, and card quick actions.
 */
public class ExploreFragment extends Fragment implements PlaceAdapter.Listener {

    private static final String STATE_CATEGORY = "state_category";
    private static final String STATE_ONLY_24 = "state_only_24";
    private static final String STATE_QUERY = "state_query";
    private static final String STATE_PRICES_TAB = "state_prices_tab";
    private static final String STATE_SORT = "state_sort";

    private static final long OSM_CACHE_MS = 24L * 60 * 60 * 1000;

    private DBHelper db;
    private AppPrefs prefs;
    private PlaceAdapter adapter;
    private MaterialToolbar toolbar;
    private SearchView searchView;
    private MenuItem searchItem;

    private TextView tvCity;
    private TextView tvResultCount;
    private TextView tvStatus;
    private TextView tvEmpty;
    private TextView tabPlaces;
    private TextView tabPrices;
    private TextView chipAll;
    private TextView chipVet;
    private TextView chipShop;
    private TextView chipShelter;
    private TextView chip24h;
    private View placesContent;
    private View pricesPlaceholder;
    private View progressLoading;
    private View statusBanner;
    private View emptyState;
    private Button btnRetry;
    private RecyclerView recycler;

    /** Empty category means All. Otherwise one of Place.VET / SHOP / SHELTER. */
    private String category = "";
    private boolean only24;
    private String query = "";
    private String sortBy = DBHelper.SORT_DISTANCE;
    private boolean pricesTab;
    private boolean fetching;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_explore, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        db = DBHelper.getInstance(requireContext());
        prefs = new AppPrefs(requireContext());

        toolbar = view.findViewById(R.id.toolbar_explore);
        tvCity = view.findViewById(R.id.tv_explore_city);
        tvResultCount = view.findViewById(R.id.tv_result_count);
        tvStatus = view.findViewById(R.id.tv_status);
        tvEmpty = view.findViewById(R.id.tv_empty);
        tabPlaces = view.findViewById(R.id.tab_places);
        tabPrices = view.findViewById(R.id.tab_prices);
        chipAll = view.findViewById(R.id.chip_all);
        chipVet = view.findViewById(R.id.chip_vet);
        chipShop = view.findViewById(R.id.chip_shop);
        chipShelter = view.findViewById(R.id.chip_shelter);
        chip24h = view.findViewById(R.id.chip_24h);
        placesContent = view.findViewById(R.id.places_content);
        pricesPlaceholder = view.findViewById(R.id.prices_placeholder);
        progressLoading = view.findViewById(R.id.progress_loading);
        statusBanner = view.findViewById(R.id.status_banner);
        emptyState = view.findViewById(R.id.empty_state);
        btnRetry = view.findViewById(R.id.btn_retry);
        recycler = view.findViewById(R.id.recycler_explore);

        adapter = new PlaceAdapter(this);
        adapter.setCurrentUid(new SessionManager(requireContext()).getUid());
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        if (savedInstanceState != null) {
            category = savedInstanceState.getString(STATE_CATEGORY, "");
            only24 = savedInstanceState.getBoolean(STATE_ONLY_24, false);
            query = savedInstanceState.getString(STATE_QUERY, "");
            pricesTab = savedInstanceState.getBoolean(STATE_PRICES_TAB, false);
            sortBy = savedInstanceState.getString(STATE_SORT, DBHelper.SORT_DISTANCE);
        } else {
            sortBy = prefs.getSavedFilters();
            if (!isKnownSort(sortBy)) {
                sortBy = DBHelper.SORT_DISTANCE;
            }
        }

        setupToolbarMenu();
        setupClicks();
        updateChips();
        updateTabStyles();
        updateTabContent();
        updateSortChecks();
    }

    private void setupToolbarMenu() {
        toolbar.inflateMenu(R.menu.menu_explore);
        searchItem = toolbar.getMenu().findItem(R.id.action_search);
        if (searchItem != null) {
            searchView = (SearchView) searchItem.getActionView();
        }
        if (searchView != null) {
            searchView.setQueryHint(getString(R.string.search_hint));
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
            if (!query.isEmpty()) {
                searchItem.expandActionView();
                searchView.setQuery(query, false);
            }
        }
        toolbar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_search && searchItem != null) {
                searchItem.expandActionView();
                return true;
            }
            if (id == R.id.action_add_place) {
                PlaceDialog.show(requireContext(), null,
                        category.isEmpty() ? Place.VET : category, this::onPlacesChanged);
                return true;
            }
            if (id == R.id.action_sort_distance) {
                setSort(DBHelper.SORT_DISTANCE);
                return true;
            }
            if (id == R.id.action_sort_name) {
                setSort(DBHelper.SORT_NAME);
                return true;
            }
            if (id == R.id.action_sort_rating) {
                setSort(DBHelper.SORT_RATING);
                return true;
            }
            if (id == R.id.action_refresh) {
                refreshPlaces(true);
                return true;
            }
            return false;
        });
    }

    private void setupClicks() {
        chipAll.setOnClickListener(v -> selectCategory(""));
        chipVet.setOnClickListener(v -> selectCategory(Place.VET));
        chipShop.setOnClickListener(v -> selectCategory(Place.SHOP));
        chipShelter.setOnClickListener(v -> selectCategory(Place.SHELTER));
        chip24h.setOnClickListener(v -> {
            only24 = !only24;
            updateChips();
            load();
        });

        tabPlaces.setOnClickListener(v -> showPricesTab(false));
        tabPrices.setOnClickListener(v -> showPricesTab(true));
        btnRetry.setOnClickListener(v -> refreshPlaces(true));

        View attribution = requireView().findViewById(R.id.tv_attribution);
        attribution.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.openstreetmap.org/copyright")));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(requireContext(), R.string.no_app_found, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void selectCategory(String newCategory) {
        category = newCategory == null ? "" : newCategory;
        updateChips();
        load();
    }

    private void showPricesTab(boolean showPrices) {
        pricesTab = showPrices;
        updateTabStyles();
        updateTabContent();
    }

    private void updateTabStyles() {
        styleToggle(tabPlaces, !pricesTab,
                R.drawable.bg_btn_primary, R.drawable.bg_pill_mint_soft,
                R.color.pp_on_primary, R.color.pp_mint_text);
        styleToggle(tabPrices, pricesTab,
                R.drawable.bg_btn_peach, R.drawable.bg_pill_peach_soft,
                R.color.pp_on_peach, R.color.pp_peach_text);
    }

    private void updateTabContent() {
        placesContent.setVisibility(pricesTab ? View.GONE : View.VISIBLE);
        pricesPlaceholder.setVisibility(pricesTab ? View.VISIBLE : View.GONE);
    }

    private void updateChips() {
        styleToggle(chipAll, category.isEmpty(),
                R.drawable.bg_btn_primary, R.drawable.bg_pill_white,
                R.color.pp_on_primary, R.color.pp_secondary);
        styleToggle(chipVet, Place.VET.equals(category),
                R.drawable.bg_btn_primary, R.drawable.bg_pill_mint_soft,
                R.color.pp_on_primary, R.color.pp_mint_text);
        styleToggle(chipShop, Place.SHOP.equals(category),
                R.drawable.bg_btn_peach, R.drawable.bg_pill_peach_soft,
                R.color.pp_on_peach, R.color.pp_peach_text);
        styleToggle(chipShelter, Place.SHELTER.equals(category),
                R.drawable.bg_btn_blue, R.drawable.bg_pill_blue_soft,
                R.color.pp_on_blue, R.color.pp_blue_text);
        styleToggle(chip24h, only24,
                R.drawable.bg_btn_sun, R.drawable.bg_pill_sun_soft,
                R.color.pp_on_sun, R.color.pp_sun_text);
    }

    /**
     * Active pills use their own bright colour; inactive pills use a soft pill
     * in the same colour family. The 24-hour chip uses the warm sun colour.
     */
    private void styleToggle(TextView pill, boolean active,
                             int activeBg, int inactiveBg,
                             int activeText, int inactiveText) {
        pill.setBackgroundResource(active ? activeBg : inactiveBg);
        pill.setTextColor(ContextCompat.getColor(requireContext(),
                active ? activeText : inactiveText));
    }

    private void setSort(String newSort) {
        sortBy = newSort;
        prefs.setSavedFilters(sortBy);
        updateSortChecks();
        load();
    }

    private void updateSortChecks() {
        if (toolbar == null || toolbar.getMenu() == null) {
            return;
        }
        MenuItem distance = toolbar.getMenu().findItem(R.id.action_sort_distance);
        MenuItem name = toolbar.getMenu().findItem(R.id.action_sort_name);
        MenuItem rating = toolbar.getMenu().findItem(R.id.action_sort_rating);
        if (distance != null) {
            distance.setChecked(DBHelper.SORT_DISTANCE.equals(sortBy));
        }
        if (name != null) {
            name.setChecked(DBHelper.SORT_NAME.equals(sortBy));
        }
        if (rating != null) {
            rating.setChecked(DBHelper.SORT_RATING.equals(sortBy));
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (prefs == null || adapter == null) {
            return;
        }
        String city = prefs.getCity();
        tvCity.setText(getString(R.string.explore_city_label, city));
        applyOrigin(city);
        adapter.setCurrentUid(new SessionManager(requireContext()).getUid());
        load();
        refreshPlaces(false);
    }

    private void applyOrigin(String city) {
        CityCoords.Coords coords = CityCoords.find(city);
        if (coords != null) {
            adapter.setOrigin(coords.lat, coords.lng);
        } else {
            adapter.setOrigin(0, 0);
        }
    }

    /**
     * @param force true when the user taps Retry or the Refresh menu item
     */
    private void refreshPlaces(boolean force) {
        if (fetching || prefs == null) {
            return;
        }
        String city = prefs.getCity();
        if (!NetworkUtils.isOnline(requireContext())) {
            progressLoading.setVisibility(View.GONE);
            // Retry is useful here: the phone may be back online when the user taps it.
            showBanner(getString(R.string.places_offline), true);
            return;
        }
        long now = System.currentTimeMillis();
        boolean needsFetch = SyncPolicy.shouldRefreshOsm(
                prefs.getOsmSyncCity(), prefs.getOsmSyncAt(), city, now, OSM_CACHE_MS, force);
        if (!needsFetch) {
            hideBanner();
            return;
        }

        fetching = true;
        progressLoading.setVisibility(View.VISIBLE);
        hideBanner();
        OverpassRepository.fetchAndCache(requireContext().getApplicationContext(), city,
                new OverpassRepository.Callback() {
                    @Override
                    public void onSuccess(int fetchedCount) {
                        fetching = false;
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        if (!city.equalsIgnoreCase(prefs.getCity())) {
                            refreshPlaces(false);
                            return;
                        }
                        progressLoading.setVisibility(View.GONE);
                        prefs.setOsmSync(city, System.currentTimeMillis());
                        if (fetchedCount == 0) {
                            showBanner(getString(R.string.places_no_osm_results, city), false);
                        } else {
                            hideBanner();
                        }
                        load();
                    }

                    @Override
                    public void onError(String message) {
                        fetching = false;
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        progressLoading.setVisibility(View.GONE);
                        showBanner(message, true);
                        load();
                    }
                });
    }

    private void showBanner(String message, boolean showRetry) {
        if (statusBanner == null) {
            return;
        }
        tvStatus.setText(message);
        btnRetry.setVisibility(showRetry ? View.VISIBLE : View.GONE);
        statusBanner.setVisibility(View.VISIBLE);
    }

    private void hideBanner() {
        if (statusBanner != null) {
            statusBanner.setVisibility(View.GONE);
            btnRetry.setVisibility(View.GONE);
        }
    }

    /** Filter and sort the cached SQLite rows in pure Java (PlaceFilter). */
    private void load() {
        if (db == null || adapter == null || tvResultCount == null) {
            return;
        }
        String city = prefs.getCity();
        List<Place> all = db.getExplorePlaces(city);

        CityCoords.Coords coords = CityCoords.find(city);
        PlaceFilter.Options opt = new PlaceFilter.Options();
        opt.category = category;
        opt.query = query;
        opt.only24 = only24;
        opt.sortBy = sortBy;
        if (coords != null) {
            opt.originLat = coords.lat;
            opt.originLng = coords.lng;
        }

        List<Place> places = PlaceFilter.apply(all, opt);
        adapter.submit(places);
        tvResultCount.setText(getString(R.string.places_found, places.size(), city));

        boolean empty = places.isEmpty();
        emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        boolean filtered = !query.trim().isEmpty() || !category.isEmpty() || only24;
        tvEmpty.setText(filtered ? R.string.places_empty_filtered : R.string.places_empty_none);
    }

    private void onPlacesChanged() {
        load();
        refreshPlaces(false);
    }

    private String currentUid() {
        return new SessionManager(requireContext()).getUid();
    }

    private boolean isKnownSort(String value) {
        return DBHelper.SORT_DISTANCE.equals(value)
                || DBHelper.SORT_NAME.equals(value)
                || DBHelper.SORT_RATING.equals(value);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_CATEGORY, category);
        outState.putBoolean(STATE_ONLY_24, only24);
        outState.putString(STATE_QUERY, query);
        outState.putBoolean(STATE_PRICES_TAB, pricesTab);
        outState.putString(STATE_SORT, sortBy);
    }

    // ------------------------------------------------- PlaceAdapter.Listener

    @Override
    public void onPlaceClick(Place p) {
        PlaceDetailsDialog.show(requireContext(), p);
    }

    @Override
    public void onEdit(Place p) {
        if (!p.isOwnedBy(currentUid())) {
            return;
        }
        PlaceDialog.show(requireContext(), p, p.getCategory(), this::onPlacesChanged);
    }

    @Override
    public void onDelete(Place p) {
        if (!p.isOwnedBy(currentUid())) {
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_place_title)
                .setMessage(getString(R.string.delete_place_message, p.getName()))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, which) -> {
                    db.deletePlace(p.getId());
                    SyncRepository.deleteRemotePlace(requireContext(), p);
                    Toast.makeText(requireContext(), R.string.place_deleted, Toast.LENGTH_SHORT).show();
                    onPlacesChanged();
                })
                .show();
    }

    @Override
    public void onCall(Place p) {
        PlaceActions.call(requireContext(), p);
    }

    @Override
    public void onWhatsApp(Place p) {
        PlaceActions.whatsApp(requireContext(), p);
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

    @Override
    public void onReport(Place p) {
        ReportDialog.show(requireContext(), p);
    }
}
