package com.example.pawpoint;

import android.Manifest;
import android.os.Bundle;
import android.view.MenuItem;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;

import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.data.repo.SyncRepository;
import com.example.pawpoint.fragment.CommunityFragment;
import com.example.pawpoint.fragment.ExploreFragment;
import com.example.pawpoint.fragment.GuideFragment;
import com.example.pawpoint.fragment.HomeFragment;
import com.example.pawpoint.fragment.MyPetsFragment;
import com.example.pawpoint.notify.ReminderScheduler;
import com.example.pawpoint.util.LocationHelper;
import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.UiUtils;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationView;

/**
 * App shell (Stage 1): bottom bar with Home, Explore, Guide, Community and My Pets.
 * The drawer is secondary and only opens from Home.
 */
public class MainActivity extends AppCompatActivity {

    private static final String STATE_TAB = "state_tab";

    private DrawerLayout drawer;
    private NavigationView navView;
    private BottomNavigationView bottomNav;
    private SessionManager session;
    private AppPrefs prefs;
    private int currentTab = R.id.nav_home;
    private boolean openExplorePrices;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                boolean granted = LocationHelper.hasPermission(this);
                if (!granted && result != null) {
                    for (Boolean value : result.values()) {
                        if (Boolean.TRUE.equals(value)) {
                            granted = true;
                            break;
                        }
                    }
                }
                if (granted && !LocationHelper.isLocationEnabled(this)) {
                    UiUtils.showLocationSettingsDialog(this);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        UiUtils.applyInsets(findViewById(R.id.root));

        session = new SessionManager(this);
        prefs = new AppPrefs(this);
        drawer = findViewById(R.id.drawer_layout);
        navView = findViewById(R.id.nav_view);
        bottomNav = findViewById(R.id.bottom_nav);

        // Drawer header: who is logged in
        if (navView.getHeaderView(0) != null) {
            android.view.View header = navView.getHeaderView(0);
            ((android.widget.TextView) header.findViewById(R.id.nav_user_name)).setText(session.getName());
            ((android.widget.TextView) header.findViewById(R.id.nav_user_email)).setText(session.getEmail());
        }
        navView.setNavigationItemSelectedListener(this::onDrawerItemSelected);

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id != currentTab) {
                currentTab = id;
                showTab(id);
            } else {
                updateDrawerLock();
            }
            return true;
        });

        if (savedInstanceState == null) {
            currentTab = R.id.nav_home;
            showTab(currentTab);
        } else {
            // The fragment manager restores the fragment; just restore the selection.
            currentTab = savedInstanceState.getInt(STATE_TAB, R.id.nav_home);
            MenuItem item = bottomNav.getMenu().findItem(currentTab);
            if (item != null) {
                item.setChecked(true);
            }
            updateDrawerLock();
        }

        // Stage 2: sync the profile and user-added places with Firestore (best effort).
        SyncRepository.syncIfSignedIn(getApplicationContext());

        // Stage 6: make sure pending reminder checks still exist after an app update or
        // if the phone forgot a job. Existing future work is kept, never duplicated.
        ReminderScheduler.restoreUpcoming(getApplicationContext());

        // Stage 4 follow-up: ask for location once after login, after the first frame.
        if (savedInstanceState == null) {
            findViewById(R.id.root).post(this::promptForLocationOnce);
        }

        // Back: close drawer first, then return to Home, then leave the app.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawer.isDrawerOpen(GravityCompat.START)) {
                    drawer.closeDrawer(GravityCompat.START);
                } else if (currentTab != R.id.nav_home) {
                    bottomNav.setSelectedItemId(R.id.nav_home);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    /**
     * Runs once after login: asks Android for location permission. If permission is
     * already granted but the phone's location switch is off, show the settings guide.
     * A denial just keeps the manual city fallback working.
     */
    private void promptForLocationOnce() {
        if (isFinishing() || isDestroyed() || prefs == null || prefs.isLocationPromptDone()) {
            return;
        }
        prefs.setLocationPromptDone(true);
        if (!LocationHelper.hasPermission(this)) {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
            return;
        }
        if (!LocationHelper.isLocationEnabled(this)) {
            UiUtils.showLocationSettingsDialog(this);
        }
    }

    /** Opens the side drawer. Only Home has the menu button. */
    public void openDrawer() {
        if (drawer != null) {
            drawer.openDrawer(GravityCompat.START);
        }
    }

    /** Lets a fragment switch to another bottom-bar tab, e.g. a Home shortcut. */
    public void selectTab(int id) {
        bottomNav.setSelectedItemId(id);
    }

    /** Home's Cheapest food shortcut opens Explore on the Prices tab. */
    public void openExplorePrices() {
        if (currentTab != R.id.nav_explore) {
            openExplorePrices = true;
        }
        bottomNav.setSelectedItemId(R.id.nav_explore);
    }

    private void showTab(int id) {
        Fragment fragment;
        if (id == R.id.nav_explore) {
            fragment = ExploreFragment.newInstance(openExplorePrices);
            openExplorePrices = false;
        } else if (id == R.id.nav_guide) {
            fragment = new GuideFragment();
        } else if (id == R.id.nav_community) {
            fragment = new CommunityFragment();
        } else if (id == R.id.nav_pets) {
            fragment = new MyPetsFragment();
        } else {
            fragment = new HomeFragment();
        }
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
        updateDrawerLock();
    }

    /** Drawer is secondary: only available while Home is showing. */
    private void updateDrawerLock() {
        boolean onHome = currentTab == R.id.nav_home;
        drawer.setDrawerLockMode(onHome
                ? DrawerLayout.LOCK_MODE_UNLOCKED
                : DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
        if (!onHome && drawer.isDrawerOpen(GravityCompat.START)) {
            drawer.closeDrawer(GravityCompat.START);
        }
    }

    private boolean onDrawerItemSelected(MenuItem item) {
        int id = item.getItemId();
        drawer.closeDrawer(GravityCompat.START);
        if (id == R.id.nav_profile) {
            startActivity(new android.content.Intent(this, ProfileActivity.class));
        } else if (id == R.id.nav_favourites) {
            startActivity(new android.content.Intent(this, FavouritesActivity.class));
        } else if (id == R.id.nav_settings) {
            startActivity(new android.content.Intent(this, SettingsActivity.class));
        } else if (id == R.id.nav_about) {
            startActivity(new android.content.Intent(this, AboutActivity.class));
        } else if (id == R.id.nav_logout) {
            UiUtils.confirmLogout(this);
        }
        return true;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, currentTab);
    }
}
