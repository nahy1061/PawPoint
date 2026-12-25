package com.example.pawpoint.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.R;
import com.example.pawpoint.data.Place;
import com.example.pawpoint.util.GeoUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A3 custom RecyclerView adapter, extended in Stage 3.
 * Each card supports: tap (details), card buttons (Call / WhatsApp / Directions),
 * favourite, long-press context menu (Edit / Delete only for the user's own places)
 * and the three-dot popup menu (Call / WhatsApp / Directions / Favourite / Report).
 */
public class PlaceAdapter extends RecyclerView.Adapter<PlaceAdapter.PlaceViewHolder> {

    public interface Listener {
        void onPlaceClick(Place place);
        void onEdit(Place place);
        void onDelete(Place place);
        void onCall(Place place);
        void onWhatsApp(Place place);
        void onDirections(Place place);
        void onToggleFavourite(Place place);
        void onReport(Place place);
    }

    private final List<Place> items = new ArrayList<>();
    private final Listener listener;
    private String currentUid = "";
    private double originLat;
    private double originLng;

    public PlaceAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setCurrentUid(String uid) {
        this.currentUid = uid == null ? "" : uid;
    }

    /** City centre used to show "x km away" on cards. 0,0 means no origin known. */
    public void setOrigin(double lat, double lng) {
        this.originLat = lat;
        this.originLng = lng;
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
        Context ctx = h.itemView.getContext();
        boolean owned = p.isOwnedBy(currentUid);

        h.name.setText(p.getName());
        h.address.setText(p.getAddress());
        boolean hasPhone = GeoUtils.hasPhone(p);
        h.phone.setVisibility(hasPhone ? View.VISIBLE : View.GONE);
        h.phone.setText(p.getPhone());
        boolean hasWhatsApp = GeoUtils.hasWhatsApp(p);

        boolean hasOrigin = originLat != 0 || originLng != 0;
        double distance = hasOrigin ? GeoUtils.distanceKm(originLat, originLng, p) : -1;
        if (distance >= 0) {
            h.distance.setVisibility(View.VISIBLE);
            h.distance.setText(ctx.getString(R.string.distance_away, distance));
        } else {
            h.distance.setVisibility(View.GONE);
        }

        boolean hasRating = p.getRating() > 0;
        h.rating.setVisibility(hasRating ? View.VISIBLE : View.GONE);
        if (hasRating) {
            h.rating.setText(String.format(Locale.US, "%.1f", p.getRating()));
        }
        h.badge24.setVisibility(p.isOpen24() ? View.VISIBLE : View.GONE);

        // Source badge: Sample for fictional rows, OSM for OpenStreetMap rows.
        if (Place.SOURCE_SAMPLE.equals(p.getSource())) {
            h.sample.setVisibility(View.VISIBLE);
            h.sample.setText(R.string.label_sample);
            h.sample.setBackgroundResource(R.drawable.bg_chip_peach);
            h.sample.setTextColor(ContextCompat.getColor(ctx, R.color.pp_peach_text));
        } else if (Place.SOURCE_OSM.equals(p.getSource())) {
            h.sample.setVisibility(View.VISIBLE);
            h.sample.setText(R.string.label_osm);
            h.sample.setBackgroundResource(R.drawable.bg_chip_blue);
            h.sample.setTextColor(ContextCompat.getColor(ctx, R.color.pp_blue_text));
        } else {
            h.sample.setVisibility(View.GONE);
        }
        bindCategory(h, ctx, p.getCategory());

        boolean favourite = p.isFavourite();
        h.favourite.setImageResource(favourite
                ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        h.favourite.setColorFilter(ContextCompat.getColor(ctx,
                favourite ? R.color.pp_error : R.color.pp_text_secondary));
        h.favourite.setContentDescription(ctx.getString(favourite
                ? R.string.remove_favourite : R.string.add_favourite));
        h.favourite.setOnClickListener(v -> listener.onToggleFavourite(p));

        h.itemView.setOnClickListener(v -> listener.onPlaceClick(p));

        // Context menu (long press): Edit / Delete only for the signed-in owner's rows.
        if (owned) {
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
        } else {
            h.itemView.setOnCreateContextMenuListener(null);
        }

        // Card quick actions. Hide Call / WhatsApp when the place has no such number
        // (very common for OpenStreetMap shops), and keep the gaps tidy.
        h.call.setVisibility(hasPhone ? View.VISIBLE : View.GONE);
        h.whatsApp.setVisibility(hasWhatsApp ? View.VISIBLE : View.GONE);

        int gap = Math.round(8 * ctx.getResources().getDisplayMetrics().density);
        LinearLayout.LayoutParams callLp = (LinearLayout.LayoutParams) h.call.getLayoutParams();
        callLp.setMarginStart(0);
        h.call.setLayoutParams(callLp);
        LinearLayout.LayoutParams waLp = (LinearLayout.LayoutParams) h.whatsApp.getLayoutParams();
        waLp.setMarginStart(hasPhone ? gap : 0);
        h.whatsApp.setLayoutParams(waLp);
        LinearLayout.LayoutParams dirLp = (LinearLayout.LayoutParams) h.directions.getLayoutParams();
        dirLp.setMarginStart(hasPhone || hasWhatsApp ? gap : 0);
        h.directions.setLayoutParams(dirLp);

        h.call.setOnClickListener(v -> listener.onCall(p));
        h.whatsApp.setOnClickListener(v -> listener.onWhatsApp(p));
        h.directions.setOnClickListener(v -> listener.onDirections(p));

        // Popup menu (three dots)
        h.more.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(ctx, v);
            popup.inflate(R.menu.menu_place_popup);
            popup.getMenu().findItem(R.id.popup_call).setVisible(hasPhone);
            popup.getMenu().findItem(R.id.popup_whatsapp).setVisible(hasWhatsApp);
            popup.getMenu().findItem(R.id.popup_favourite).setTitle(
                    favourite ? R.string.remove_favourite : R.string.add_favourite);
            popup.getMenu().findItem(R.id.popup_report).setVisible(!owned);
            popup.setOnMenuItemClickListener(item -> {
                int id = item.getItemId();
                if (id == R.id.popup_call) {
                    listener.onCall(p);
                } else if (id == R.id.popup_whatsapp) {
                    listener.onWhatsApp(p);
                } else if (id == R.id.popup_directions) {
                    listener.onDirections(p);
                } else if (id == R.id.popup_favourite) {
                    listener.onToggleFavourite(p);
                } else if (id == R.id.popup_report) {
                    listener.onReport(p);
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

    /** Gives each category its own icon colour and text badge. */
    private static void bindCategory(PlaceViewHolder h, Context ctx, String category) {
        if (Place.SHOP.equals(category)) {
            h.category.setImageResource(R.drawable.ic_store);
            h.category.setBackgroundResource(R.drawable.bg_icon_circle_peach);
            h.category.setColorFilter(ContextCompat.getColor(ctx, R.color.pp_peach_text));
            h.categoryBadge.setText(R.string.category_shop);
            h.categoryBadge.setBackgroundResource(R.drawable.bg_chip_peach);
            h.categoryBadge.setTextColor(ContextCompat.getColor(ctx, R.color.pp_peach_text));
        } else if (Place.SHELTER.equals(category)) {
            h.category.setImageResource(R.drawable.ic_home);
            h.category.setBackgroundResource(R.drawable.bg_icon_circle_blue);
            h.category.setColorFilter(ContextCompat.getColor(ctx, R.color.pp_blue_text));
            h.categoryBadge.setText(R.string.category_shelter);
            h.categoryBadge.setBackgroundResource(R.drawable.bg_chip_blue);
            h.categoryBadge.setTextColor(ContextCompat.getColor(ctx, R.color.pp_blue_text));
        } else {
            h.category.setImageResource(R.drawable.ic_vet);
            h.category.setBackgroundResource(R.drawable.bg_icon_circle);
            h.category.setColorFilter(ContextCompat.getColor(ctx, R.color.pp_mint_text));
            h.categoryBadge.setText(R.string.category_vet);
            h.categoryBadge.setBackgroundResource(R.drawable.bg_chip);
            h.categoryBadge.setTextColor(ContextCompat.getColor(ctx, R.color.pp_mint_text));
        }
    }

    static class PlaceViewHolder extends RecyclerView.ViewHolder {
        final ImageView category;
        final ImageView favourite;
        final ImageButton more;
        final TextView name;
        final TextView address;
        final TextView phone;
        final TextView distance;
        final TextView categoryBadge;
        final TextView rating;
        final TextView badge24;
        final TextView sample;
        final Button call;
        final Button whatsApp;
        final Button directions;

        PlaceViewHolder(@NonNull View itemView) {
            super(itemView);
            category = itemView.findViewById(R.id.img_category);
            favourite = itemView.findViewById(R.id.btn_favourite);
            more = itemView.findViewById(R.id.btn_more);
            name = itemView.findViewById(R.id.tv_name);
            address = itemView.findViewById(R.id.tv_address);
            phone = itemView.findViewById(R.id.tv_phone);
            distance = itemView.findViewById(R.id.tv_distance);
            categoryBadge = itemView.findViewById(R.id.tv_category);
            rating = itemView.findViewById(R.id.tv_rating);
            badge24 = itemView.findViewById(R.id.tv_24h);
            sample = itemView.findViewById(R.id.tv_sample);
            call = itemView.findViewById(R.id.btn_call);
            whatsApp = itemView.findViewById(R.id.btn_whatsapp);
            directions = itemView.findViewById(R.id.btn_directions);
        }
    }
}
