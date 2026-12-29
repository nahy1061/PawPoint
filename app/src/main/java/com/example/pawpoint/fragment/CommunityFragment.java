package com.example.pawpoint.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.NewPostActivity;
import com.example.pawpoint.PostDetailActivity;
import com.example.pawpoint.R;
import com.example.pawpoint.adapter.PostAdapter;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.data.repo.CommunityRepository;
import com.example.pawpoint.model.Post;
import com.example.pawpoint.util.CityCoords;
import com.example.pawpoint.util.CommunityFormat;
import com.example.pawpoint.util.CommunityReportDialog;
import com.example.pawpoint.util.CommunityRules;
import com.example.pawpoint.util.LikeSyncRules;
import com.example.pawpoint.util.NetworkUtils;
import com.example.pawpoint.util.SessionManager;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Stage 8: Community feed. Loads visible posts from Firestore (or its offline cache),
 * then filters by category tab, pet type, city and locally saved posts on the phone.
 */
public class CommunityFragment extends Fragment implements PostAdapter.Listener {

    private static final String STATE_TAB = "state_community_tab";
    private static final String STATE_PET = "state_community_pet";
    private static final String STATE_CITY = "state_community_city";

    private static final String TAB_ALL = "all";
    private static final String TAB_ADVICE = "advice";
    private static final String TAB_QUESTIONS = "questions";
    private static final String TAB_EXPERIENCES = "experiences";
    private static final String TAB_ADOPTION = "adoption";
    private static final String TAB_SAVED = "saved";

    private AppPrefs prefs;
    private PostAdapter adapter;
    private String currentUid = "";

    private TextView tvOffline;
    private ProgressBar progress;
    private View emptyLayout;
    private TextView tvEmptyTitle;
    private TextView tvEmptyMessage;
    private AppCompatButton btnReset;
    private View errorLayout;
    private TextView tvError;
    private AppCompatButton btnRetry;
    private RecyclerView recycler;
    private FloatingActionButton fabNewPost;
    private Spinner spinnerPet;
    private Spinner spinnerCity;
    private TextView tabAll;
    private TextView tabAdvice;
    private TextView tabQuestions;
    private TextView tabExperiences;
    private TextView tabAdoption;
    private TextView tabSaved;

    private final List<Post> allPosts = new ArrayList<>();
    private final List<String> petValues = new ArrayList<>();
    private final List<String> cityValues = new ArrayList<>();
    /** What the screen shows: the like state the user last asked for. */
    private final Set<String> likedIds = new HashSet<>();
    /** Posts with one setLike request in flight (one at a time per post). */
    private final Set<String> syncingIds = new HashSet<>();
    /** Posts tapped since the current refresh started; refreshes must not overwrite them. */
    private final Set<String> tappedSinceLoad = new HashSet<>();
    /** Last like state/count the server confirmed, used to roll back on errors. */
    private final Map<String, Boolean> serverLiked = new HashMap<>();
    private final Map<String, Integer> serverCount = new HashMap<>();
    private final Set<String> deletingIds = new HashSet<>();
    private String activeTab = TAB_ALL;
    private String categoryFilter = "";
    private String petFilter = "";
    private String cityFilter = "";
    private boolean savedOnly;
    private boolean viewReady;
    private boolean hasLoaded;
    private boolean suppressSpinner;
    private int loadToken;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_community, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewReady = true;
        prefs = new AppPrefs(requireContext());
        SessionManager session = new SessionManager(requireContext());
        currentUid = session.getUid();

