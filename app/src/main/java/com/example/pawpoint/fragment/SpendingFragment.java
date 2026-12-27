package com.example.pawpoint.fragment;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.R;
import com.example.pawpoint.adapter.ExpenseAdapter;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.model.Expense;
import com.example.pawpoint.util.BudgetDialog;
import com.example.pawpoint.util.ExpenseDialog;
import com.example.pawpoint.util.ExpenseRules;
import com.example.pawpoint.util.MoneyFormat;
import com.example.pawpoint.util.MonthUtils;
import com.example.pawpoint.util.NetworkUtils;
import com.example.pawpoint.util.ReminderFormat;
import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.SwipeToDelete;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Spending tab for one pet: month navigation, PKR totals, a monthly budget and
 * expense rows. Everything stays in local SQLite / SharedPreferences.
 */
public class SpendingFragment extends Fragment implements ExpenseAdapter.Listener {

    private static final String ARG_PET_ID = "pet_id";
    private static final String STATE_MONTH = "viewed_month";

    public static SpendingFragment newInstance(long petId) {
        SpendingFragment fragment = new SpendingFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_PET_ID, petId);
        fragment.setArguments(args);
        return fragment;
    }

    private long petId = -1;
    private long viewedMonth;
    private String uid = "";
    private DBHelper db;
    private AppPrefs prefs;
    private ExpenseAdapter adapter;
    private View cardSummary;
    private RecyclerView recycler;
    private View stateContainer;
    private ProgressBar stateProgress;
    private ProgressBar budgetProgress;
    private TextView stateTitle;
    private TextView stateMessage;
    private TextView tvMonth;
    private TextView tvTotal;
    private TextView tvBudget;
    private TextView offlineNote;
    private ImageButton btnNextMonth;
    private AppCompatButton btnRetry;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private int loadToken = 0;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            petId = getArguments().getLong(ARG_PET_ID, -1);
        }
        long currentMonth = MonthUtils.startOfMonth(System.currentTimeMillis());
        viewedMonth = savedInstanceState == null
                ? currentMonth
                : savedInstanceState.getLong(STATE_MONTH, currentMonth);
        viewedMonth = MonthUtils.startOfMonth(viewedMonth);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_spending, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        db = DBHelper.getInstance(requireContext());
        prefs = new AppPrefs(requireContext());
        uid = new SessionManager(requireContext()).getUid();

        cardSummary = view.findViewById(R.id.card_summary);
        recycler = view.findViewById(R.id.recycler_expenses);
        stateContainer = view.findViewById(R.id.state_container);
        stateProgress = view.findViewById(R.id.progress_spending);
        stateTitle = view.findViewById(R.id.tv_state_title);
        stateMessage = view.findViewById(R.id.tv_state_message);
        btnRetry = view.findViewById(R.id.btn_retry);
        offlineNote = view.findViewById(R.id.tv_offline_note);
        tvMonth = view.findViewById(R.id.tv_month);
        tvTotal = view.findViewById(R.id.tv_total);
        tvBudget = view.findViewById(R.id.tv_budget);
        budgetProgress = view.findViewById(R.id.progress_budget);
        btnNextMonth = view.findViewById(R.id.btn_next_month);

        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ExpenseAdapter(this);
        recycler.setAdapter(adapter);
        SwipeToDelete.attach(recycler, position -> {
            Expense expense = adapter.getItem(position);
            if (expense != null) {
                onDelete(expense);
            }
        });

        view.findViewById(R.id.btn_prev_month).setOnClickListener(v -> {
            viewedMonth = MonthUtils.addMonths(viewedMonth, -1);
            loadSpending();
        });
        btnNextMonth.setOnClickListener(v -> {
            long currentMonth = MonthUtils.startOfMonth(System.currentTimeMillis());
            if (viewedMonth < currentMonth) {
                viewedMonth = MonthUtils.addMonths(viewedMonth, 1);
                loadSpending();
            }
        });
        view.findViewById(R.id.btn_budget).setOnClickListener(v -> {
            if (getContext() == null) {
                return;
            }
            BudgetDialog.show(requireContext(), uid, petId, this::loadSpending);
        });
        view.findViewById(R.id.btn_add_expense).setOnClickListener(v -> openAddExpense());
        btnRetry.setOnClickListener(v -> loadSpending());
    }

    @Override
    public void onResume() {
        super.onResume();
        loadSpending();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_MONTH, viewedMonth);
    }

    private void openAddExpense() {
        if (getContext() == null) {
            return;
        }
        long defaultDate = MonthUtils.defaultExpenseDate(viewedMonth, System.currentTimeMillis());
        ExpenseDialog.show(requireContext(), null, petId, defaultDate, this::loadSpending);
    }

    private void loadSpending() {
        if (db == null || getView() == null) {
            return;
        }
        final int token = ++loadToken;
        final long start = viewedMonth;
        final long end = MonthUtils.startOfNextMonth(start);
        updateMonthHeader(start);
        updateOfflineNote();
        showLoading();

        io.execute(() -> {
            List<Expense> expenses = null;
            boolean failed = false;
            try {
                expenses = db.getExpensesForPetMonth(uid, petId, start, end);
            } catch (RuntimeException e) {
                failed = true;
            }
            final List<Expense> result = expenses;
            final boolean error = failed;
            mainHandler.post(() -> {
                if (!isAdded() || getView() == null || token != loadToken) {
                    return;
                }
                render(result, error);
            });
        });
    }

    private void render(@Nullable List<Expense> expenses, boolean error) {
        if (error || expenses == null) {
            adapter.submit(Collections.emptyList());
            cardSummary.setVisibility(View.GONE);
            showError();
            return;
        }
        cardSummary.setVisibility(View.VISIBLE);
        adapter.submit(expenses);
        double total = ExpenseRules.total(expenses);
        double budget = prefs == null ? 0 : prefs.getMonthlyBudget(uid, petId);
        renderSummary(total, budget);
        if (expenses.isEmpty()) {
            showEmpty();
        } else {
            recycler.setVisibility(View.VISIBLE);
            stateContainer.setVisibility(View.GONE);
        }
    }

    private void updateMonthHeader(long monthStart) {
        if (tvMonth == null || getContext() == null) {
            return;
        }
        tvMonth.setText(ReminderFormat.monthLabel(monthStart));
        long currentMonth = MonthUtils.startOfMonth(System.currentTimeMillis());
        boolean canGoNext = monthStart < currentMonth;
        if (btnNextMonth != null) {
            btnNextMonth.setEnabled(canGoNext);
            btnNextMonth.setAlpha(canGoNext ? 1f : 0.35f);
        }
    }

    private void renderSummary(double spent, double budget) {
        if (getContext() == null) {
            return;
        }
        tvTotal.setText(MoneyFormat.pkr(spent));
        boolean hasBudget = budget > 0;
        boolean over = hasBudget && ExpenseRules.isOverBudget(spent, budget);
        if (!hasBudget) {
            tvBudget.setText(getString(R.string.spending_no_budget)
                    + "\n" + getString(R.string.spending_budget_none_hint));
            tvBudget.setTextColor(ContextCompat.getColor(requireContext(),
                    R.color.pp_text_secondary));
            budgetProgress.setProgress(0);
        } else {
            String first = getString(R.string.spending_budget_of,
                    MoneyFormat.pkr(spent), MoneyFormat.pkr(budget));
            String second = over
                    ? getString(R.string.spending_over_budget,
                    MoneyFormat.pkr(Math.round((spent - budget) * 100.0) / 100.0))
                    : getString(R.string.spending_budget_remaining,
                    MoneyFormat.pkr(ExpenseRules.remaining(spent, budget)));
            tvBudget.setText(first + "\n" + second);
            tvBudget.setTextColor(ContextCompat.getColor(requireContext(),
                    over ? R.color.pp_error : R.color.pp_text_secondary));
            budgetProgress.setProgress(ExpenseRules.budgetPercent(spent, budget));
        }
        int progressColor = ContextCompat.getColor(requireContext(),
                over ? R.color.pp_error : R.color.pp_primary);
        budgetProgress.setProgressTintList(ColorStateList.valueOf(progressColor));
        budgetProgress.setProgressBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(requireContext(), R.color.pp_border)));
        AppCompatButton budgetButton = requireView().findViewById(R.id.btn_budget);
        budgetButton.setText(hasBudget ? R.string.spending_budget_edit
                : R.string.spending_budget_set);
    }

    private void showLoading() {
        cardSummary.setVisibility(View.INVISIBLE);
        recycler.setVisibility(View.INVISIBLE);
        stateContainer.setVisibility(View.VISIBLE);
        stateProgress.setVisibility(View.VISIBLE);
        stateTitle.setVisibility(View.GONE);
        stateMessage.setVisibility(View.GONE);
        btnRetry.setVisibility(View.GONE);
    }

    private void showEmpty() {
        recycler.setVisibility(View.GONE);
        stateContainer.setVisibility(View.VISIBLE);
        stateProgress.setVisibility(View.GONE);
        stateTitle.setVisibility(View.VISIBLE);
        stateTitle.setText(R.string.spending_empty_title);
        stateMessage.setVisibility(View.VISIBLE);
        stateMessage.setText(R.string.spending_empty_message);
        btnRetry.setVisibility(View.GONE);
    }

    private void showError() {
        recycler.setVisibility(View.GONE);
        stateContainer.setVisibility(View.VISIBLE);
        stateProgress.setVisibility(View.GONE);
        stateTitle.setVisibility(View.VISIBLE);
        stateTitle.setText(R.string.spending_error);
        stateMessage.setVisibility(View.GONE);
        btnRetry.setVisibility(View.VISIBLE);
    }

    private void updateOfflineNote() {
        if (offlineNote != null && getContext() != null) {
            offlineNote.setVisibility(NetworkUtils.isOnline(requireContext())
                    ? View.GONE : View.VISIBLE);
        }
    }

    @Override
    public void onEdit(Expense expense) {
        if (getContext() == null) {
            return;
        }
        ExpenseDialog.show(requireContext(), expense, petId, expense.getDate(),
                this::loadSpending);
    }

    @Override
    public void onDelete(Expense expense) {
        if (getContext() == null) {
            return;
        }
        String message = getString(R.string.delete_expense_message,
                expense.getLabel(), MoneyFormat.pkr(expense.getAmount()));
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_expense_title)
                .setMessage(message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> deleteExpense(expense))
                .show();
    }

    private void deleteExpense(Expense expense) {
        if (db == null || !isAdded()) {
            return;
        }
        try {
            int rows = db.deleteExpense(expense.getId(), uid);
            if (rows > 0) {
                Toast.makeText(requireContext(), R.string.expense_deleted,
                        Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(requireContext(), R.string.error_save_changed,
                        Toast.LENGTH_SHORT).show();
            }
        } catch (RuntimeException e) {
            Toast.makeText(requireContext(), R.string.error_save_changed,
                    Toast.LENGTH_SHORT).show();
        }
        loadSpending();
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
