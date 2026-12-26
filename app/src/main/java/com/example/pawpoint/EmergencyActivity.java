package com.example.pawpoint;

import android.Manifest;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.Place;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.fragment.PlacesFragment;
import com.example.pawpoint.util.CityCoords;
import com.example.pawpoint.util.EmergencyOrder;
import com.example.pawpoint.util.LocationHelper;
import com.example.pawpoint.util.PlaceActions;
import com.example.pawpoint.util.PlaceArea;
import com.example.pawpoint.util.UiUtils;

import java.util.List;

/**
 * Stage 4-5 Emergency screen: all saved vets, ordered 24-hour first and then nearest to
 * the phone location (or the detected city centre when location is denied/unavailable).
 * A successful fix also updates the city detected for Settings and Home.
 * The call button uses ACTION_DIAL and skips vets that have no saved phone number.
 */
public class EmergencyActivity extends AppCompatActivity {

    private static final String STATE_USING_DEVICE = "state_using_device";
    private static final String STATE_LAT = "state_lat";
    private static final String STATE_LNG = "state_lng";

    private AppPrefs prefs;
    private TextView tvOrigin;
    private double originLat;
    private double originLng;
    private boolean usingDeviceLocation;
    private boolean locating;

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
                if (granted) {
                    if (!LocationHelper.isLocationEnabled(EmergencyActivity.this)) {
                        onLocationFailed(R.string.location_denied_city);
                        UiUtils.showLocationSettingsDialog(EmergencyActivity.this);
                    } else {
                        requestDeviceLocation();
                    }
                } else {
                    onLocationFailed(R.string.location_denied_city);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_emergency);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar), R.string.title_emergency);

        tvOrigin = findViewById(R.id.tv_emergency_origin);
        prefs = new AppPrefs(this);
        findViewById(R.id.btn_emergency_call).setOnClickListener(v -> callTopVet());
        findViewById(R.id.btn_emergency_use_location).setOnClickListener(v -> locateMe());

        if (savedInstanceState != null) {
            usingDeviceLocation = savedInstanceState.getBoolean(STATE_USING_DEVICE, false);
            originLat = savedInstanceState.getDouble(STATE_LAT, 0);
            originLng = savedInstanceState.getDouble(STATE_LNG, 0);
        } else {
            applyCityOrigin();
        }
        updateOriginLabel();

        if (savedInstanceState == null) {
            showVetList();
            // If permission was granted earlier, try a fresh fix straight away.
            if (LocationHelper.hasPermission(this) && LocationHelper.isLocationEnabled(this)) {
                requestDeviceLocation();
            }
        }
    }

    /** "Use my location" button: request permission only when the user asks for it. */
    private void locateMe() {
        if (locating) {
            return;
        }
        if (!LocationHelper.hasPermission(this)) {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
            return;
        }
        if (!LocationHelper.isLocationEnabled(this)) {
            onLocationFailed(R.string.location_denied_city);
            UiUtils.showLocationSettingsDialog(this);
            return;
        }
        requestDeviceLocation();
    }

    private void requestDeviceLocation() {
        if (locating || isFinishing() || isDestroyed()) {
            return;
        }
        locating = true;
        tvOrigin.setText(R.string.location_finding);
        LocationHelper.requestSingle(getApplicationContext(), new LocationHelper.Callback() {
            @Override
            public void onLocation(double lat, double lng, float accuracyMeters) {
                locating = false;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (!LocationHelper.isValidFix(lat, lng)) {
                    onLocationFailed(R.string.location_unavailable);
                    return;
                }
                prefs.detectCityFromLocation(lat, lng);
                usingDeviceLocation = true;
                originLat = lat;
                originLng = lng;
                updateOriginLabel();
                showVetList();
            }

            @Override
            public void onUnavailable() {
                locating = false;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                onLocationFailed(R.string.location_unavailable);
            }
        });
    }

    /** Denied permission or no fix: show the city ordering and tell the user. */
    private void onLocationFailed(int messageRes) {
        usingDeviceLocation = false;
        applyCityOrigin();
        updateOriginLabel();
        showVetList();
        Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show();
    }

    private void applyCityOrigin() {
        CityCoords.Coords coords = CityCoords.find(prefs.getDetectedCity());
        if (coords != null) {
            originLat = coords.lat;
            originLng = coords.lng;
        } else {
            originLat = 0;
            originLng = 0;
        }
        usingDeviceLocation = false;
    }

    private void updateOriginLabel() {
        if (tvOrigin == null) {
            return;
        }
        if (usingDeviceLocation) {
            tvOrigin.setText(R.string.emergency_origin_you);
        } else {
            String city = prefs.getDetectedCity();
            if (city == null) {
                tvOrigin.setText(R.string.emergency_origin_none);
            } else {
                tvOrigin.setText(getString(R.string.emergency_origin_city, city));
            }
        }
    }

    private void showVetList() {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.container, PlacesFragment.newEmergency(originLat, originLng))
                .commitAllowingStateLoss();
    }

    private void callTopVet() {
        List<Place> vets = DBHelper.getInstance(this)
                .getPlaces(DBHelper.FILTER_EMERGENCY, "", DBHelper.SORT_RATING);
        vets = PlaceArea.filterNear(vets, originLat, originLng);
        List<Place> sorted = EmergencyOrder.sort(vets, originLat, originLng);
        if (sorted.isEmpty()) {
            Toast.makeText(this, R.string.emergency_none, Toast.LENGTH_SHORT).show();
            return;
        }
        Place target = EmergencyOrder.firstWithPhone(sorted);
        if (target == null) {
            Toast.makeText(this, R.string.emergency_no_phone, Toast.LENGTH_SHORT).show();
            return;
        }
        PlaceActions.call(this, target);
    }

    @Override
    protected void onSaveInstanceState(@androidx.annotation.NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_USING_DEVICE, usingDeviceLocation);
        outState.putDouble(STATE_LAT, originLat);
        outState.putDouble(STATE_LNG, originLng);
    }
}
