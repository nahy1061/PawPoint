package com.example.pawpoint;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.example.pawpoint.data.Place;
import com.example.pawpoint.fragment.PlacesFragment;
import com.example.pawpoint.util.UiUtils;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;

/** A3: tab navigation between Vets, Pet Shops and Shelters. */
public class PlacesActivity extends AppCompatActivity {

    public static final String EXTRA_TAB = "extra_tab";

    private static final int[] TAB_TITLES = {R.string.tab_vets, R.string.tab_shops, R.string.tab_shelters};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_places);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar), R.string.title_places);

        ViewPager2 pager = findViewById(R.id.view_pager);
        TabLayout tabs = findViewById(R.id.tab_layout);

        pager.setAdapter(new PagerAdapter(this));
        new TabLayoutMediator(tabs, pager, (tab, position) -> tab.setText(TAB_TITLES[position])).attach();

        int startTab = getIntent().getIntExtra(EXTRA_TAB, 0);
        if (savedInstanceState == null && startTab >= 0 && startTab < TAB_TITLES.length) {
            pager.setCurrentItem(startTab, false);
        }
    }

    private static class PagerAdapter extends FragmentStateAdapter {

        PagerAdapter(@NonNull FragmentActivity activity) {
            super(activity);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            return PlacesFragment.newInstance(Place.CATEGORIES[position]);
        }

        @Override
        public int getItemCount() {
            return Place.CATEGORIES.length;
        }
    }
}
