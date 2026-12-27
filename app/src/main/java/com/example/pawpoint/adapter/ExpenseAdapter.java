package com.example.pawpoint.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.R;
import com.example.pawpoint.model.Expense;
import com.example.pawpoint.util.MoneyFormat;
import com.example.pawpoint.util.ReminderFormat;

import java.util.ArrayList;
import java.util.List;

/** Expense rows inside a pet's Spending tab. */
public class ExpenseAdapter extends RecyclerView.Adapter<ExpenseAdapter.ExpenseViewHolder> {

    public interface Listener {
        void onEdit(Expense expense);
        void onDelete(Expense expense);
    }

    private final List<Expense> items = new ArrayList<>();
    private final Listener listener;

    public ExpenseAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<Expense> expenses) {
        items.clear();
        if (expenses != null) {
            items.addAll(expenses);
        }
        notifyDataSetChanged();
    }

    public Expense getItem(int position) {
        return position >= 0 && position < items.size() ? items.get(position) : null;
    }

    @NonNull
    @Override
    public ExpenseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_expense, parent, false);
        return new ExpenseViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ExpenseViewHolder holder, int position) {
        Expense expense = items.get(position);
        Context context = holder.itemView.getContext();
        holder.label.setText(expense.getLabel());
        holder.date.setText(ReminderFormat.shortDate(context, expense.getDate()));
        holder.amount.setText(MoneyFormat.pkr(expense.getAmount()));

        holder.more.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(context, v);
            popup.inflate(R.menu.menu_expense_item);
            popup.setOnMenuItemClickListener(item -> {
                int id = item.getItemId();
                if (id == R.id.action_edit_expense) {
                    listener.onEdit(expense);
                    return true;
                }
                if (id == R.id.action_delete_expense) {
                    listener.onDelete(expense);
                    return true;
                }
                return false;
            });
            popup.show();
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ExpenseViewHolder extends RecyclerView.ViewHolder {
        final TextView label;
        final TextView date;
        final TextView amount;
        final ImageButton more;

        ExpenseViewHolder(@NonNull View itemView) {
            super(itemView);
            label = itemView.findViewById(R.id.tv_expense_label);
            date = itemView.findViewById(R.id.tv_expense_date);
            amount = itemView.findViewById(R.id.tv_expense_amount);
            more = itemView.findViewById(R.id.btn_expense_more);
        }
    }
}