        bindViews(view);
        adapter = new PostAdapter(this);
        adapter.setCurrentUid(currentUid);
        adapter.setSavedIds(prefs.getSavedPostIds(currentUid));
        adapter.setLikedIds(likedIds);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        if (savedInstanceState != null) {
            activeTab = savedInstanceState.getString(STATE_TAB, TAB_ALL);
            petFilter = savedInstanceState.getString(STATE_PET, "");
            cityFilter = savedInstanceState.getString(STATE_CITY, "");
        }
        if (!isKnownTab(activeTab)) {
            activeTab = TAB_ALL;
        }
        categoryFilter = categoryForTab(activeTab);
        savedOnly = TAB_SAVED.equals(activeTab);
        if (petFilter == null || !Arrays.asList(CommunityRules.PET_TYPES).contains(petFilter)) {
            petFilter = "";
        }
        if (CityCoords.normalize(cityFilter) == null) {
            cityFilter = "";
        } else {
            cityFilter = CityCoords.normalize(cityFilter);
        }

        MaterialToolbar toolbar = view.findViewById(R.id.toolbar_community);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_community_refresh) {
                loadPosts(true);
                return true;
            }
            return false;
        });

        tabAll.setOnClickListener(v -> selectTab(TAB_ALL));
        tabAdvice.setOnClickListener(v -> selectTab(TAB_ADVICE));
        tabQuestions.setOnClickListener(v -> selectTab(TAB_QUESTIONS));
        tabExperiences.setOnClickListener(v -> selectTab(TAB_EXPERIENCES));
        tabAdoption.setOnClickListener(v -> selectTab(TAB_ADOPTION));
        tabSaved.setOnClickListener(v -> selectTab(TAB_SAVED));

        btnReset.setOnClickListener(v -> resetFilters());
        btnRetry.setOnClickListener(v -> loadPosts(true));
        fabNewPost.setOnClickListener(v -> openNewPost());

        setupSpinners();
        updateTabStyles();
        updateOfflineBanner();
    }

    private void bindViews(View view) {
        tvOffline = view.findViewById(R.id.tv_community_offline);
        progress = view.findViewById(R.id.progress_community);
        emptyLayout = view.findViewById(R.id.layout_community_empty);
        tvEmptyTitle = view.findViewById(R.id.tv_community_empty_title);
        tvEmptyMessage = view.findViewById(R.id.tv_community_empty_message);
        btnReset = view.findViewById(R.id.btn_community_reset);
        errorLayout = view.findViewById(R.id.layout_community_error);
        tvError = view.findViewById(R.id.tv_community_error);
        btnRetry = view.findViewById(R.id.btn_community_retry);
        recycler = view.findViewById(R.id.recycler_community);
        fabNewPost = view.findViewById(R.id.fab_new_post);
        spinnerPet = view.findViewById(R.id.spinner_community_pet);
        spinnerCity = view.findViewById(R.id.spinner_community_city);
        tabAll = view.findViewById(R.id.tab_community_all);
        tabAdvice = view.findViewById(R.id.tab_community_advice);
        tabQuestions = view.findViewById(R.id.tab_community_questions);
        tabExperiences = view.findViewById(R.id.tab_community_experiences);
        tabAdoption = view.findViewById(R.id.tab_community_adoption);
        tabSaved = view.findViewById(R.id.tab_community_saved);
    }

    private void setupSpinners() {
        petValues.clear();
        petValues.add("");
        petValues.addAll(Arrays.asList(CommunityRules.PET_TYPES));
        List<String> petLabels = new ArrayList<>();
        petLabels.add(getString(R.string.community_filter_all_pets));
        for (int i = 1; i < petValues.size(); i++) {
            petLabels.add(getString(CommunityFormat.petLabelRes(petValues.get(i))));
        }
        ArrayAdapter<String> petAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, petLabels);
        petAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerPet.setAdapter(petAdapter);

        cityValues.clear();
        cityValues.add("");
        cityValues.addAll(CityCoords.supportedCities());
        List<String> cityLabels = new ArrayList<>();
        cityLabels.add(getString(R.string.community_filter_all_cities));
        cityLabels.addAll(CityCoords.supportedCities());
        ArrayAdapter<String> cityAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, cityLabels);
        cityAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCity.setAdapter(cityAdapter);

        int petPosition = petValues.indexOf(petFilter);
        if (petPosition < 0) {
            petFilter = "";
            petPosition = 0;
        }
        int cityPosition = cityValues.indexOf(cityFilter);
        if (cityPosition < 0) {
            cityFilter = "";
            cityPosition = 0;
        }
        suppressSpinner = true;
        spinnerPet.setSelection(petPosition, false);
        spinnerCity.setSelection(cityPosition, false);
        suppressSpinner = false;

        spinnerPet.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (suppressSpinner) {
                    return;
                }
                petFilter = position >= 0 && position < petValues.size()
                        ? petValues.get(position) : "";
                render();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        spinnerCity.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (suppressSpinner) {
                    return;
                }
                cityFilter = position >= 0 && position < cityValues.size()
                        ? cityValues.get(position) : "";
                render();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!viewReady) {
            return;
        }
        updateOfflineBanner();
        loadPosts(!hasLoaded);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        viewReady = false;
        loadToken++;
    }

    private void loadPosts(boolean showProgress) {
        if (!viewReady) {
            return;
        }
        final int token = ++loadToken;
        tappedSinceLoad.clear();
        updateOfflineBanner();
        if (showProgress || !hasLoaded) {
            progress.setVisibility(View.VISIBLE);
            emptyLayout.setVisibility(View.GONE);
            errorLayout.setVisibility(View.GONE);
            recycler.setVisibility(View.GONE);
        }
        CommunityRepository.loadVisiblePosts(requireContext().getApplicationContext(),
                new CommunityRepository.PostsCallback() {
                    @Override
                    public void onSuccess(List<Post> posts, Set<String> likedPostIds) {
                        if (!viewReady || !isAdded() || token != loadToken) {
                            return;
                        }
                        hasLoaded = true;
                        progress.setVisibility(View.GONE);
                        errorLayout.setVisibility(View.GONE);
                        allPosts.clear();
                        if (posts != null) {
                            allPosts.addAll(posts);
                        }
                        // Adopt the server's like state, but never overwrite a
                        // heart the user changed while this refresh was in
                        // flight (Stage 9: a tap wins over a stale read).
                        Set<String> loaded = likedPostIds == null
                                ? new HashSet<>() : likedPostIds;
                        for (Post p : allPosts) {
                            String id = p.getId();
                            boolean locallyChanged = tappedSinceLoad.contains(id)
                                    || syncingIds.contains(id);
                            if (locallyChanged) {
                                Integer confirmed = serverCount.get(id);
                                if (confirmed != null) {
                                    p.setLikeCount(confirmed);
                                }
                                continue;
                            }
                            boolean wasLiked = loaded.contains(id);
                            if (wasLiked) {
                                likedIds.add(id);
                            } else {
                                likedIds.remove(id);
                            }
                            serverLiked.put(id, wasLiked);
                            serverCount.put(id, p.getLikeCount());
                        }
                        adapter.setLikedIds(likedIds);
                        render();
                        updateOfflineBanner();
                    }

                    @Override
                    public void onError(String message) {
                        if (!viewReady || !isAdded() || token != loadToken) {
                            return;
                        }
                        hasLoaded = true;
                        progress.setVisibility(View.GONE);
                        emptyLayout.setVisibility(View.GONE);
                        recycler.setVisibility(View.GONE);
                        tvError.setText(message);
                        errorLayout.setVisibility(View.VISIBLE);
                        updateOfflineBanner();
                    }
                });
    }

    private void render() {
        if (!viewReady) {
            return;
        }
        progress.setVisibility(View.GONE);
        errorLayout.setVisibility(View.GONE);
        adapter.setSavedIds(prefs.getSavedPostIds(currentUid));
        adapter.setLikedIds(likedIds);
        List<Post> visible = CommunityRules.filterAndSort(allPosts, categoryFilter,
                petFilter, cityFilter, savedOnly, prefs.getSavedPostIds(currentUid));
        updateTabStyles();

        if (visible.isEmpty()) {
            recycler.setVisibility(View.GONE);
            adapter.submit(new ArrayList<>());
            showEmptyState();
        } else {
            emptyLayout.setVisibility(View.GONE);
            recycler.setVisibility(View.VISIBLE);
            adapter.submit(visible);
        }
    }

    private void showEmptyState() {
        boolean filtersActive = hasActiveFilters();
        if (savedOnly) {
            tvEmptyTitle.setText(R.string.community_saved_empty_title);
            tvEmptyMessage.setText(R.string.community_saved_empty_message);
        } else if (allPosts.isEmpty() && !NetworkUtils.isOnline(requireContext())) {
            tvEmptyTitle.setText(R.string.community_offline_empty_title);
            tvEmptyMessage.setText(R.string.community_offline_empty_message);
        } else if (!allPosts.isEmpty() || categoryFilterActive()) {
            tvEmptyTitle.setText(R.string.community_no_matches_title);
            tvEmptyMessage.setText(R.string.community_no_matches_message);
        } else {
            tvEmptyTitle.setText(R.string.community_empty_title);
            tvEmptyMessage.setText(R.string.community_empty_message);
        }
        btnReset.setVisibility(filtersActive ? View.VISIBLE : View.GONE);
        emptyLayout.setVisibility(View.VISIBLE);
    }

    private boolean categoryFilterActive() {
        return !categoryFilter.isEmpty();
    }

    private boolean hasActiveFilters() {
        return savedOnly || !categoryFilter.isEmpty()
                || !petFilter.isEmpty() || !cityFilter.isEmpty();
    }

    private void selectTab(String tab) {
        if (!isKnownTab(tab)) {
            tab = TAB_ALL;
        }
        activeTab = tab;
        savedOnly = TAB_SAVED.equals(tab);
        categoryFilter = categoryForTab(tab);
        render();
    }

    private static boolean isKnownTab(String tab) {
        return TAB_ALL.equals(tab) || TAB_ADVICE.equals(tab)
                || TAB_QUESTIONS.equals(tab) || TAB_EXPERIENCES.equals(tab)
                || TAB_ADOPTION.equals(tab) || TAB_SAVED.equals(tab);
    }

    private static String categoryForTab(String tab) {
        if (TAB_ADVICE.equals(tab)) {
            return CommunityRules.CATEGORY_ADVICE;
        }
        if (TAB_QUESTIONS.equals(tab)) {
            return CommunityRules.CATEGORY_QUESTIONS;
        }
        if (TAB_EXPERIENCES.equals(tab)) {
            return CommunityRules.CATEGORY_EXPERIENCES;
        }
        if (TAB_ADOPTION.equals(tab)) {
            return CommunityRules.CATEGORY_ADOPTION;
        }
        return "";
    }

    private void updateTabStyles() {
        if (!viewReady) {
            return;
        }
        styleToggle(tabAll, TAB_ALL.equals(activeTab));
        styleToggle(tabAdvice, TAB_ADVICE.equals(activeTab));
        styleToggle(tabQuestions, TAB_QUESTIONS.equals(activeTab));
        styleToggle(tabExperiences, TAB_EXPERIENCES.equals(activeTab));
        styleToggle(tabAdoption, TAB_ADOPTION.equals(activeTab));
        styleToggle(tabSaved, TAB_SAVED.equals(activeTab));
    }

    private void styleToggle(TextView pill, boolean active) {
        pill.setBackgroundResource(active
                ? R.drawable.bg_btn_primary : R.drawable.bg_pill_white);
        pill.setTextColor(ContextCompat.getColor(requireContext(),
                active ? R.color.pp_on_primary : R.color.pp_secondary));
    }

    private void resetFilters() {
        activeTab = TAB_ALL;
        savedOnly = false;
        categoryFilter = "";
        petFilter = "";
        cityFilter = "";
        suppressSpinner = true;
        spinnerPet.setSelection(0, false);
        spinnerCity.setSelection(0, false);
        suppressSpinner = false;
        render();
    }

    private void updateOfflineBanner() {
        if (!viewReady || tvOffline == null) {
            return;
        }
        tvOffline.setVisibility(NetworkUtils.isOnline(requireContext())
                ? View.GONE : View.VISIBLE);
    }

    // ---------------------------------------------------------- user actions

    @Override
    public void onPostClick(Post post) {
        if (post == null || post.getId() == null || post.getId().isEmpty()) {
            return;
        }
        startActivity(PostDetailActivity.intentFor(requireContext(), post.getId()));
    }

    @Override
    public void onToggleLike(Post post) {
        if (!isAdded() || !viewReady || post == null || post.getId().isEmpty()
                || post.isHidden()) {
            return;
        }
        final String postId = post.getId();
        if (!NetworkUtils.isOnline(requireContext())) {
            Toast.makeText(requireContext(), R.string.error_offline_write,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        final boolean nowLiked = !likedIds.contains(postId);
        final int optimisticCount = Math.max(0,
                post.getLikeCount() + (nowLiked ? 1 : -1));

        // Stage 9: the heart flips and pops on the tap itself. Firestore only
        // confirms it in the background, so nothing has to wait for the network.
        if (nowLiked) {
            likedIds.add(postId);
        } else {
            likedIds.remove(postId);
        }
        tappedSinceLoad.add(postId);
        post.setLikeCount(optimisticCount);
        adapter.setLikedIds(likedIds);
        if (nowLiked) {
            adapter.popLike(postId);
        } else {
            adapter.notifyPostChanged(postId);
        }

        if (syncingIds.contains(postId)) {
            // One request per post at a time; it re-syncs when it finishes.
            return;
        }
        syncLike(postId, nowLiked);
    }

    /** Makes the server match the state the screen shows for this post. */
    private void syncLike(final String postId, boolean target) {
        syncingIds.add(postId);
        CommunityRepository.setLike(requireContext(), postId, target,
                new CommunityRepository.LikeCallback() {
                    @Override
                    public void onSuccess(boolean liked, int likeCount) {
                        // Bookkeeping runs even if the view is gone, so a like
                        // finishing in the background never sticks the flag.
                        syncingIds.remove(postId);
                        serverLiked.put(postId, liked);
                        serverCount.put(postId, likeCount);
                        // This post now has newer local knowledge than any
                        // read that started before the write landed, so the
                        // next refresh must not overwrite it.
                        tappedSinceLoad.add(postId);
                        boolean desired = likedIds.contains(postId);
                        if (LikeSyncRules.needsResync(desired, liked)) {
                            // The user tapped again while this ran: catch up
                            // to whatever the screen shows now.
                            if (isAdded()) {
                                syncLike(postId, desired);
                            }
                            return;
                        }
                        if (!isAdded() || !viewReady) {
                            return;
                        }
                        Post current = findPostById(postId);
                        if (current != null) {
                            current.setLikeCount(likeCount);
                        }
                        adapter.setLikedIds(likedIds);
                        adapter.notifyPostChanged(postId);
                    }

                    @Override
                    public void onError(String message) {
                        // Roll back to the last state the server confirmed.
                        syncingIds.remove(postId);
                        tappedSinceLoad.add(postId);
                        boolean trueLiked = Boolean.TRUE.equals(serverLiked.get(postId));
                        if (trueLiked) {
                            likedIds.add(postId);
                        } else {
                            likedIds.remove(postId);
                        }
                        Post current = findPostById(postId);
                        Integer trueCount = serverCount.get(postId);
                        if (current != null && trueCount != null) {
                            current.setLikeCount(trueCount);
                        }
                        if (!isAdded() || !viewReady) {
                            return;
                        }
                        adapter.setLikedIds(likedIds);
                        adapter.notifyPostChanged(postId);
                        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private Post findPostById(String postId) {
        for (Post post : allPosts) {
            if (postId.equals(post.getId())) {
                return post;
            }
        }
        return null;
    }

    @Override
    public void onToggleSave(Post post) {
        if (!isAdded() || post == null || post.getId() == null || post.getId().isEmpty()) {
            return;
        }
        boolean nowSaved = !prefs.isPostSaved(currentUid, post.getId());
        prefs.setPostSaved(currentUid, post.getId(), nowSaved);
        adapter.setSavedIds(prefs.getSavedPostIds(currentUid));
        Toast.makeText(requireContext(), nowSaved ? R.string.community_post_saved
                : R.string.community_post_unsaved, Toast.LENGTH_SHORT).show();
        if (savedOnly) {
            render();
        } else {
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    public void onEditPost(Post post) {
        if (!isAdded() || !viewReady || post == null
                || !CommunityRules.canEditPost(post, currentUid)) {
            return;
        }
        if (!NetworkUtils.isOnline(requireContext())) {
            Toast.makeText(requireContext(), R.string.error_offline_write,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        startActivity(NewPostActivity.intentForEdit(requireContext(), post));
    }

    @Override
    public void onDeletePost(Post post) {
        if (!isAdded() || !viewReady || post == null
                || post.getId().isEmpty()
                || deletingIds.contains(post.getId())
                || !CommunityRules.canDeletePost(post, currentUid)) {
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.community_delete_post_title)
                .setMessage(R.string.community_delete_post_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> deletePost(post))
                .show();
    }

    private void deletePost(Post post) {
        if (!isAdded() || !viewReady) {
            return;
        }
        final String postId = post.getId();
        if (deletingIds.contains(postId)) {
            return;
        }
        if (!NetworkUtils.isOnline(requireContext())) {
            Toast.makeText(requireContext(), R.string.error_offline_write,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        deletingIds.add(postId);
        CommunityRepository.deletePost(requireContext(), postId,
                new CommunityRepository.ActionCallback() {
                    @Override
                    public void onSuccess() {
                        if (!isAdded() || !viewReady) {
                            return;
                        }
                        deletingIds.remove(postId);
                        removePostLocally(postId);
                        Toast.makeText(requireContext(), R.string.community_post_deleted,
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded() || !viewReady) {
                            return;
                        }
                        deletingIds.remove(postId);
                        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void removePostLocally(String postId) {
        for (int i = allPosts.size() - 1; i >= 0; i--) {
            if (postId.equals(allPosts.get(i).getId())) {
                allPosts.remove(i);
            }
        }
        likedIds.remove(postId);
        syncingIds.remove(postId);
        tappedSinceLoad.remove(postId);
        serverLiked.remove(postId);
        serverCount.remove(postId);
        prefs.setPostSaved(currentUid, postId, false);
        render();
    }

    @Override
    public void onReport(Post post) {
        if (!isAdded() || !viewReady || post == null) {
            return;
        }
        if (!CommunityRules.canReportPost(post, currentUid)) {
            Toast.makeText(requireContext(), R.string.community_report_unavailable,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (!NetworkUtils.isOnline(requireContext())) {
            Toast.makeText(requireContext(), R.string.error_offline_write,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        CommunityReportDialog.show(requireContext(), post, hiddenNow -> {
            if (!isAdded() || !viewReady) {
                return;
            }
            if (hiddenNow) {
                loadPosts(true);
            }
        });
    }

    private void openNewPost() {
        if (!isAdded()) {
            return;
        }
        if (!NetworkUtils.isOnline(requireContext())) {
            Toast.makeText(requireContext(), R.string.error_offline_write,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        startActivity(NewPostActivity.intentFor(requireContext(), cityFilter));
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_TAB, activeTab);
        outState.putString(STATE_PET, petFilter);
        outState.putString(STATE_CITY, cityFilter);
    }
}
