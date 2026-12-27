package com.example.pawpoint.fragment;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.PetDetailActivity;
import com.example.pawpoint.R;
import com.example.pawpoint.adapter.PetAdapter;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.dialog.PetEditDialogFragment;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.util.NetworkUtils;
import com.example.pawpoint.util.PetDeletion;
import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.SwipeToDelete;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * My Pets tab: the owner's local pet profiles. Reads SQLite on a worker thread so
 * the loading, empty and error states are real.
 */
public class MyPetsFragment extends Fragment implements PetAdapter.Listener {

    private DBHelper db;
    private String uid = "";
    private PetAdapter adapter;
    private RecyclerView recycler;
    private View stateContainer;
    private ProgressBar progress;
    private TextView stateTitle;
    private TextView stateMessage;
    private AppCompatButton retry;
    private TextView offlineNote;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private int loadToken = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_my_pets, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        db = DBHelper.getInstance(requireContext());
        uid = new SessionManager(requireContext()).getUid();

        recycler = view.findViewById(R.id.recycler_pets);
        stateContainer = view.findViewById(R.id.state_container);
        progress = view.findViewById(R.id.progress_pets);
        stateTitle = view.findViewById(R.id.tv_state_title);
        stateMessage = view.findViewById(R.id.tv_state_message);
        retry = view.findViewById(R.id.btn_retry);
        offlineNote = view.findViewById(R.id.tv_offline_note);

        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new PetAdapter(this);
        recycler.setAdapter(adapter);
        SwipeToDelete.attach(recycler, position -> {
            Pet pet = adapter.getItem(position);
            if (pet != null) {
                onDelete(pet);
            }
        });

        view.findViewById(R.id.btn_add_pet).setOnClickListener(v ->
                PetEditDialogFragment.newInstance(-1)
                        .show(getChildFragmentManager(), "pet_edit"));
        retry.setOnClickListener(v -> loadPets());

        // The pet dialog is added to this fragment's child manager, so listen here.
        getChildFragmentManager().setFragmentResultListener(PetEditDialogFragment.RESULT_KEY,
                getViewLifecycleOwner(), (key, bundle) -> loadPets());
    }

    @Override
    public void onResume() {
        super.onResume();
        loadPets();
    }

    private void loadPets() {
        if (db == null || getView() == null) {
            return;
        }
        final int token = ++loadToken;
        final String ownerUid = uid;
        updateOfflineNote();
        showLoading();

        io.execute(() -> {
            List<Pet> pets = null;
            boolean failed = false;
            try {
                pets = db.getPets(ownerUid);
            } catch (RuntimeException e) {
                failed = true;
            }
            final List<Pet> result = pets;
            final boolean error = failed;
            mainHandler.post(() -> {
                if (!isAdded() || getView() == null || token != loadToken) {
                    return;
                }
                render(result, error);
            });
        });
    }

    private void render(@Nullable List<Pet> pets, boolean error) {
        if (error || pets == null) {
            adapter.submit(java.util.Collections.emptyList());
            showError();
            return;
        }
        adapter.submit(pets);
        if (pets.isEmpty()) {
            showEmpty();
        } else {
            recycler.setVisibility(View.VISIBLE);
            stateContainer.setVisibility(View.GONE);
        }
    }

    private void showLoading() {
        recycler.setVisibility(View.INVISIBLE);
        stateContainer.setVisibility(View.VISIBLE);
        progress.setVisibility(View.VISIBLE);
        stateTitle.setVisibility(View.GONE);
        stateMessage.setVisibility(View.GONE);
        retry.setVisibility(View.GONE);
    }

    private void showEmpty() {
        recycler.setVisibility(View.GONE);
        stateContainer.setVisibility(View.VISIBLE);
        progress.setVisibility(View.GONE);
        stateTitle.setVisibility(View.VISIBLE);
        stateTitle.setText(R.string.pets_empty_title);
        stateMessage.setVisibility(View.VISIBLE);
        stateMessage.setText(R.string.pets_empty_message);
        retry.setVisibility(View.GONE);
    }

    private void showError() {
        recycler.setVisibility(View.GONE);
        stateContainer.setVisibility(View.VISIBLE);
        progress.setVisibility(View.GONE);
        stateTitle.setVisibility(View.VISIBLE);
        stateTitle.setText(R.string.pets_error);
        stateMessage.setVisibility(View.GONE);
        retry.setVisibility(View.VISIBLE);
    }

    private void updateOfflineNote() {
        if (offlineNote != null && getContext() != null) {
            offlineNote.setVisibility(NetworkUtils.isOnline(requireContext())
                    ? View.GONE : View.VISIBLE);
        }
    }

    @Override
    public void onOpen(Pet pet) {
        startActivity(PetDetailActivity.intentFor(requireContext(), pet.getId()));
    }

    @Override
    public void onEdit(Pet pet) {
        PetEditDialogFragment.newInstance(pet.getId())
                .show(getChildFragmentManager(), "pet_edit");
    }

    @Override
    public void onDelete(Pet pet) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_pet_title)
                .setMessage(getString(R.string.delete_pet_message, pet.getName()))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> deletePet(pet))
                .show();
    }

    private void deletePet(Pet pet) {
        final android.content.Context app = requireContext().getApplicationContext();
        io.execute(() -> {
            boolean deleted = PetDeletion.delete(app, pet);
            mainHandler.post(() -> {
                if (!isAdded() || getView() == null) {
                    return;
                }
                Toast.makeText(requireContext(),
                        deleted ? R.string.pet_deleted : R.string.error_save_changed,
                        Toast.LENGTH_SHORT).show();
                loadPets();
            });
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        loadToken++;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }
}
