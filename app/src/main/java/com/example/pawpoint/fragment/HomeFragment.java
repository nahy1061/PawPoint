package com.example.pawpoint.fragment;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.AllRemindersActivity;
import com.example.pawpoint.EmergencyActivity;
import com.example.pawpoint.MainActivity;
import com.example.pawpoint.PetDetailActivity;
import com.example.pawpoint.PlacesActivity;
import com.example.pawpoint.ProfileActivity;
import com.example.pawpoint.R;
import com.example.pawpoint.adapter.HomeReminderAdapter;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.model.Reminder;
import com.example.pawpoint.model.ReminderWithPet;
import com.example.pawpoint.util.PetPickerDialog;
import com.example.pawpoint.util.ReminderDeckMath;
import com.example.pawpoint.util.SessionManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Home screen: greeting, city, a stacked deck of upcoming reminders, emergency banner,
 * 2x2 quick actions and a clearly labelled sample tip.
 */
public class HomeFragment extends Fragment {

    private static final int MAX_DOTS = 6;
    private static final float PEEK_SCALE = 0.94f;
    private static final float PEEK_ALPHA = 0.88f;
    private static final float PEEK_DROP_DP = 6f;

    private TextView tvCity;
    private TextView reminderTitle;
    private TextView reminderWhen;
    private View reminderEmpty;
    private RecyclerView reminderRecycler;
    private LinearLayoutManager reminderLayoutManager;
    private PagerSnapHelper reminderSnapHelper;
    private HomeReminderAdapter reminderAdapter;
    private View reminderFooter;
    private LinearLayout reminderDots;
    private View reminderHint;
    private ViewTreeObserver.OnPreDrawListener pendingDeckListener;
    private int reminderPage = -1;
    private boolean deckEffectsEnabled = true;
    private SessionManager session;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private int reminderToken = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = new SessionManager(requireContext());
        deckEffectsEnabled = areDeckEffectsEnabled();

        ((TextView) view.findViewById(R.id.tv_greeting))
                .setText(getString(R.string.home_greeting, firstName(session.getName())));
        tvCity = view.findViewById(R.id.tv_city);
        reminderTitle = view.findViewById(R.id.tv_reminder_title);
        reminderWhen = view.findViewById(R.id.tv_reminder_when);
        reminderEmpty = view.findViewById(R.id.home_reminder_empty);
        reminderRecycler = view.findViewById(R.id.recycler_home_reminders);
        reminderFooter = view.findViewById(R.id.home_reminder_footer);
        reminderDots = view.findViewById(R.id.home_reminder_dots);
        reminderHint = view.findViewById(R.id.home_reminder_hint);

