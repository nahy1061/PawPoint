package com.example.pawpoint.fragment;

import android.Manifest;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.R;
import com.example.pawpoint.WebViewActivity;
import com.example.pawpoint.adapter.PlaceAdapter;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.Place;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.data.repo.OverpassRepository;
import com.example.pawpoint.data.repo.SyncRepository;
import com.example.pawpoint.util.CityCoords;
import com.example.pawpoint.util.GeoUtils;
import com.example.pawpoint.util.LocationHelper;
import com.example.pawpoint.util.NetworkUtils;
import com.example.pawpoint.util.OsmTileSource;
import com.example.pawpoint.util.PlaceActions;
import com.example.pawpoint.util.PlaceArea;
import com.example.pawpoint.util.PlaceBadges;
import com.example.pawpoint.util.PlaceDetailsDialog;
import com.example.pawpoint.util.PlaceDialog;
import com.example.pawpoint.util.PlaceFilter;
import com.example.pawpoint.util.ReportDialog;
import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.SyncPolicy;
import com.example.pawpoint.util.UiUtils;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Overlay;
import org.osmdroid.views.overlay.Polygon;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;

/**
 * Stage 3-8 Explore screen.
 * - Tabs: Places (live) / Prices (Stage 8 price board scoped to the active city).
 * - Filter chips, 24-hour filter, search, sort by distance/name/rating.
 * - Overpass API via Retrofit fills the SQLite cache; cached rows show offline.
 * - Stage 4: list/map switch, OpenStreetMap tiles (osmdroid), coloured pins,
 *   device location and a bottom card for the tapped pin.
 * - Stage 5: default search is around the live device fix inside a saved 5-30 km
 *   radius. A separate city spinner lets the user browse another city centre without
 *   changing the auto-detected city. The map centres on the fix, shows accuracy and
 *   straight guide lines (not road routes) from the user marker to each place.
 */
public class ExploreFragment extends Fragment implements PlaceAdapter.Listener {

    private static final String STATE_CATEGORY = "state_category";
    private static final String STATE_ONLY_24 = "state_only_24";
    private static final String STATE_QUERY = "state_query";
    private static final String STATE_PRICES_TAB = "state_prices_tab";
    private static final String STATE_SORT = "state_sort";
    private static final String STATE_MAP_MODE = "state_map_mode";
    private static final String STATE_BROWSE_CITY = "state_browse_city";
    private static final String STATE_HAS_DEVICE_FIX = "state_has_device_fix";
    private static final String STATE_DEVICE_LAT = "state_device_lat";
    private static final String STATE_DEVICE_LNG = "state_device_lng";
    private static final String STATE_DEVICE_ACCURACY = "state_device_accuracy";
    private static final String STATE_SELECTED_PLACE = "state_selected_place";
    private static final String ARG_OPEN_PRICES = "arg_open_prices";

    private static final long OSM_CACHE_MS = 24L * 60 * 60 * 1000;
    private static final long MAP_ANIM_MS = 650L;
    private static final long SEARCH_DEBOUNCE_MS = 160L;
    private static final long PRESS_DOWN_MS = 80L;
    private static final long PRESS_UP_MS = 220L;
    private static final float PRESS_SCALE = 0.88f;
    private static final float PRESS_ALPHA = 0.86f;
    private static final int[] RADIUS_OPTIONS = {
            PlaceArea.MIN_RADIUS_KM, 10, 15, 20, 25, PlaceArea.MAX_RADIUS_KM
    };

    private static final double PAKISTAN_LAT = 30.3753;
    private static final double PAKISTAN_LNG = 69.3451;
    private static final double COUNTRY_ZOOM = 5.0;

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
    private Spinner spinnerCity;
    private Spinner spinnerRadius;
    private TextView tabPlaces;
    private TextView tabPrices;
    private TextView btnViewToggle;
    private TextView chipAll;
    private TextView chipVet;
    private TextView chipShop;
    private TextView chipShelter;
    private TextView chip24h;
    private View placesContent;
    private View pricesContainer;
    private View radiusGroup;
    private PriceBoardFragment priceBoard;
    private boolean ignoreSearchChanges;
    private View progressLoading;
    private View statusBanner;
    private View emptyState;
    private View listContainer;
    private View mapContainer;
    private Button btnRetry;
    private RecyclerView recycler;

    // Map views and the bottom place card shown after tapping a pin.
    private MapView mapView;
    private ImageButton btnMapLocate;
    private View mapPlaceCard;
    private TextView tvMapAttribution;
    private TextView tvMapLinesNote;
    private ImageView imgMapCategory;
    private TextView tvMapName;
    private TextView tvMapAddress;
    private TextView tvMapDistance;
    private TextView tvMapCategory;
    private TextView tvMap24h;
    private TextView tvMapSource;
    private ImageButton btnMapFavourite;
    private ImageButton btnMapClose;
    private Button btnMapCall;
    private Button btnMapWhatsapp;
    private Button btnMapDirections;

    /** Empty category means All. Otherwise one of Place.VET / SHOP / SHELTER. */
    private String category = "";
    private boolean only24;
    private String query = "";
    private String sortBy = DBHelper.SORT_DISTANCE;
    private boolean pricesTab;
    private boolean fetching;
    private boolean emptyResults;

    // Map and location state (saved across rotation).
    private boolean mapMode;
    private boolean usingDeviceLocation;
    private boolean hasDeviceFix;
    private double deviceLat;
    private double deviceLng;
    private double deviceAccuracyMeters;
    private double originLat;
    private double originLng;
    private String browseCity = "";
    private int radiusKm;
    private boolean locationTried;
    private boolean locating;
    private boolean locatePresentsMap;
    private boolean updatingSpinners;
    private boolean resumed;
    private boolean mapHasCentered;
    private boolean mapResumed;
    private long selectedPlaceId;
    private Place mapCardPlace;

    /** A location-off/unavailable note kept in the banner until a fresh fix or city browse. */
    private String locationNotice = "";
    private boolean bannerRetryLocates;

