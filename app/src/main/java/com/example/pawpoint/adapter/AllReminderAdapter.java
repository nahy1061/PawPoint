package com.example.pawpoint.adapter;

import android.content.Context;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.R;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.model.Reminder;
import com.example.pawpoint.model.ReminderWithPet;
import com.example.pawpoint.util.PetAvatar;
import com.example.pawpoint.util.ReminderFormat;
import com.example.pawpoint.util.ReminderRules;

import java.util.ArrayList;
import java.util.List;

/** All reminders for all of the owner's pets, shown nearest first. */
public class AllReminderAdapter extends RecyclerView.Adapter<AllReminderAdapter.ViewHolder> {

    public interface Listener {
        void onOpen(ReminderWithPet item);
    }

    private final List<ReminderWithPet> items = new ArrayList<>();
    private final Listener listener;

    public AllReminderAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<ReminderWithPet> entries) {
        items.clear();
        if (entries != null) {
            items.addAll(entries);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_all_reminder, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ReminderWithPet entry = items.get(position);
        Reminder reminder = entry.getReminder();
        Pet pet = entry.getPet();
        Context context = holder.itemView.getContext();
        long now = System.currentTimeMillis();

        PetAvatar.bind(holder.avatar, holder.initial, pet);
        holder.title.setText(reminder.getTitle());
        holder.pet.setText(pet.getName());
        holder.due.setText(ReminderFormat.dueText(context, reminder.getDueDate(), now));

        String repeatText = ReminderFormat.repeatLabel(context,
                ReminderRules.normalizeRepeatDays(reminder.getRepeatDays()));
        holder.repeat.setVisibility(repeatText.isEmpty() ? View.GONE : View.VISIBLE);
        holder.repeat.setText(repeatText);

        boolean done = reminder.isDone();
        holder.done.setVisibility(done ? View.VISIBLE : View.GONE);
        holder.title.setPaintFlags(done
                ? holder.title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG
                : holder.title.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
        holder.itemView.setAlpha(done ? 0.65f : 1f);
        holder.itemView.setOnClickListener(v -> listener.onOpen(entry));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView avatar;
        final TextView initial;
        final TextView title;
        final TextView pet;
        final TextView due;
        final TextView repeat;
        final TextView done;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            avatar = itemView.findViewById(R.id.img_all_reminder_avatar);
            initial = itemView.findViewById(R.id.tv_all_reminder_initial);
            title = itemView.findViewById(R.id.tv_all_reminder_title);
            pet = itemView.findViewById(R.id.tv_all_reminder_pet);
            due = itemView.findViewById(R.id.tv_all_reminder_due);
            repeat = itemView.findViewById(R.id.tv_all_reminder_repeat);
            done = itemView.findViewById(R.id.tv_all_reminder_done);
        }
    }
}
