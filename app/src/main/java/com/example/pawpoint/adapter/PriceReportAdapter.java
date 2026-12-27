package com.example.pawpoint.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.R;
import com.example.pawpoint.model.PriceReport;
import com.example.pawpoint.util.MoneyFormat;
import com.example.pawpoint.util.PriceBoardRules;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Stage 8 price board cards: price per kg first, report date always, Old badge after 60 days. */
public class PriceReportAdapter extends RecyclerView.Adapter<PriceReportAdapter.PriceViewHolder> {

    public interface Listener {
        void onDelete(PriceReport report);
    }

    private final List<PriceReport> items = new ArrayList<>();
    private final Listener listener;
    private String currentUid = "";

    public PriceReportAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setCurrentUid(String uid) {
        currentUid = uid == null ? "" : uid;
    }

    public void submit(List<PriceReport> reports) {
        items.clear();
        if (reports != null) {
            items.addAll(reports);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PriceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_price_report, parent, false);
        return new PriceViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PriceViewHolder h, int position) {
        PriceReport report = items.get(position);
        Context ctx = h.itemView.getContext();

        double perKg = PriceBoardRules.pricePerKg(report);
        h.perKg.setText(ctx.getString(R.string.price_per_kg_value,
                MoneyFormat.pkr(Math.max(0, perKg))));
        h.itemBrand.setText(ctx.getString(R.string.price_item_brand,
                report.getItem(), report.getBrand()));
        h.shopCity.setText(ctx.getString(R.string.price_shop_city,
                report.getShop(), report.getCity()));

        DecimalFormat weightFormat = new DecimalFormat("#,##0.##",
                DecimalFormatSymbols.getInstance(Locale.US));
        h.weightPaid.setText(ctx.getString(R.string.price_weight_value,
                weightFormat.format(report.getWeightKg()),
                MoneyFormat.pkr(report.getPrice())));

        SimpleDateFormat dateFormat = new SimpleDateFormat("d MMM yyyy", Locale.getDefault());
        h.date.setText(ctx.getString(R.string.price_reported_on,
                dateFormat.format(new Date(report.getReportedAt()))));
        h.oldBadge.setVisibility(
                PriceBoardRules.isOld(report.getReportedAt(), System.currentTimeMillis())
                        ? View.VISIBLE : View.GONE);

        boolean owned = report.isOwnedBy(currentUid);
        h.delete.setVisibility(owned ? View.VISIBLE : View.GONE);
        h.delete.setOnClickListener(v -> listener.onDelete(report));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class PriceViewHolder extends RecyclerView.ViewHolder {
        final TextView perKg;
        final TextView itemBrand;
        final TextView shopCity;
        final TextView weightPaid;
        final TextView date;
        final TextView oldBadge;
        final ImageButton delete;

        PriceViewHolder(@NonNull View itemView) {
            super(itemView);
            perKg = itemView.findViewById(R.id.tv_price_per_kg);
            itemBrand = itemView.findViewById(R.id.tv_price_item_brand);
            shopCity = itemView.findViewById(R.id.tv_price_shop_city);
            weightPaid = itemView.findViewById(R.id.tv_price_weight_paid);
            date = itemView.findViewById(R.id.tv_price_report_date);
            oldBadge = itemView.findViewById(R.id.tv_price_old);
            delete = itemView.findViewById(R.id.btn_delete_price);
        }
    }
}
