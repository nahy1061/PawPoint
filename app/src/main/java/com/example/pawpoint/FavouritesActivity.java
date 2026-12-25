package com.example.pawpoint;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.fragment.PlacesFragment;
import com.example.pawpoint.util.UiUtils;

/** Saved places. Reuses PlacesFragment with the favourites filter. */
public class FavouritesActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_favourites);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar), R.string.title_favourites);

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.container, PlacesFragment.newInstance(DBHelper.FILTER_FAVOURITES))
                    .commit();
        }
    }
}
