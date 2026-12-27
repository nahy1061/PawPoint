package com.example.pawpoint.fragment;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.AddPriceActivity;
import com.example.pawpoint.R;
import com.example.pawpoint.adapter.PriceReportAdapter;
import com.example.pawpoint.data.repo.PriceBoardRepository;
import com.example.pawpoint.model.PriceReport;
import com.example.pawpoint.util.CityCoords;
import com.example.pawpoint.util.NetworkUtils;
import com.example.pawpoint.util.SessionManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Stage 8: Explore's Prices tab. Shows user price reports for the active city,
 * cheapest price per kg first. It reads from Firestore's offline cache when offline.
 */
public class PriceBoardFragment extends Fragment implements PriceReportAdapter.Listener {

    private PriceReportAdapter adapter;
    private TextView tvOffline;
    private ProgressBar progress;
    private View emptyLayout;
    private TextView tvEmptyTitle;
    private TextView tvEmptyMessage;
    private View errorLayout;
    private TextView tvError;
    private RecyclerView recycler;
    private AppCompatButton btnAdd;
    private AppCompatButton btnRetry;

    private String currentCity = "";
    private boolean active;
    private boolean viewReady;
    private int requestToken;

    private final ActivityResultLauncher<Intent> addLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == Activity.RESULT_OK && active) {
                            load(true);
                        }
                    });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_price_board, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        tvOffline = view.findViewById(R.id.tv_prices_offline);
        progress = view.findViewById(R.id.progress_prices);
        emptyLayout = view.findViewById(R.id.layout_prices_empty);
        tvEmptyTitle = view.findViewById(R.id.tv_prices_empty_title);
        tvEmptyMessage = view.findViewById(R.id.tv_prices_empty_message);
        errorLayout = view.findViewById(R.id.layout_prices_error);
        tvError = view.findViewById(R.id.tv_prices_error);
        recycler = view.findViewById(R.id.recycler_prices);
        btnAdd = view.findViewById(R.id.btn_add_price);
        btnRetry = view.findViewById(R.id.btn_prices_retry);

        adapter = new PriceReportAdapter(this);
        adapter.setCurrentUid(new SessionManager(requireContext()).getUid());
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        btnAdd.setOnClickListener(v -> openAddPrice());
        btnRetry.setOnClickListener(v -> load(true));
        viewReady = true;
        updateOfflineBanner();
        btnAdd.setEnabled(!currentCity.isEmpty());
        if (active) {
            if (currentCity.isEmpty()) {
                showChooseCity();
            } else {
                load(true);
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        updateOfflineBanner();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        viewReady = false;
        requestToken++;
    }

    /** Called by ExploreFragment whenever the active city changes. */
    public void setCity(String rawCity) {
        String normalized = CityCoords.normalize(rawCity);
        String safe = normalized == null ? "" : normalized;
        if (safe.equals(currentCity)) {
            return;
        }
        currentCity = safe;
        if (!viewReady) {
            return;
        }
        btnAdd.setEnabled(!currentCity.isEmpty());
        if (active) {
            if (currentCity.isEmpty()) {
                showChooseCity();
            } else {
                load(true);
            }
        }
    }

    /** Called by ExploreFragment when the Prices tab becomes visible or hidden. */
    public void setActive(boolean nowActive) {
        active = nowActive;
        if (!active || !viewReady) {
            return;
        }
        updateOfflineBanner();
        if (currentCity.isEmpty()) {
            showChooseCity();
        } else {
            load(true);
        }
    }

    private void updateOfflineBanner() {
        if (!viewReady || tvOffline == null) {
            return;
        }
        tvOffline.setVisibility(NetworkUtils.isOnline(requireContext())
                ? View.GONE : View.VISIBLE);
    }

    private void showChooseCity() {
        requestToken++;
        progress.setVisibility(View.GONE);
        errorLayout.setVisibility(View.GONE);
        recycler.setVisibility(View.GONE);
        adapter.submit(new ArrayList<>());
        tvEmptyTitle.setText(R.string.prices_choose_city_title);
        tvEmptyMessage.setText(R.string.prices_choose_city_message);
        emptyLayout.setVisibility(View.VISIBLE);
        btnAdd.setEnabled(false);
    }

    private void load(boolean showProgress) {
        if (!active || !viewReady) {
            return;
        }
        if (currentCity.isEmpty()) {
            showChooseCity();
            return;
        }
        final String city = currentCity;
        final int token = ++requestToken;
        if (showProgress) {
            progress.setVisibility(View.VISIBLE);
        }
        errorLayout.setVisibility(View.GONE);
        emptyLayout.setVisibility(View.GONE);
        if (adapter.getItemCount() == 0) {
            recycler.setVisibility(View.GONE);
        }
        updateOfflineBanner();

        PriceBoardRepository.loadByCity(requireContext().getApplicationContext(), city,
                new PriceBoardRepository.ListCallback() {
                    @Override
                    public void onSuccess(List<PriceReport> reports) {
                        if (!viewReady || !isAdded() || token != requestToken
                                || !city.equals(currentCity)) {
                            return;
                        }
                        progress.setVisibility(View.GONE);
                        adapter.submit(reports);
                        if (reports == null || reports.isEmpty()) {
                            recycler.setVisibility(View.GONE);
                            showEmpty(city);
                        } else {
                            emptyLayout.setVisibility(View.GONE);
                            errorLayout.setVisibility(View.GONE);
                            recycler.setVisibility(View.VISIBLE);
                        }
                        updateOfflineBanner();
                    }

                    @Override
                    public void onError(String message) {
                        if (!viewReady || !isAdded() || token != requestToken
                                || !city.equals(currentCity)) {
                            return;
                        }
                        progress.setVisibility(View.GONE);
                        emptyLayout.setVisibility(View.GONE);
                        recycler.setVisibility(View.GONE);
                        tvError.setText(message);
                        errorLayout.setVisibility(View.VISIBLE);
                        updateOfflineBanner();
                    }
                });
    }

    private void showEmpty(String city) {
        boolean offline = !NetworkUtils.isOnline(requireContext());
        if (offline) {
            tvEmptyTitle.setText(getString(R.string.prices_empty_offline_title, city));
            tvEmptyMessage.setText(R.string.prices_empty_offline_message);
        } else {
            tvEmptyTitle.setText(getString(R.string.prices_empty_title, city));
            tvEmptyMessage.setText(R.string.prices_empty_message);
        }
        emptyLayout.setVisibility(View.VISIBLE);
    }

    private void openAddPrice() {
        if (currentCity.isEmpty()) {
            Toast.makeText(requireContext(), R.string.prices_choose_city_message,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (!NetworkUtils.isOnline(requireContext())) {
            Toast.makeText(requireContext(), R.string.error_offline_write,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        addLauncher.launch(AddPriceActivity.intentFor(requireContext(), currentCity));
    }

    @Override
    public void onDelete(PriceReport report) {
        if (!isAdded() || report == null) {
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.prices_delete_title)
                .setMessage(getString(R.string.prices_delete_message,
                        report.getItem(), report.getBrand(), report.getShop()))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, which) -> deletePrice(report))
                .show();
    }

    private void deletePrice(PriceReport report) {
        PriceBoardRepository.deletePrice(requireContext().getApplicationContext(), report,
                new PriceBoardRepository.ActionCallback() {
                    @Override
                    public void onSuccess() {
                        if (!isAdded()) {
                            return;
                        }
                        Toast.makeText(requireContext(), R.string.prices_deleted,
                                Toast.LENGTH_SHORT).show();
                        load(true);
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded()) {
                            return;
                        }
                        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                    }
                });
    }
}
