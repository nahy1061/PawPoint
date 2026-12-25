package com.example.pawpoint;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.UiUtils;
import com.google.android.material.navigation.NavigationView;

/**
 * Dashboard. A2: grid of module cards. A3: navigation drawer + options menu.
 */
public class MainActivity extends AppCompatActivity {

    private DrawerLayout drawer;
    private NavigationView navView;
    private SessionManager session;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        UiUtils.applyInsets(findViewById(R.id.root));

        session = new SessionManager(this);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.dashboard_title);
        }

        drawer = findViewById(R.id.drawer_layout);
        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                this, drawer, toolbar, R.string.drawer_open, R.string.drawer_close);
        drawer.addDrawerListener(toggle);
        toggle.syncState();

        navView = findViewById(R.id.nav_view);
        navView.setNavigationItemSelectedListener(this::onDrawerItemSelected);

        View header = navView.getHeaderView(0);
        ((TextView) header.findViewById(R.id.nav_user_name)).setText(session.getName());
        ((TextView) header.findViewById(R.id.nav_user_email)).setText(session.getEmail());

        ((TextView) findViewById(R.id.tv_greeting)).setText(getString(R.string.greeting, session.getName()));

        findViewById(R.id.card_vets).setOnClickListener(v -> openPlaces(0));
        findViewById(R.id.card_shops).setOnClickListener(v -> openPlaces(1));
        findViewById(R.id.card_shelters).setOnClickListener(v -> openPlaces(2));
        findViewById(R.id.card_favourites).setOnClickListener(v -> openScreen(FavouritesActivity.class));
        findViewById(R.id.card_emergency).setOnClickListener(v -> openScreen(EmergencyActivity.class));
        findViewById(R.id.card_profile).setOnClickListener(v -> openScreen(ProfileActivity.class));

        // Back button closes the drawer first
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawer.isDrawerOpen(GravityCompat.START)) {
                    drawer.closeDrawer(GravityCompat.START);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        navView.setCheckedItem(R.id.nav_home);
    }

    private void openPlaces(int tab) {
        Intent intent = new Intent(this, PlacesActivity.class);
        intent.putExtra(PlacesActivity.EXTRA_TAB, tab);
        startActivity(intent);
    }

    private void openScreen(Class<?> screen) {
        startActivity(new Intent(this, screen));
    }

    private boolean onDrawerItemSelected(MenuItem item) {
        int id = item.getItemId();
        drawer.closeDrawer(GravityCompat.START);
        if (id == R.id.nav_vets) {
            openPlaces(0);
        } else if (id == R.id.nav_shops) {
            openPlaces(1);
        } else if (id == R.id.nav_shelters) {
            openPlaces(2);
        } else if (id == R.id.nav_favourites) {
            openScreen(FavouritesActivity.class);
        } else if (id == R.id.nav_emergency) {
            openScreen(EmergencyActivity.class);
        } else if (id == R.id.nav_profile) {
            openScreen(ProfileActivity.class);
        } else if (id == R.id.nav_logout) {
            UiUtils.confirmLogout(this);
        }
        return true;
    }

    // ---- Options menu (A3)

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_profile) {
            openScreen(ProfileActivity.class);
            return true;
        } else if (id == R.id.action_logout) {
            UiUtils.confirmLogout(this);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
