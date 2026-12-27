package com.example.pawpoint.adapter;

import android.content.Context;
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

import java.util.ArrayList;
import java.util.List;

/**
 * Pages in Home's reminder deck. Each page is one active reminder, nearest
 * first, so the user can swipe through all of them.
 */
public class HomeReminderAdapter extends RecyclerView.Adapter<HomeReminderAdapter.ViewHolder> {

    public interface Listener {
        void onOpenAll();
    }

    private final List<ReminderWithPet> items = new ArrayList<>();
    private final Listener listener;

    public HomeReminderAdapter(Listener listener) {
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
                .inflate(R.layout.item_home_reminder, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ReminderWithPet entry = items.get(position);
        Reminder reminder = entry.getReminder();
        Pet pet = entry.getPet();
        Context context = holder.itemView.getContext();

        // HomeFragment applies the deck peek after layout; reset recycled views first.
        holder.itemView.setAlpha(1f);
        holder.itemView.setScaleX(1f);
        holder.itemView.setScaleY(1f);
        holder.itemView.setTranslationY(0f);

        PetAvatar.bind(holder.avatar, holder.initial, pet);
        holder.title.setText(reminder.getTitle());
        holder.when.setText(context.getString(R.string.notification_reminder_text,
                pet.getName(), ReminderFormat.dueText(context, reminder.getDueDate(),
                        System.currentTimeMillis())));
        boolean many = items.size() > 1;
        holder.page.setVisibility(many ? View.VISIBLE : View.GONE);
        if (many) {
            holder.page.setText(context.getString(R.string.home_reminder_page,
                    position + 1, items.size()));
        }
        holder.itemView.setOnClickListener(v -> listener.onOpenAll());
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView avatar;
        final TextView initial;
        final TextView title;
        final TextView when;
        final TextView page;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            avatar = itemView.findViewById(R.id.img_home_reminder_pet);
            initial = itemView.findViewById(R.id.tv_home_reminder_initial);
            title = itemView.findViewById(R.id.tv_home_reminder_title);
            when = itemView.findViewById(R.id.tv_home_reminder_when);
            page = itemView.findViewById(R.id.tv_home_reminder_page);
        }
    }
}
