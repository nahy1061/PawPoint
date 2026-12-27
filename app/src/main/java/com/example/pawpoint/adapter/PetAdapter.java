package com.example.pawpoint.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.R;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.util.PetAvatar;
import com.example.pawpoint.util.PetFormat;

import java.util.ArrayList;
import java.util.List;

/** Pet cards on the My Pets tab. Tapping opens details; the menu edits or deletes. */
public class PetAdapter extends RecyclerView.Adapter<PetAdapter.PetViewHolder> {

    public interface Listener {
        void onOpen(Pet pet);
        void onEdit(Pet pet);
        void onDelete(Pet pet);
    }

    private final List<Pet> items = new ArrayList<>();
    private final Listener listener;

    public PetAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<Pet> pets) {
        items.clear();
        if (pets != null) {
            items.addAll(pets);
        }
        notifyDataSetChanged();
    }

    public Pet getItem(int position) {
        return position >= 0 && position < items.size() ? items.get(position) : null;
    }

    @NonNull
    @Override
    public PetViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_pet, parent, false);
        return new PetViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PetViewHolder holder, int position) {
        Pet pet = items.get(position);
        Context context = holder.itemView.getContext();
        PetAvatar.bind(holder.avatar, holder.initial, pet);
        holder.name.setText(pet.getName());
        holder.meta.setText(PetFormat.meta(context, pet));
        String breed = pet.getBreed().trim();
        holder.breed.setVisibility(breed.isEmpty() ? View.GONE : View.VISIBLE);
        holder.breed.setText(breed);

        holder.itemView.setOnClickListener(v -> listener.onOpen(pet));
        holder.more.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(context, v);
            popup.inflate(R.menu.menu_pet_item);
            popup.setOnMenuItemClickListener(item -> {
                int id = item.getItemId();
                if (id == R.id.action_edit_pet) {
                    listener.onEdit(pet);
                    return true;
                }
                if (id == R.id.action_delete_pet) {
                    listener.onDelete(pet);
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

    static class PetViewHolder extends RecyclerView.ViewHolder {
        final ImageView avatar;
        final TextView initial;
        final TextView name;
        final TextView meta;
        final TextView breed;
        final ImageButton more;

        PetViewHolder(@NonNull View itemView) {
            super(itemView);
            avatar = itemView.findViewById(R.id.img_pet_avatar);
            initial = itemView.findViewById(R.id.tv_pet_initial);
            name = itemView.findViewById(R.id.tv_pet_name);
            meta = itemView.findViewById(R.id.tv_pet_meta);
            breed = itemView.findViewById(R.id.tv_pet_breed);
            more = itemView.findViewById(R.id.btn_pet_more);
        }
    }
}
