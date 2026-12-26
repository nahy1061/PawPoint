package com.example.pawpoint;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.dialog.PetEditDialogFragment;
import com.example.pawpoint.fragment.RemindersFragment;
import com.example.pawpoint.fragment.SpendingFragment;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.util.PetAvatar;
import com.example.pawpoint.util.PetDeletion;
import com.example.pawpoint.util.PetFormat;
import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.UiUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;

/**
 * One pet's screen with Reminders and Spending tabs. Opened from My Pets, Home
 * quick actions and reminder notifications.
 */
public class PetDetailActivity extends AppCompatActivity {

    public static final String EXTRA_PET_ID = "extra_pet_id";
    public static final String EXTRA_TAB = "extra_tab";
    public static final String EXTRA_ACTION = "extra_action";
    public static final String ACTION_ADD_REMINDER = "add_reminder";
    public static final String ACTION_SCAN_CARD = "scan_card";

    private static final int[] TAB_TITLES = {R.string.tab_reminders, R.string.tab_spending};

    private long petId = -1;
    private String uid = "";
    private DBHelper db;
    private Pet currentPet;
    private ImageView avatar;
    private TextView initial;
    private TextView name;
    private TextView meta;
    private TextView breed;
    private TextView born;

    public static Intent intentFor(Context context, long petId) {
        return intentForAction(context, petId, "");
    }

    /** action is empty, ACTION_ADD_REMINDER or ACTION_SCAN_CARD. */
    public static Intent intentForAction(Context context, long petId, String action) {
        Intent intent = new Intent(context, PetDetailActivity.class);
        intent.putExtra(EXTRA_PET_ID, petId);
        intent.putExtra(EXTRA_TAB, 0);
        intent.putExtra(EXTRA_ACTION, action == null ? "" : action);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_pet_detail);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar),
                R.string.title_pet_details);

        petId = getIntent().getLongExtra(EXTRA_PET_ID, -1);
        uid = new SessionManager(this).getUid();
        db = DBHelper.getInstance(this);
        if (petId <= 0 || uid.isEmpty()) {
            Toast.makeText(this, R.string.pet_not_found, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        avatar = findViewById(R.id.img_detail_avatar);
        initial = findViewById(R.id.tv_detail_initial);
        name = findViewById(R.id.tv_detail_name);
        meta = findViewById(R.id.tv_detail_meta);
        breed = findViewById(R.id.tv_detail_breed);
        born = findViewById(R.id.tv_detail_born);

        ImageButton edit = findViewById(R.id.btn_edit_pet);
        ImageButton delete = findViewById(R.id.btn_delete_pet);
        edit.setOnClickListener(v -> PetEditDialogFragment.newInstance(petId)
                .show(getSupportFragmentManager(), "pet_edit"));
        delete.setOnClickListener(v -> confirmDelete());

        getSupportFragmentManager().setFragmentResultListener(PetEditDialogFragment.RESULT_KEY,
                this, (key, result) -> loadPet());

        ViewPager2 pager = findViewById(R.id.view_pager);
        TabLayout tabs = findViewById(R.id.tab_layout);
        String action = getIntent().getStringExtra(EXTRA_ACTION);
        pager.setAdapter(new PagerAdapter(this, petId, action == null ? "" : action));
        new TabLayoutMediator(tabs, pager,
                (tab, position) -> tab.setText(TAB_TITLES[position])).attach();

        int startTab = getIntent().getIntExtra(EXTRA_TAB, 0);
        if (savedInstanceState == null && startTab > 0 && startTab < TAB_TITLES.length) {
            pager.setCurrentItem(startTab, false);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isFinishing()) {
            loadPet();
        }
    }

    private void loadPet() {
        if (db == null || petId <= 0) {
            return;
        }
        Pet pet = db.getPet(petId, uid);
        if (pet == null) {
            Toast.makeText(this, R.string.pet_not_found, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        currentPet = pet;
        PetAvatar.bind(avatar, initial, pet);
        name.setText(pet.getName());
        meta.setText(PetFormat.meta(this, pet));
        String breedText = pet.getBreed().trim();
        breed.setVisibility(breedText.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
        breed.setText(breedText);
        String bornText = PetFormat.birthText(this, pet);
        born.setVisibility(bornText.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
        born.setText(bornText);
    }

    private void confirmDelete() {
        if (currentPet == null) {
            return;
        }
        final Pet pet = currentPet;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_pet_title)
                .setMessage(getString(R.string.delete_pet_message, pet.getName()))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    boolean deleted = PetDeletion.delete(this, pet);
                    if (!deleted) {
                        Toast.makeText(this, R.string.error_save_changed, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Toast.makeText(this, R.string.pet_deleted, Toast.LENGTH_SHORT).show();
                    finish();
                })
                .show();
    }

    private static class PagerAdapter extends FragmentStateAdapter {

        private final long petId;
        private final String action;

        PagerAdapter(@NonNull FragmentActivity activity, long petId, String action) {
            super(activity);
            this.petId = petId;
            this.action = action;
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            if (position == 0) {
                return RemindersFragment.newInstance(petId, action);
            }
            return SpendingFragment.newInstance(petId);
        }

        @Override
        public int getItemCount() {
            return 2;
        }
    }
}
