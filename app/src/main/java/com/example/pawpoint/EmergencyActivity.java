package com.example.pawpoint;

import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.Place;
import com.example.pawpoint.fragment.PlacesFragment;
import com.example.pawpoint.util.PlaceActions;
import com.example.pawpoint.util.UiUtils;

import java.util.List;

/**
 * Emergency screen: lists 24-hour vets and has a one-tap call button.
 * (Nearest-vet by GPS location is planned for a later stage.)
 */
public class EmergencyActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_emergency);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar), R.string.title_emergency);

        findViewById(R.id.btn_emergency_call).setOnClickListener(v -> callTopVet());

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.container, PlacesFragment.newInstance(DBHelper.FILTER_EMERGENCY))
                    .commit();
        }
    }

    private void callTopVet() {
        List<Place> vets = DBHelper.getInstance(this)
                .getPlaces(DBHelper.FILTER_EMERGENCY, "", DBHelper.SORT_RATING);
        if (vets.isEmpty()) {
            Toast.makeText(this, R.string.emergency_none, Toast.LENGTH_SHORT).show();
        } else {
            PlaceActions.call(this, vets.get(0));
        }
    }
}
