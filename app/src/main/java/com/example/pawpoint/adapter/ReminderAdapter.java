package com.example.pawpoint.adapter;

import android.content.Context;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.R;
import com.example.pawpoint.model.Reminder;
import com.example.pawpoint.util.ReminderFormat;
import com.example.pawpoint.util.ReminderRules;

import java.util.ArrayList;
import java.util.List;

/** Reminder cards inside a pet's Reminders tab. */
public class ReminderAdapter extends RecyclerView.Adapter<ReminderAdapter.ReminderViewHolder> {

    public interface Listener {
        void onDone(Reminder reminder);
        void onEdit(Reminder reminder);
        void onDelete(Reminder reminder);
    }

    private final List<Reminder> items = new ArrayList<>();
    private final Listener listener;

    public ReminderAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<Reminder> reminders) {
        items.clear();
        if (reminders != null) {
            items.addAll(reminders);
        }
        notifyDataSetChanged();
    }

    public Reminder getItem(int position) {
        return position >= 0 && position < items.size() ? items.get(position) : null;
    }

    @NonNull
    @Override
    public ReminderViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_reminder, parent, false);
        return new ReminderViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ReminderViewHolder holder, int position) {
        Reminder reminder = items.get(position);
        Context context = holder.itemView.getContext();
        long now = System.currentTimeMillis();

        holder.title.setText(reminder.getTitle());
        holder.due.setText(ReminderFormat.dueText(context, reminder.getDueDate(), now));
        int repeat = ReminderRules.normalizeRepeatDays(reminder.getRepeatDays());
        String repeatText = ReminderFormat.repeatLabel(context, repeat);
        holder.repeat.setVisibility(repeatText.isEmpty() ? View.GONE : View.VISIBLE);
        holder.repeat.setText(repeatText);

        boolean done = reminder.isDone();
        holder.doneButton.setVisibility(done ? View.GONE : View.VISIBLE);
        holder.doneBadge.setVisibility(done ? View.VISIBLE : View.GONE);
        holder.title.setPaintFlags(done
                ? holder.title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG
                : holder.title.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
        holder.itemView.setAlpha(done ? 0.65f : 1f);
        holder.doneButton.setOnClickListener(v -> listener.onDone(reminder));

        holder.more.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(context, v);
            popup.inflate(R.menu.menu_reminder_item);
            popup.setOnMenuItemClickListener(item -> {
                int id = item.getItemId();
                if (id == R.id.action_edit_reminder) {
                    listener.onEdit(reminder);
                    return true;
                }
                if (id == R.id.action_delete_reminder) {
                    listener.onDelete(reminder);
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

    static class ReminderViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView due;
        final TextView repeat;
        final TextView doneBadge;
        final androidx.appcompat.widget.AppCompatButton doneButton;
        final ImageButton more;

        ReminderViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.tv_reminder_title);
            due = itemView.findViewById(R.id.tv_reminder_due);
            repeat = itemView.findViewById(R.id.tv_reminder_repeat);
            doneBadge = itemView.findViewById(R.id.tv_reminder_done_badge);
            doneButton = itemView.findViewById(R.id.btn_reminder_done);
            more = itemView.findViewById(R.id.btn_reminder_more);
        }
    }
}
