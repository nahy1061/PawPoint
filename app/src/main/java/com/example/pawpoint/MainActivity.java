package com.example.pawpoint;

import android.os.Bundle;
import android.view.MenuItem;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;

import com.example.pawpoint.data.repo.SyncRepository;
import com.example.pawpoint.fragment.ExploreFragment;
import com.example.pawpoint.fragment.HomeFragment;
import com.example.pawpoint.fragment.PlaceholderFragment;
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
    private int currentTab = R.id.nav_home;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        UiUtils.applyInsets(findViewById(R.id.root));

        session = new SessionManager(this);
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

    private void showTab(int id) {
        Fragment fragment;
        if (id == R.id.nav_explore) {
            fragment = new ExploreFragment();
        } else if (id == R.id.nav_guide) {
            fragment = PlaceholderFragment.newInstance(
                    getString(R.string.shell_guide_title), getString(R.string.shell_guide_message));
        } else if (id == R.id.nav_community) {
            fragment = PlaceholderFragment.newInstance(
                    getString(R.string.shell_community_title), getString(R.string.shell_community_message));
        } else if (id == R.id.nav_pets) {
            fragment = PlaceholderFragment.newInstance(
                    getString(R.string.shell_my_pets_title), getString(R.string.shell_my_pets_message));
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