        reminderAdapter = new HomeReminderAdapter(this::openAllReminders);
        reminderLayoutManager = new LinearLayoutManager(requireContext(),
                LinearLayoutManager.HORIZONTAL, false);
        reminderRecycler.setLayoutManager(reminderLayoutManager);
        reminderRecycler.setAdapter(reminderAdapter);
        reminderSnapHelper = new PagerSnapHelper();
        reminderSnapHelper.attachToRecyclerView(reminderRecycler);
        reminderRecycler.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                updateReminderDeck();
                updateReminderFooter();
            }

            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    updateReminderDeck();
                    updateReminderFooter();
                }
            }
        });
        reminderRecycler.addOnLayoutChangeListener((v, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) -> {
            updateReminderDeck();
            updateReminderFooter();
        });

        MainActivity main = (MainActivity) requireActivity();

        // Header buttons
        view.findViewById(R.id.btn_menu).setOnClickListener(v -> main.openDrawer());
        view.findViewById(R.id.tv_profile).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ProfileActivity.class)));

        // Search opens the existing place directory until Explore is built
        view.findViewById(R.id.btn_search).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), PlacesActivity.class)));

        // The empty card and each deck page open the ranked list of all pet reminders.
        reminderEmpty.setOnClickListener(v -> openAllReminders());

        // Emergency banner opens the emergency screen
        view.findViewById(R.id.banner_emergency).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EmergencyActivity.class)));

        // Quick actions: pick a pet, or go to My Pets when there are none yet.
        view.findViewById(R.id.card_add_reminder).setOnClickListener(v ->
                openForPet(main, PetDetailActivity.ACTION_ADD_REMINDER));
        view.findViewById(R.id.card_scan).setOnClickListener(v ->
                openForPet(main, PetDetailActivity.ACTION_SCAN_CARD));
        view.findViewById(R.id.card_food).setOnClickListener(v ->
                main.selectTab(R.id.nav_explore));
        view.findViewById(R.id.card_adopt).setOnClickListener(v ->
                main.selectTab(R.id.nav_guide));
    }

    private void openAllReminders() {
        if (getContext() == null) {
            return;
        }
        startActivity(new Intent(requireContext(), AllRemindersActivity.class));
    }

    private void openForPet(MainActivity main, String action) {
        if (session == null || getContext() == null) {
            return;
        }
        PetPickerDialog.show(requireContext(), session.getUid(),
                () -> main.selectTab(R.id.nav_pets),
                pet -> startActivity(PetDetailActivity.intentForAction(
                        requireContext(), pet.getId(), action)));
    }

    @Override
    public void onResume() {
        super.onResume();
        deckEffectsEnabled = areDeckEffectsEnabled();
        // Stage 5: show the city detected from phone location, or a waiting label.
        if (tvCity != null) {
            String city = new AppPrefs(requireContext()).getDetectedCity();
            tvCity.setText(city == null ? getString(R.string.home_city_not_detected) : city);
        }
        refreshReminder();
    }

    /** Home deck shows every active reminder across all pets, nearest due date first. */
    private void refreshReminder() {
        if (reminderTitle == null || reminderWhen == null || reminderRecycler == null
                || session == null || getContext() == null) {
            return;
        }
        final int token = ++reminderToken;
        final String ownerUid = session.getUid();
        final Context app = requireContext().getApplicationContext();
        io.execute(() -> {
            List<ReminderWithPet> entries = new ArrayList<>();
            boolean failed = false;
            try {
                DBHelper db = DBHelper.getInstance(app);
                List<Reminder> reminders = db.getActiveReminders(ownerUid);
                List<Pet> pets = db.getPets(ownerUid);
                Map<Long, Pet> petById = new HashMap<>();
                for (Pet pet : pets) {
                    petById.put(pet.getId(), pet);
                }
                for (Reminder reminder : reminders) {
                    Pet pet = petById.get(reminder.getPetId());
                    if (pet != null) {
                        entries.add(new ReminderWithPet(reminder, pet));
                    }
                }
            } catch (RuntimeException e) {
                failed = true;
            }
            final List<ReminderWithPet> result = entries;
            final boolean error = failed;
            mainHandler.post(() -> {
                if (!isAdded() || getView() == null || token != reminderToken) {
                    return;
                }
                renderReminder(result, error);
            });
        });
    }

    private void renderReminder(List<ReminderWithPet> entries, boolean error) {
        if (reminderRecycler == null || reminderEmpty == null || reminderAdapter == null
                || reminderFooter == null || reminderDots == null) {
            return;
        }
        if (error || entries == null || entries.isEmpty()) {
            reminderAdapter.submit(Collections.emptyList());
            reminderRecycler.setVisibility(View.GONE);
            reminderEmpty.setVisibility(View.VISIBLE);
            reminderFooter.setVisibility(View.GONE);
            reminderDots.removeAllViews();
            reminderPage = -1;
            reminderTitle.setText(R.string.home_no_reminders_title);
            reminderWhen.setText(R.string.home_no_reminders_sub);
            return;
        }
        reminderEmpty.setVisibility(View.GONE);
        reminderRecycler.setVisibility(View.VISIBLE);
        reminderAdapter.submit(entries);
        reminderPage = -1;
        reminderRecycler.scrollToPosition(0);
        scheduleDeckAfterLayout();
    }

    /** Applies the calm stacked look to the page in front and the peeking page after it. */
    private void updateReminderDeck() {
        if (reminderRecycler == null || reminderRecycler.getVisibility() != View.VISIBLE) {
            return;
        }
        int paddingLeft = reminderRecycler.getPaddingLeft();
        int pageWidth = reminderRecycler.getWidth()
                - paddingLeft - reminderRecycler.getPaddingRight();
        if (pageWidth <= 0) {
            return;
        }
        float drop = PEEK_DROP_DP * getResources().getDisplayMetrics().density;
        for (int i = 0; i < reminderRecycler.getChildCount(); i++) {
            View card = reminderRecycler.getChildAt(i);
            float peek = ReminderDeckMath.peekFraction(card.getLeft(), paddingLeft, pageWidth);
            if (!deckEffectsEnabled) {
                peek = 0f;
            }
            card.setPivotX(0f);
            card.setPivotY(0f);
            card.setScaleX(1f - (1f - PEEK_SCALE) * peek);
            card.setScaleY(1f - (1f - PEEK_SCALE) * peek);
            card.setAlpha(1f - (1f - PEEK_ALPHA) * peek);
            card.setTranslationY(drop * peek);
        }
    }

    /** Updates the dot window and hides the swipe hint on the last page. */
    private void updateReminderFooter() {
        if (reminderAdapter == null || reminderFooter == null || reminderDots == null
                || reminderHint == null) {
            return;
        }
        int total = reminderAdapter.getItemCount();
        if (total <= 1) {
            reminderFooter.setVisibility(View.GONE);
            reminderDots.removeAllViews();
            reminderPage = -1;
            return;
        }
        int current = currentReminderPage(total);
        reminderFooter.setVisibility(View.VISIBLE);
        reminderHint.setVisibility(current < total - 1 ? View.VISIBLE : View.GONE);
        if (current == reminderPage && reminderDots.getChildCount() > 0) {
            return;
        }
        reminderPage = current;
        renderDots(total, current);
    }

    private int currentReminderPage(int total) {
        if (reminderSnapHelper == null || reminderLayoutManager == null) {
            return 0;
        }
        View snapped = reminderSnapHelper.findSnapView(reminderLayoutManager);
        if (snapped == null) {
            return 0;
        }
        int position = reminderLayoutManager.getPosition(snapped);
        if (position == RecyclerView.NO_POSITION) {
            return 0;
        }
        return Math.max(0, Math.min(position, total - 1));
    }

    private void renderDots(int total, int current) {
        reminderDots.removeAllViews();
        int visible = Math.min(total, MAX_DOTS);
        int start = ReminderDeckMath.dotWindowStart(current, total, MAX_DOTS);
        int dotSize = dp(6);
        int activeWidth = dp(18);
        int gap = dp(6);
        for (int i = 0; i < visible; i++) {
            int page = start + i;
            boolean active = page == current;
            View dot = new View(requireContext());
            dot.setBackgroundResource(active
                    ? R.drawable.bg_deck_dot_active : R.drawable.bg_deck_dot);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    active ? activeWidth : dotSize, dotSize);
            if (i < visible - 1) {
                params.setMarginEnd(gap);
            }
            reminderDots.addView(dot, params);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    /** Follow the phone's animator duration scale ("Remove animations" turns this off). */
    private boolean areDeckEffectsEnabled() {
        if (getContext() == null) {
            return true;
        }
        try {
            float scale = Settings.Global.getFloat(requireContext().getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            return scale > 0f;
        } catch (RuntimeException e) {
            return true;
        }
    }

    /** Run once after RecyclerView lays out its pages, before the first draw. */
    private void scheduleDeckAfterLayout() {
        if (reminderRecycler == null || pendingDeckListener != null) {
            return;
        }
        pendingDeckListener = new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                ViewTreeObserver observer = reminderRecycler == null
                        ? null : reminderRecycler.getViewTreeObserver();
                if (observer != null && observer.isAlive()) {
                    observer.removeOnPreDrawListener(this);
                }
                pendingDeckListener = null;
                updateReminderDeck();
                updateReminderFooter();
                return true;
            }
        };
        reminderRecycler.getViewTreeObserver().addOnPreDrawListener(pendingDeckListener);
    }

    /** "Demo User" becomes "Demo" for a friendly greeting. */
    private static String firstName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            return "friend";
        }
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        reminderToken++;
        if (pendingDeckListener != null && reminderRecycler != null) {
            ViewTreeObserver observer = reminderRecycler.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.removeOnPreDrawListener(pendingDeckListener);
            }
            pendingDeckListener = null;
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }
}
