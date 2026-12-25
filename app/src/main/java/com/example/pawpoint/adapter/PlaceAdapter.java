package com.example.pawpoint.adapter;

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
import com.example.pawpoint.data.Place;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A3: custom RecyclerView adapter.
 * Each row supports: tap (details), long-press (context menu: edit/delete)
 * and the three-dot button (popup menu: call/directions/favourite).
 */
public class PlaceAdapter extends RecyclerView.Adapter<PlaceAdapter.PlaceViewHolder> {

    public interface Listener {
        void onPlaceClick(Place place);
        void onEdit(Place place);
        void onDelete(Place place);
        void onCall(Place place);
        void onDirections(Place place);
        void onToggleFavourite(Place place);
    }

    private final List<Place> items = new ArrayList<>();
    private final Listener listener;

    public PlaceAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<Place> places) {
        items.clear();
        items.addAll(places);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PlaceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_place, parent, false);
        return new PlaceViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull PlaceViewHolder h, int position) {
        Place p = items.get(position);

        h.name.setText(p.getName());
        h.address.setText(p.getAddress());
        boolean hasPhone = p.getPhone() != null && !p.getPhone().isEmpty();
        h.phone.setVisibility(hasPhone ? View.VISIBLE : View.GONE);
        h.phone.setText(p.getPhone());
        h.rating.setText(String.format(Locale.US, "%.1f", p.getRating()));
        h.badge24.setVisibility(p.isOpen24() ? View.VISIBLE : View.GONE);
        h.sample.setVisibility(p.isUserAdded() ? View.GONE : View.VISIBLE);
        h.favourite.setVisibility(p.isFavourite() ? View.VISIBLE : View.INVISIBLE);
        h.category.setImageResource(iconFor(p.getCategory()));

        h.itemView.setOnClickListener(v -> listener.onPlaceClick(p));

        // Context menu (long press)
        h.itemView.setOnCreateContextMenuListener((menu, v, info) -> {
            menu.setHeaderTitle(p.getName());
            menu.add(0, 1, 0, R.string.edit).setOnMenuItemClickListener(item -> {
                listener.onEdit(p);
                return true;
            });
            menu.add(0, 2, 1, R.string.delete).setOnMenuItemClickListener(item -> {
                listener.onDelete(p);
                return true;
            });
        });

        // Popup menu (three dots)
        h.more.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(v.getContext(), v);
            popup.inflate(R.menu.menu_place_popup);
            popup.getMenu().findItem(R.id.popup_favourite).setTitle(
                    p.isFavourite() ? R.string.remove_favourite : R.string.add_favourite);
            popup.setOnMenuItemClickListener(item -> {
                int id = item.getItemId();
                if (id == R.id.popup_call) {
                    listener.onCall(p);
                } else if (id == R.id.popup_directions) {
                    listener.onDirections(p);
                } else if (id == R.id.popup_favourite) {
                    listener.onToggleFavourite(p);
                }
                return true;
            });
            popup.show();
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static int iconFor(String category) {
        if (Place.SHOP.equals(category)) {
            return R.drawable.ic_store;
        } else if (Place.SHELTER.equals(category)) {
            return R.drawable.ic_home;
        }
        return R.drawable.ic_vet;
    }

    static class PlaceViewHolder extends RecyclerView.ViewHolder {
        final ImageView category;
        final ImageView favourite;
        final ImageButton more;
        final TextView name;
        final TextView address;
        final TextView phone;
        final TextView rating;
        final TextView badge24;
        final TextView sample;

        PlaceViewHolder(@NonNull View itemView) {
            super(itemView);
            category = itemView.findViewById(R.id.img_category);
            favourite = itemView.findViewById(R.id.img_favourite);
            more = itemView.findViewById(R.id.btn_more);
            name = itemView.findViewById(R.id.tv_name);
            address = itemView.findViewById(R.id.tv_address);
            phone = itemView.findViewById(R.id.tv_phone);
            rating = itemView.findViewById(R.id.tv_rating);
            badge24 = itemView.findViewById(R.id.tv_24h);
            sample = itemView.findViewById(R.id.tv_sample);
        }
    }
}