    private MapEventsOverlay mapEventsOverlay;
    private final List<Overlay> dynamicOverlays = new ArrayList<>();
    private List<Place> displayedPlaces = new ArrayList<>();
    private boolean mapOverlaysDirty;

    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private final Runnable searchLoadRunnable = () -> load();
    private final OvershootInterpolator pressSpring = new OvershootInterpolator(2.2f);

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (!isAdded() || getView() == null) {
                    return;
                }
                boolean granted = LocationHelper.hasPermission(requireContext());
                if (!granted && result != null) {
                    for (Boolean value : result.values()) {
                        if (Boolean.TRUE.equals(value)) {
                            granted = true;
                            break;
                        }
                    }
                }
                if (granted) {
                    if (!LocationHelper.isLocationEnabled(requireContext())) {
                        onLocationFailed(R.string.location_denied_city);
                        UiUtils.showLocationSettingsDialog(requireActivity());
                    } else {
                        requestDeviceLocation();
                    }
                } else {
                    onLocationFailed(R.string.location_denied_city);
                }
            });

    @Nullable
    public static ExploreFragment newInstance(boolean openPrices) {
        ExploreFragment fragment = new ExploreFragment();
        if (openPrices) {
            Bundle args = new Bundle();
            args.putBoolean(ARG_OPEN_PRICES, true);
            fragment.setArguments(args);
        }
        return fragment;
    }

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
        spinnerCity = view.findViewById(R.id.spinner_explore_city);
        spinnerRadius = view.findViewById(R.id.spinner_explore_radius);
        btnViewToggle = view.findViewById(R.id.btn_view_toggle);
        chipAll = view.findViewById(R.id.chip_all);
        chipVet = view.findViewById(R.id.chip_vet);
        chipShop = view.findViewById(R.id.chip_shop);
        chipShelter = view.findViewById(R.id.chip_shelter);
        chip24h = view.findViewById(R.id.chip_24h);
        placesContent = view.findViewById(R.id.places_content);
        pricesContainer = view.findViewById(R.id.price_board_container);
        radiusGroup = view.findViewById(R.id.explore_radius_group);
        progressLoading = view.findViewById(R.id.progress_loading);
        statusBanner = view.findViewById(R.id.status_banner);
        emptyState = view.findViewById(R.id.empty_state);
        listContainer = view.findViewById(R.id.list_container);
        mapContainer = view.findViewById(R.id.map_container);
        btnRetry = view.findViewById(R.id.btn_retry);
        recycler = view.findViewById(R.id.recycler_explore);

        mapView = view.findViewById(R.id.map_view);
        btnMapLocate = view.findViewById(R.id.btn_map_locate);
        mapPlaceCard = view.findViewById(R.id.map_place_card);
        tvMapAttribution = view.findViewById(R.id.tv_map_attribution);
        tvMapLinesNote = view.findViewById(R.id.tv_map_lines_note);
        imgMapCategory = view.findViewById(R.id.img_map_category);
        tvMapName = view.findViewById(R.id.tv_map_name);
        tvMapAddress = view.findViewById(R.id.tv_map_address);
        tvMapDistance = view.findViewById(R.id.tv_map_distance);
        tvMapCategory = view.findViewById(R.id.tv_map_category);
        tvMap24h = view.findViewById(R.id.tv_map_24h);
        tvMapSource = view.findViewById(R.id.tv_map_source);
        btnMapFavourite = view.findViewById(R.id.btn_map_favourite);
        btnMapClose = view.findViewById(R.id.btn_map_close);
        btnMapCall = view.findViewById(R.id.btn_map_call);
        btnMapWhatsapp = view.findViewById(R.id.btn_map_whatsapp);
        btnMapDirections = view.findViewById(R.id.btn_map_directions);

        // Restore screen state before the first load() call so the list and map agree.
        if (savedInstanceState != null) {
            category = savedInstanceState.getString(STATE_CATEGORY, "");
            only24 = savedInstanceState.getBoolean(STATE_ONLY_24, false);
            query = savedInstanceState.getString(STATE_QUERY, "");
            pricesTab = savedInstanceState.getBoolean(STATE_PRICES_TAB, false);
            sortBy = savedInstanceState.getString(STATE_SORT, DBHelper.SORT_DISTANCE);
            mapMode = savedInstanceState.getBoolean(STATE_MAP_MODE, false);
            browseCity = savedInstanceState.getString(STATE_BROWSE_CITY, "");
            if (browseCity == null) {
                browseCity = "";
            }
            hasDeviceFix = savedInstanceState.getBoolean(STATE_HAS_DEVICE_FIX, false);
            deviceLat = savedInstanceState.getDouble(STATE_DEVICE_LAT, 0);
            deviceLng = savedInstanceState.getDouble(STATE_DEVICE_LNG, 0);
            deviceAccuracyMeters = savedInstanceState.getDouble(STATE_DEVICE_ACCURACY, 0);
            selectedPlaceId = savedInstanceState.getLong(STATE_SELECTED_PLACE, 0);
        } else {
            sortBy = prefs.getSavedFilters();
            if (!isKnownSort(sortBy)) {
                sortBy = DBHelper.SORT_DISTANCE;
            }
            pricesTab = getArguments() != null
                    && getArguments().getBoolean(ARG_OPEN_PRICES, false);
        }
        radiusKm = prefs.getRadiusKm();

        adapter = new PlaceAdapter(this);
        adapter.setCurrentUid(new SessionManager(requireContext()).getUid());
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        attachPriceBoard();
        setupMap();
        setupSpinners();
        resolveOrigin();
        setupToolbarMenu();
        setupClicks();
        updateOriginUi();
        updateChips();
        updateTabStyles();
        updateTabContent();
        updateViewMode();
        updateSortChecks();
    }

    /**
     * Spinner 1: "Near me" plus every supported city. Choosing a city browses that
     * city centre only; it never changes the auto-detected city in Settings.
     * Spinner 2: 5, 10, 15, 20, 25 or 30 km radius.
     */
    private void setupSpinners() {
        final List<String> cityOptions = new ArrayList<>();
        cityOptions.add(getString(R.string.explore_near_me_option));
        cityOptions.addAll(CityCoords.supportedCities());
        int cityPosition = 0;
        if (!browseCity.isEmpty()) {
            int found = cityOptions.indexOf(browseCity);
            if (found > 0) {
                cityPosition = found;
            } else {
                browseCity = "";
            }
        }
        ArrayAdapter<String> cityAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, cityOptions);
        cityAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCity.setAdapter(cityAdapter);
        spinnerCity.setSelection(cityPosition, false);

        List<String> radiusLabels = new ArrayList<>();
        for (int km : RADIUS_OPTIONS) {
            radiusLabels.add(getString(R.string.radius_option_km, km));
        }
        ArrayAdapter<String> radiusAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, radiusLabels);
        radiusAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerRadius.setAdapter(radiusAdapter);
        spinnerRadius.setSelection(radiusIndex(radiusKm), false);

        spinnerCity.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (updatingSpinners || position < 0) {
                    return;
                }
                String picked = position == 0 ? "" : cityOptions.get(position);
                String safe = CityCoords.normalize(picked);
                String newCity = safe == null ? "" : safe;
                if (newCity.equalsIgnoreCase(browseCity)) {
                    return;
                }
                browseCity = newCity;
                onBrowseCitySelected();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // Keep the current choice.
            }
        });
        spinnerRadius.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (updatingSpinners || position < 0 || position >= RADIUS_OPTIONS.length) {
                    return;
                }
                int picked = RADIUS_OPTIONS[position];
                if (picked == radiusKm) {
                    return;
                }
                radiusKm = PlaceArea.normalizeRadiusKm(picked);
                prefs.setRadiusKm(radiusKm);
                mapHasCentered = false;
                updateOriginUi();
                load();
                refreshPlaces(false);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // Keep the current radius.
            }
        });
    }

    private int radiusIndex(int radius) {
        int safe = PlaceArea.normalizeRadiusKm(radius);
        for (int i = 0; i < RADIUS_OPTIONS.length; i++) {
            if (RADIUS_OPTIONS[i] == safe) {
                return i;
            }
        }
        return 1;
    }

    private void syncCitySpinner() {
        if (spinnerCity == null || spinnerCity.getAdapter() == null) {
            return;
        }
        int pos = 0;
        if (!browseCity.isEmpty()) {
            ArrayAdapter<?> adapter = (ArrayAdapter<?>) spinnerCity.getAdapter();
            for (int i = 1; i < adapter.getCount(); i++) {
                Object item = adapter.getItem(i);
                if (item != null && browseCity.equals(item.toString())) {
                    pos = i;
                    break;
                }
            }
        }
        updatingSpinners = true;
        spinnerCity.setSelection(pos, false);
        updatingSpinners = false;
    }

    /** A city was chosen in the Explore spinner (or empty for "Near me"). */
    private void onBrowseCitySelected() {
        if (!isAdded() || getView() == null || prefs == null || adapter == null) {
            return;
        }
        if (!browseCity.isEmpty()) {
            locatePresentsMap = false;
        }
        mapHasCentered = false;
        resolveOrigin();
        updateOriginUi();

        if (browseCity.isEmpty() && !hasDeviceFix) {
            // "Near me" was picked but there is no fix yet: try to get one.
            locationNotice = "";
            hideBanner();
            load();
            if (LocationHelper.hasPermission(requireContext())
                    && LocationHelper.isLocationEnabled(requireContext())) {
                requestDeviceLocation();
            } else {
                refreshPlaces(false);
            }
            return;
        }

        clearLocationNotice();
        load();
        refreshPlaces(false);
    }

    /** Sets originLat/originLng from browse city, device fix, or detected city centre. */
    private void resolveOrigin() {
        double oldLat = originLat;
        double oldLng = originLng;
        boolean deviceOrigin = false;

        CityCoords.Coords chosen = null;
        if (!browseCity.isEmpty()) {
            chosen = CityCoords.find(browseCity);
            if (chosen == null) {
                browseCity = "";
            }
        }
        if (!browseCity.isEmpty() && chosen != null) {
            originLat = chosen.lat;
            originLng = chosen.lng;
        } else if (hasDeviceFix && LocationHelper.isValidFix(deviceLat, deviceLng)) {
            originLat = deviceLat;
            originLng = deviceLng;
            deviceOrigin = true;
        } else {
            CityCoords.Coords fallback = CityCoords.find(prefs.getDetectedCity());
            originLat = fallback == null ? 0 : fallback.lat;
            originLng = fallback == null ? 0 : fallback.lng;
        }

        usingDeviceLocation = deviceOrigin;
        if (originLat != oldLat || originLng != oldLng) {
            mapHasCentered = false;
        }
        if (adapter != null) {
            adapter.setOrigin(originLat, originLng);
        }
    }

    private boolean hasOrigin() {
        return originLat != 0 || originLng != 0;
    }

    /** The city name used for labels and the Overpass cache row (never blank if origin exists). */
    private String activeCityName() {
        if (!browseCity.isEmpty()) {
            return browseCity;
        }
        String detected = prefs.getDetectedCity();
        if (detected != null) {
            return detected;
        }
        if (hasDeviceFix && LocationHelper.isValidFix(deviceLat, deviceLng)) {
            return CityCoords.detectCity(deviceLat, deviceLng);
        }
        return "";
    }

    private String originDescription() {
        if (usingDeviceLocation) {
            return getString(R.string.your_location);
        }
        String city = activeCityName();
        if (city != null && !city.isEmpty()) {
            return getString(R.string.city_centre_label, city);
        }
        return getString(R.string.explore_no_origin);
    }

    private String currentCacheKey() {
        return SyncPolicy.exploreCacheKey(browseCity, prefs.getDetectedCity(),
                usingDeviceLocation, originLat, originLng, radiusKm);
    }

    private void setupMap() {
        mapView.setTileSource(OsmTileSource.get());
        mapView.setTilesScaledToDpi(true);
        mapView.setMultiTouchControls(true);
        mapView.setBuiltInZoomControls(false);
        mapView.setMinZoomLevel(COUNTRY_ZOOM);
        mapView.setMaxZoomLevel(19.0);
        mapView.getController().setZoom(COUNTRY_ZOOM);
        mapView.getController().setCenter(new GeoPoint(PAKISTAN_LAT, PAKISTAN_LNG));

        // Added BEFORE the place markers so a tap on empty map space hides the card.
        // Returning false lets the normal map pan and zoom continue.
        MapEventsReceiver receiver = new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                hideMapCard();
                return false;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) {
                return false;
            }
        };
        mapEventsOverlay = new MapEventsOverlay(receiver);
        mapView.getOverlays().add(mapEventsOverlay);
    }

    private void setupToolbarMenu() {
        toolbar.inflateMenu(R.menu.menu_explore);
        searchItem = toolbar.getMenu().findItem(R.id.action_search);
        if (searchItem != null) {
            searchView = (SearchView) searchItem.getActionView();
        }
        if (searchView != null) {
            searchView.setQueryHint(getString(R.string.explore_search_hint));
            if (!query.isEmpty()) {
                searchItem.expandActionView();
                searchView.setQuery(query, false);
            }
            searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
                @Override
                public boolean onQueryTextSubmit(String text) {
                    if (ignoreSearchChanges) {
                        return true;
                    }
                    searchHandler.removeCallbacks(searchLoadRunnable);
                    query = text == null ? "" : text;
                    load();
                    searchView.clearFocus();
                    return true;
                }

                @Override
                public boolean onQueryTextChange(String text) {
                    if (ignoreSearchChanges) {
                        return true;
                    }
                    query = text == null ? "" : text;
                    searchHandler.removeCallbacks(searchLoadRunnable);
                    searchHandler.postDelayed(searchLoadRunnable, SEARCH_DEBOUNCE_MS);
                    return true;
                }
            });
        }
        toolbar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_search && searchItem != null) {
                searchItem.expandActionView();
                return true;
            }
            if (id == R.id.action_my_location) {
                if (mapMode && btnMapLocate != null) {
                    pulseButton(btnMapLocate);
                } else if (btnViewToggle != null) {
                    pulseButton(btnViewToggle);
                }
                locateMe();
                return true;
            }
            if (id == R.id.action_add_place) {
                PlaceDialog.show(requireContext(), null,
                        category.isEmpty() ? Place.VET : category,
                        browseCity.isEmpty() ? null : browseCity, this::onPlacesChanged);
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
        addPressBounce(chipAll);
        addPressBounce(chipVet);
        addPressBounce(chipShop);
        addPressBounce(chipShelter);
        addPressBounce(chip24h);
        addPressBounce(tabPlaces);
        addPressBounce(tabPrices);
        addPressBounce(btnRetry);
        addPressBounce(btnViewToggle);
        addPressBounce(btnMapLocate);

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
        btnRetry.setOnClickListener(v -> {
            if (bannerRetryLocates) {
                locateMe();
            } else {
                refreshPlaces(true);
            }
        });
        btnViewToggle.setOnClickListener(v -> toggleMapMode());
        btnMapLocate.setOnClickListener(v -> locateMe());

        // Both attributions open the small in-app browser (WebView stage).
        View footerAttribution = requireView().findViewById(R.id.tv_attribution);
        footerAttribution.setOnClickListener(v -> openOsmAttribution());
        tvMapAttribution.setOnClickListener(v -> openOsmAttribution());

        mapPlaceCard.setOnClickListener(v -> {
            if (mapCardPlace != null) {
                PlaceDetailsDialog.show(requireContext(), mapCardPlace);
            }
        });
        btnMapClose.setOnClickListener(v -> hideMapCard());
        btnMapFavourite.setOnClickListener(v -> {
            if (mapCardPlace != null) {
                onToggleFavourite(mapCardPlace);
            }
        });
        btnMapCall.setOnClickListener(v -> {
            if (mapCardPlace != null) {
                PlaceActions.call(requireContext(), mapCardPlace);
            }
        });
        btnMapWhatsapp.setOnClickListener(v -> {
            if (mapCardPlace != null) {
                PlaceActions.whatsApp(requireContext(), mapCardPlace);
            }
        });
        btnMapDirections.setOnClickListener(v -> {
            if (mapCardPlace != null) {
                PlaceActions.directions(requireContext(), mapCardPlace);
            }
        });
    }

    /** Squeezes a button while a finger is down and springs it back on release. */
    private void addPressBounce(View view) {
        if (view == null) {
            return;
        }
        view.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().cancel();
                v.animate().scaleX(PRESS_SCALE).scaleY(PRESS_SCALE).alpha(PRESS_ALPHA)
                        .setDuration(PRESS_DOWN_MS).start();
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            } else if (action == MotionEvent.ACTION_UP
                    || action == MotionEvent.ACTION_CANCEL) {
                springBack(v);
            }
            // Returning false keeps the normal click and pressed/ripple states working.
            return false;
        });
    }

    /** Gives the matching on-screen control a visible tap even when the toolbar icon was used. */
    private void pulseButton(View view) {
        if (view == null) {
            return;
        }
        view.animate().cancel();
        view.animate().scaleX(PRESS_SCALE).scaleY(PRESS_SCALE)
                .setDuration(PRESS_DOWN_MS)
                .withEndAction(() -> {
                    if (view.isAttachedToWindow()) {
                        springBack(view);
                    }
                })
                .start();
    }

    private void springBack(View view) {
        view.animate().cancel();
        view.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(PRESS_UP_MS)
                .setInterpolator(pressSpring)
                .start();
    }

    private void openOsmAttribution() {
        WebViewActivity.open(requireContext(),
                getString(R.string.osm_copyright_url), getString(R.string.web_title_osm));
    }

    private void selectCategory(String newCategory) {
        category = newCategory == null ? "" : newCategory;
        updateChips();
        load();
    }

    private void attachPriceBoard() {
        priceBoard = (PriceBoardFragment) getChildFragmentManager()
                .findFragmentById(R.id.price_board_container);
        if (priceBoard == null) {
            priceBoard = new PriceBoardFragment();
            getChildFragmentManager().beginTransaction()
                    .replace(R.id.price_board_container, priceBoard)
                    .commit();
        }
    }

    private void showPricesTab(boolean showPrices) {
        pricesTab = showPrices;
        updateTabStyles();
        updateTabContent();
        updateOriginUi();
    }

    private void updateTabStyles() {
        styleToggle(tabPlaces, !pricesTab);
        styleToggle(tabPrices, pricesTab);
    }

    private void updateTabContent() {
        placesContent.setVisibility(pricesTab ? View.GONE : View.VISIBLE);
        pricesContainer.setVisibility(pricesTab ? View.VISIBLE : View.GONE);
        // Map/list switch, radius and Places toolbar actions only apply to Places.
        btnViewToggle.setVisibility(pricesTab ? View.GONE : View.VISIBLE);
        if (radiusGroup != null) {
            radiusGroup.setVisibility(pricesTab ? View.GONE : View.VISIBLE);
        }
        updateToolbarForTab();
        if (priceBoard != null) {
            priceBoard.setActive(pricesTab);
        }
    }

    private void updateToolbarForTab() {
        if (toolbar == null || toolbar.getMenu() == null) {
            return;
        }
        android.view.Menu menu = toolbar.getMenu();
        for (int i = 0; i < menu.size(); i++) {
            menu.getItem(i).setVisible(!pricesTab);
        }
        if (pricesTab && searchItem != null && searchItem.isActionViewExpanded()) {
            ignoreSearchChanges = true;
            searchItem.collapseActionView();
            ignoreSearchChanges = false;
        }
    }

    private void updateChips() {
        styleToggle(chipAll, category.isEmpty());
        styleToggle(chipVet, Place.VET.equals(category));
        styleToggle(chipShop, Place.SHOP.equals(category));
        styleToggle(chipShelter, Place.SHELTER.equals(category));
        styleToggle(chip24h, only24);
    }

    /** Active pills are teal; inactive pills are white. Both themes use the same green family. */
    private void styleToggle(TextView pill, boolean active) {
        pill.setBackgroundResource(active ? R.drawable.bg_btn_primary : R.drawable.bg_pill_white);
        pill.setTextColor(ContextCompat.getColor(requireContext(),
                active ? R.color.pp_on_primary : R.color.pp_secondary));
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

    // ------------------------------------------------------- map / list / location

    private void toggleMapMode() {
        mapMode = !mapMode;
        updateViewMode();
    }

    private void updateViewMode() {
        if (listContainer == null || mapContainer == null || btnViewToggle == null) {
            return;
        }
        // Stage 5: the map can also show with zero places so "Use my location" can
        // always present the user marker and centre on the fix. The empty illustration
        // is only for list mode.
        boolean showList = !emptyResults && !mapMode;
        boolean showMap = mapMode;
        listContainer.setVisibility(showList ? View.VISIBLE : View.GONE);
        mapContainer.setVisibility(showMap ? View.VISIBLE : View.GONE);
        if (emptyState != null) {
            emptyState.setVisibility(emptyResults && !mapMode ? View.VISIBLE : View.GONE);
        }
        if (tvMapLinesNote != null) {
            boolean showLinesNote = showMap && shouldShowUserMarker() && mapCardPlace == null;
            tvMapLinesNote.setVisibility(showLinesNote ? View.VISIBLE : View.GONE);
        }
        btnViewToggle.setText(mapMode ? R.string.view_list : R.string.view_map);
        btnViewToggle.setCompoundDrawablesRelativeWithIntrinsicBounds(
                mapMode ? R.drawable.ic_list : R.drawable.ic_map, 0, 0, 0);

        if (showMap && mapOverlaysDirty) {
            updateMapMarkers(displayedPlaces);
        }
        if (showMap && resumed) {
            if (!mapHasCentered) {
                centerMapOnOrigin();
            }
            resumeMapIfNeeded();
        } else {
            pauseMapIfNeeded();
        }
    }

    private void resumeMapIfNeeded() {
        if (mapView != null && !mapResumed) {
            mapView.onResume();
            mapResumed = true;
        }
    }

    private void pauseMapIfNeeded() {
        if (mapView != null && mapResumed) {
            mapView.onPause();
            mapResumed = false;
        }
    }

    /**
     * Called by the toolbar my-location action and the map button. It always switches
     * to the Places tab + map, clears a city-browse choice, asks for permission if
     * needed, and on success centres the map on the fresh fix.
     */
    private void locateMe() {
        if (!isAdded() || getView() == null) {
            return;
        }
        locationTried = true;
        locatePresentsMap = true;
        if (locating) {
            // A request is already running. Recenter the map at once and let the
            // preview/final callback glide when its answer arrives.
            if (!browseCity.isEmpty()) {
                browseCity = "";
                syncCitySpinner();
                resolveOrigin();
            }
            mapHasCentered = false;
            switchToMapTab();
            updateOriginUi();
            load();
            return;
        }

        boolean hadBrowseCity = !browseCity.isEmpty();
        if (hadBrowseCity) {
            browseCity = "";
            syncCitySpinner();
            resolveOrigin();
        }
        locationNotice = "";
        hideBanner();
        mapHasCentered = false;
        switchToMapTab();
        updateOriginUi();
        if (hadBrowseCity) {
            load();
        }
        if (tvCity != null) {
            tvCity.setText(R.string.location_finding);
        }

        if (!LocationHelper.hasPermission(requireContext())) {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
            return;
        }
        if (!LocationHelper.isLocationEnabled(requireContext())) {
            locatePresentsMap = false;
            onLocationFailed(R.string.location_denied_city);
            UiUtils.showLocationSettingsDialog(requireActivity());
            return;
        }
        requestDeviceLocation();
    }

    /** Shows the map inside the Places tab, without changing the current filters. */
    private void switchToMapTab() {
        pricesTab = false;
        mapMode = true;
        updateTabStyles();
        updateTabContent();
        updateOriginUi();
        updateViewMode();
    }

    private void requestDeviceLocation() {
        if (locating || !isAdded() || getView() == null) {
            return;
        }
        locating = true;
        locationTried = true;
        if (tvCity != null) {
            tvCity.setText(R.string.location_finding);
        }

        LocationHelper.requestSingle(requireContext().getApplicationContext(),
                new LocationHelper.Callback() {
                    @Override
                    public void onLocationPreview(double lat, double lng, float accuracyMeters) {
                        onDeviceLocationPreview(lat, lng, accuracyMeters);
                    }

                    @Override
                    public void onLocation(double lat, double lng, float accuracyMeters) {
                        locating = false;
                        if (!isAdded() || getView() == null || adapter == null || prefs == null) {
                            return;
                        }
                        if (!LocationHelper.isValidFix(lat, lng)) {
                            onLocationFailed(R.string.location_unavailable);
                            return;
                        }
                        onDeviceLocationFound(lat, lng, accuracyMeters);
                    }

                    @Override
                    public void onUnavailable() {
                        locating = false;
                        if (!isAdded() || getView() == null || prefs == null) {
                            return;
                        }
                        onLocationFailed(R.string.location_unavailable);
                    }
                });
    }

    /**
     * Uses the last-known fix immediately while the fresh request keeps running.
     * This fills the list/map from cache without pretending the city detection is final.
     */
    private void onDeviceLocationPreview(double lat, double lng, float accuracyMeters) {
        if (!locating || !isAdded() || getView() == null
                || adapter == null || prefs == null) {
            return;
        }
        if (!LocationHelper.isValidFix(lat, lng)) {
            return;
        }
        // If the user has chosen city browsing, a late preview must not pull them back.
        if (!browseCity.isEmpty() && !locatePresentsMap) {
            return;
        }
        deviceLat = lat;
        deviceLng = lng;
        hasDeviceFix = true;
        deviceAccuracyMeters = accuracyMeters > 0
                && !Float.isNaN(accuracyMeters) && !Float.isInfinite(accuracyMeters)
                ? accuracyMeters : 0;
        mapHasCentered = false;
        resolveOrigin();
        updateOriginUi();
        load();
    }

    /** Saves the fixed location as the search origin and updates the detection. */
    private void onDeviceLocationFound(double lat, double lng, float accuracyMeters) {
        prefs.detectCityFromLocation(lat, lng);
        deviceLat = lat;
        deviceLng = lng;
        hasDeviceFix = true;
        deviceAccuracyMeters = accuracyMeters > 0
                && !Float.isNaN(accuracyMeters) && !Float.isInfinite(accuracyMeters)
                ? accuracyMeters : 0;

        boolean presentMap = locatePresentsMap;
        locatePresentsMap = false;
        if (presentMap) {
            // An explicit "Use my location" means near me, not city browse.
            browseCity = "";
            syncCitySpinner();
        }
        mapHasCentered = false;
        resolveOrigin();
        updateOriginUi();
        clearLocationNotice();
        if (presentMap) {
            showMapAtOrigin();
        }
        load();
        refreshPlaces(false);
        if (presentMap) {
            Toast.makeText(requireContext(), R.string.location_found, Toast.LENGTH_SHORT).show();
        }
    }

    /** Brings the map forward and centres it on the current origin. */
    private void showMapAtOrigin() {
        pricesTab = false;
        mapMode = true;
        mapHasCentered = false;
        updateTabStyles();
        updateTabContent();
        updateOriginUi();
        updateViewMode();
        if (resumed && mapView != null) {
            mapView.invalidate();
        }
    }

    /** Denied permission or no fix: fall back to the detected city centre or show help. */
    private void onLocationFailed(int messageRes) {
        locating = false;
        locatePresentsMap = false;
        if (!isAdded() || getView() == null || prefs == null || adapter == null) {
            return;
        }
        hasDeviceFix = false;
        deviceLat = 0;
        deviceLng = 0;
        deviceAccuracyMeters = 0;
        mapHasCentered = false;
        resolveOrigin();
        String notice = locationFailureText(messageRes);
        locationNotice = notice;
        updateOriginUi();
        load();
        refreshPlaces(false);
        showBanner(notice, true, true);
    }

    private String locationFailureText(int messageRes) {
        if (prefs.getDetectedCity() != null) {
            return getString(messageRes);
        }
        if (messageRes == R.string.location_unavailable) {
            return getString(R.string.location_unavailable_needed);
        }
        return getString(R.string.location_denied_needed);
    }

    private void updateOriginUi() {
        if (tvCity == null) {
            return;
        }
        String city = activeCityName();
        if (pricesTab) {
            if (city != null && !city.isEmpty()) {
                tvCity.setText(getString(R.string.prices_in_city, city));
            } else {
                tvCity.setText(R.string.prices_choose_city_title);
            }
            if (priceBoard != null) {
                priceBoard.setCity(city);
            }
            return;
        }
        if (usingDeviceLocation) {
            tvCity.setText(getString(R.string.explore_near_you_radius, radiusKm));
        } else if (locating) {
            tvCity.setText(R.string.location_finding);
        } else if (hasOrigin() && city != null && !city.isEmpty()) {
            tvCity.setText(getString(R.string.explore_city_radius, city, radiusKm));
        } else {
            tvCity.setText(R.string.explore_no_origin);
        }
        if (priceBoard != null) {
            priceBoard.setCity(city);
        }
    }

    private void clearLocationNotice() {
        locationNotice = "";
        hideBanner();
    }

    private void setLocationNotice(String message) {
        locationNotice = message == null ? "" : message;
        showBanner(locationNotice, true, true);
    }

    /** After a refresh, bring back a location notice if one is still relevant. */
    private void restoreBannerAfterLoad() {
        if (locationNotice != null && !locationNotice.isEmpty()) {
            showBanner(locationNotice, true, true);
        } else {
            hideBanner();
        }
    }

    private double zoomForRadiusKm() {
        switch (PlaceArea.normalizeRadiusKm(radiusKm)) {
            case 5:
                return 13.0;
            case 15:
                return 11.5;
            case 20:
                return 11.0;
            case 25:
                return 10.5;
            case 30:
                return 10.0;
            default:
                return 12.0;
        }
    }

    private void centerMapOnOrigin() {
        if (mapView == null) {
            return;
        }
        GeoPoint target;
        double zoom;
        if (hasOrigin()) {
            target = new GeoPoint(originLat, originLng);
            zoom = zoomForRadiusKm();
        } else {
            target = new GeoPoint(PAKISTAN_LAT, PAKISTAN_LNG);
            zoom = COUNTRY_ZOOM;
        }
        // Glide instead of jumping so a new fix or radius change is easy to follow.
        mapView.getController().animateTo(target, zoom, MAP_ANIM_MS);
        mapHasCentered = true;
    }

    private boolean shouldShowUserMarker() {
        return usingDeviceLocation && hasDeviceFix
                && LocationHelper.isValidFix(deviceLat, deviceLng);
    }

    private void updateMapMarkers(List<Place> places) {
        if (mapView == null) {
            return;
        }
        mapView.getOverlays().removeAll(dynamicOverlays);
        dynamicOverlays.clear();

        boolean drawUser = shouldShowUserMarker();
        if (drawUser) {
            // Accuracy circle from the GPS value (osmdroid builds a real metre circle).
            if (deviceAccuracyMeters > 0
                    && !Double.isNaN(deviceAccuracyMeters)
                    && !Double.isInfinite(deviceAccuracyMeters)) {
                Polygon accuracy = new Polygon(mapView);
                accuracy.setPoints(Polygon.pointsAsCircle(
                        new GeoPoint(deviceLat, deviceLng), deviceAccuracyMeters));
                accuracy.setFillColor(ContextCompat.getColor(requireContext(),
                        R.color.pp_map_accuracy_fill));
                accuracy.setStrokeColor(ContextCompat.getColor(requireContext(),
                        R.color.pp_map_accuracy_stroke));
                accuracy.setStrokeWidth(dp(1));
                mapView.getOverlays().add(accuracy);
                dynamicOverlays.add(accuracy);
            }
            // Straight guide lines from the user marker to each shown pinned place.
            if (places != null) {
                int lineColor = ContextCompat.getColor(requireContext(), R.color.pp_map_line);
                for (Place p : places) {
                    if (p == null || !p.hasCoordinates()) {
                        continue;
                    }
                    Polyline line = new Polyline(mapView);
                    List<GeoPoint> points = new ArrayList<>(2);
                    points.add(new GeoPoint(deviceLat, deviceLng));
                    points.add(new GeoPoint(p.getLat(), p.getLng()));
                    line.setPoints(points);
                    line.setGeodesic(false);
                    line.setColor(lineColor);
                    line.setWidth(dp(2));
                    line.setVisible(true);
                    mapView.getOverlays().add(line);
                    dynamicOverlays.add(line);
                }
            }
        }

        if (places != null) {
            for (Place p : places) {
                if (p != null && p.hasCoordinates()) {
                    Marker marker = buildPlaceMarker(p);
                    if (marker != null) {
                        mapView.getOverlays().add(marker);
                        dynamicOverlays.add(marker);
                    }
                }
            }
        }
        if (drawUser) {
            Marker marker = buildUserMarker();
            if (marker != null) {
                mapView.getOverlays().add(marker);
                dynamicOverlays.add(marker);
            }
        }
        if (tvMapLinesNote != null) {
            tvMapLinesNote.setVisibility(drawUser && mapCardPlace == null
                    ? View.VISIBLE : View.GONE);
        }
        mapOverlaysDirty = false;
        mapView.invalidate();
    }

    private Marker buildPlaceMarker(Place p) {
        Drawable icon = ContextCompat.getDrawable(requireContext(), pinIconFor(p.getCategory()));
        if (icon == null) {
            return null;
        }
        icon = icon.mutate();
        icon.setBounds(0, 0, dp(34), dp(45));
        Marker marker = new Marker(mapView);
        marker.setPosition(new GeoPoint(p.getLat(), p.getLng()));
        marker.setIcon(icon);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marker.setTitle(p.getName());
        marker.setRelatedObject(p);
        marker.setOnMarkerClickListener((clicked, map) -> {
            Object related = clicked.getRelatedObject();
            if (related instanceof Place) {
                showMapCard((Place) related);
            }
            return true;
        });
        return marker;
    }

    private Marker buildUserMarker() {
        Drawable icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_pin_you);
        if (icon == null) {
            return null;
        }
        icon = icon.mutate();
        icon.setBounds(0, 0, dp(30), dp(30));
        Marker marker = new Marker(mapView);
        marker.setPosition(new GeoPoint(deviceLat, deviceLng));
        marker.setIcon(icon);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
        marker.setTitle(getString(R.string.your_location));
        marker.setOnMarkerClickListener((clicked, map) -> true);
        return marker;
    }

    private int pinIconFor(String placeCategory) {
        if (Place.SHELTER.equals(placeCategory)) {
            return R.drawable.ic_pin_shelter;
        }
        if (Place.SHOP.equals(placeCategory)) {
            return R.drawable.ic_pin_shop;
        }
        return R.drawable.ic_pin_vet;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void showMapCard(Place p) {
        if (p == null || mapPlaceCard == null) {
            return;
        }
        selectedPlaceId = p.getId();
        bindMapCard(p);
        mapPlaceCard.setVisibility(View.VISIBLE);
        if (tvMapLinesNote != null) {
            tvMapLinesNote.setVisibility(View.GONE);
        }
    }

    private void bindMapCard(Place p) {
        if (p == null || mapPlaceCard == null) {
            return;
        }
        mapCardPlace = p;
        PlaceBadges.bindCategory(tvMapCategory, imgMapCategory, p.getCategory());
        tvMapName.setText(p.getName() == null ? "" : p.getName());
        tvMapAddress.setText(p.getAddress() == null ? "" : p.getAddress());
        tvMapAddress.setVisibility(p.getAddress() == null || p.getAddress().trim().isEmpty()
                ? View.GONE : View.VISIBLE);
        PlaceBadges.bind24h(tvMap24h);
        tvMap24h.setVisibility(p.isOpen24() ? View.VISIBLE : View.GONE);
        PlaceBadges.bindSource(tvMapSource, p.getSource());

        boolean hasOrigin = originLat != 0 || originLng != 0;
        double distance = hasOrigin ? GeoUtils.distanceKm(originLat, originLng, p) : -1;
        if (distance >= 0) {
            tvMapDistance.setVisibility(View.VISIBLE);
            tvMapDistance.setText(getString(R.string.distance_away, distance));
        } else {
            tvMapDistance.setVisibility(View.GONE);
        }

        boolean favourite = p.isFavourite();
        btnMapFavourite.setImageResource(favourite
                ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        btnMapFavourite.setColorFilter(ContextCompat.getColor(requireContext(),
                favourite ? R.color.pp_error : R.color.pp_text_secondary));
        btnMapFavourite.setContentDescription(getString(favourite
                ? R.string.remove_favourite : R.string.add_favourite));

        boolean hasPhone = GeoUtils.hasPhone(p);
        boolean hasWhatsApp = GeoUtils.hasWhatsApp(p);
        layoutMapActions(hasPhone, hasWhatsApp);
    }

    private void layoutMapActions(boolean hasPhone, boolean hasWhatsApp) {
        btnMapCall.setVisibility(hasPhone ? View.VISIBLE : View.GONE);
        btnMapWhatsapp.setVisibility(hasWhatsApp ? View.VISIBLE : View.GONE);
        int gap = dp(8);
        LinearLayout.LayoutParams callLp =
                (LinearLayout.LayoutParams) btnMapCall.getLayoutParams();
        callLp.setMarginStart(0);
        btnMapCall.setLayoutParams(callLp);
        LinearLayout.LayoutParams waLp =
                (LinearLayout.LayoutParams) btnMapWhatsapp.getLayoutParams();
        waLp.setMarginStart(hasPhone ? gap : 0);
        btnMapWhatsapp.setLayoutParams(waLp);
        LinearLayout.LayoutParams dirLp =
                (LinearLayout.LayoutParams) btnMapDirections.getLayoutParams();
        dirLp.setMarginStart(hasPhone || hasWhatsApp ? gap : 0);
        btnMapDirections.setLayoutParams(dirLp);
    }

    private void hideMapCard() {
        selectedPlaceId = 0;
        mapCardPlace = null;
        if (mapPlaceCard != null) {
            mapPlaceCard.setVisibility(View.GONE);
        }
        if (tvMapLinesNote != null) {
            tvMapLinesNote.setVisibility(mapMode && shouldShowUserMarker()
                    ? View.VISIBLE : View.GONE);
        }
    }

    // ------------------------------------------------------- lifecycle / data

    @Override
    public void onResume() {
        super.onResume();
        if (prefs == null || adapter == null) {
            return;
        }
        resumed = true;
        adapter.setCurrentUid(new SessionManager(requireContext()).getUid());
        resolveOrigin();
        updateOriginUi();
        load();

        // Auto-refresh a fix when permission is already granted; no permission popup here.
        boolean autoLocate = !locationTried && !hasDeviceFix && browseCity.isEmpty()
                && LocationHelper.hasPermission(requireContext())
                && LocationHelper.isLocationEnabled(requireContext());
        if (autoLocate) {
            requestDeviceLocation();
        } else {
            refreshPlaces(false);
        }

        if (mapMode && mapView != null) {
            if (!mapHasCentered) {
                centerMapOnOrigin();
            }
            resumeMapIfNeeded();
        }
    }

    @Override
    public void onPause() {
        resumed = false;
        pauseMapIfNeeded();
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        searchHandler.removeCallbacks(searchLoadRunnable);
        pauseMapIfNeeded();
        if (mapView != null) {
            mapView.onDetach();
        }
        mapView = null;
        mapEventsOverlay = null;
        spinnerCity = null;
        spinnerRadius = null;
        tvMapLinesNote = null;
        dynamicOverlays.clear();
        displayedPlaces.clear();
        mapOverlaysDirty = true;
        super.onDestroyView();
    }

    /**
     * Fetches Overpass around the active origin and radius. Cache key includes
     * GPS coordinates/city + radius, so moving, switching city or changing radius
     * triggers a fresh fetch once per 24 hours.
     *
     * @param force true when the user taps Retry or the Refresh menu item
     */
    private void refreshPlaces(boolean force) {
        if (fetching || prefs == null || !isAdded() || getView() == null) {
            return;
        }
        if (!hasOrigin()) {
            progressLoading.setVisibility(View.GONE);
            setLocationNotice(getString(R.string.explore_location_needed));
            return;
        }
        if (!NetworkUtils.isOnline(requireContext())) {
            progressLoading.setVisibility(View.GONE);
            // Retry is useful here: the phone may be back online when the user taps it.
            showBanner(getString(R.string.places_offline), true, false);
            return;
        }
        final String queryKey = currentCacheKey();
        long now = System.currentTimeMillis();
        boolean needsFetch = SyncPolicy.shouldRefreshOsm(
                prefs.getOsmSyncKey(), prefs.getOsmSyncAt(), queryKey, now, OSM_CACHE_MS, force);
        if (!needsFetch) {
            restoreBannerAfterLoad();
            return;
        }

        final String cityLabel = activeCityName();
        if (cityLabel == null || cityLabel.isEmpty()) {
            progressLoading.setVisibility(View.GONE);
            setLocationNotice(getString(R.string.explore_location_needed));
            return;
        }
        final double queryLat = originLat;
        final double queryLng = originLng;
        final int queryRadius = radiusKm;
        String originName = usingDeviceLocation
                ? getString(R.string.your_location)
                : getString(R.string.city_centre_label, cityLabel);
        final String fallbackAddress =
                getString(R.string.osm_address_fallback, originName);

        fetching = true;
        progressLoading.setVisibility(View.VISIBLE);
        hideBanner();
        OverpassRepository.fetchAndCache(requireContext().getApplicationContext(),
                queryLat, queryLng, queryRadius, cityLabel, fallbackAddress,
                new OverpassRepository.Callback() {
                    @Override
                    public void onSuccess(int fetchedCount) {
                        fetching = false;
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        progressLoading.setVisibility(View.GONE);
                        if (!queryKey.equals(currentCacheKey())) {
                            // The user changed city/radius/fix while this request was running.
                            refreshPlaces(false);
                            return;
                        }
                        prefs.setOsmSync(queryKey, System.currentTimeMillis());
                        load();
                        if (fetchedCount == 0) {
                            showBanner(getString(R.string.places_no_osm_results,
                                    queryRadius, originDescription()), false, false);
                        } else {
                            restoreBannerAfterLoad();
                        }
                    }

                    @Override
                    public void onError(String message) {
                        fetching = false;
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        progressLoading.setVisibility(View.GONE);
                        if (!queryKey.equals(currentCacheKey())) {
                            refreshPlaces(false);
                            return;
                        }
                        showBanner(message, true, false);
                        load();
                    }
                });
    }

    private void showBanner(String message, boolean showRetry) {
        showBanner(message, showRetry, false);
    }

    private void showBanner(String message, boolean showRetry, boolean retryLocates) {
        if (statusBanner == null) {
            return;
        }
        tvStatus.setText(message);
        bannerRetryLocates = showRetry && retryLocates;
        btnRetry.setVisibility(showRetry ? View.VISIBLE : View.GONE);
        statusBanner.setVisibility(View.VISIBLE);
    }

    private void hideBanner() {
        bannerRetryLocates = false;
        if (statusBanner != null) {
            statusBanner.setVisibility(View.GONE);
            btnRetry.setVisibility(View.GONE);
        }
    }

    /** Radius filter first, then search/category/sort rules in pure Java. */
    private void load() {
        if (db == null || adapter == null || tvResultCount == null || prefs == null) {
            return;
        }
        List<Place> all = db.getExplorePlaces();
        List<Place> scoped;
        if (!hasOrigin()) {
            scoped = new ArrayList<>();
        } else if (usingDeviceLocation) {
            // Near me: only pinned places inside the chosen radius of the live fix.
            scoped = PlaceArea.filterByRadius(all, originLat, originLng, radiusKm);
        } else {
            // City browse / fallback: radius around that city centre.
            String city = activeCityName();
            if (city == null || city.isEmpty()) {
                scoped = new ArrayList<>();
            } else {
                scoped = PlaceArea.filterForCityBrowse(all, city, radiusKm);
            }
        }

        PlaceFilter.Options opt = new PlaceFilter.Options();
        opt.category = category;
        opt.query = query;
        opt.only24 = only24;
        opt.sortBy = sortBy;
        opt.originLat = originLat;
        opt.originLng = originLng;

        List<Place> places = PlaceFilter.apply(scoped, opt);
        adapter.setOrigin(originLat, originLng);
        adapter.submit(places);
        if (hasOrigin()) {
            tvResultCount.setText(getString(R.string.places_found_within,
                    places.size(), radiusKm, originDescription()));
        } else {
            tvResultCount.setText("");
        }

        emptyResults = places.isEmpty();
        boolean filtered = !query.trim().isEmpty() || !category.isEmpty() || only24;
        if (!hasOrigin()) {
            tvEmpty.setText(R.string.places_empty_no_origin);
        } else if (!query.trim().isEmpty()) {
            String term = query.trim();
            String askedCity = CityCoords.normalize(term);
            String activeCity = activeCityName();
            if (askedCity != null && !askedCity.isEmpty()
                    && (activeCity == null || !askedCity.equalsIgnoreCase(activeCity))) {
                tvEmpty.setText(getString(R.string.places_empty_search_city,
                        term, askedCity));
            } else {
                tvEmpty.setText(getString(R.string.places_empty_search,
                        term, radiusKm, originDescription()));
            }
        } else if (filtered) {
            tvEmpty.setText(R.string.places_empty_filtered);
        } else {
            tvEmpty.setText(getString(R.string.places_empty_radius, radiusKm));
        }
        displayedPlaces = new ArrayList<>(places);
        mapOverlaysDirty = true;
        updateViewMode();

        // Keep an open bottom card in step with favourite/filter/refresh changes.
        if (selectedPlaceId != 0) {
            Place selected = null;
            for (Place p : places) {
                if (p != null && p.getId() == selectedPlaceId) {
                    selected = p;
                    break;
                }
            }
            if (selected != null) {
                showMapCard(selected);
            } else {
                hideMapCard();
            }
        }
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
        outState.putBoolean(STATE_MAP_MODE, mapMode);
        outState.putString(STATE_BROWSE_CITY, browseCity);
        outState.putBoolean(STATE_HAS_DEVICE_FIX, hasDeviceFix);
        outState.putDouble(STATE_DEVICE_LAT, deviceLat);
        outState.putDouble(STATE_DEVICE_LNG, deviceLng);
        outState.putDouble(STATE_DEVICE_ACCURACY, deviceAccuracyMeters);
        outState.putLong(STATE_SELECTED_PLACE, selectedPlaceId);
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
        p.setFavourite(newValue);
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
