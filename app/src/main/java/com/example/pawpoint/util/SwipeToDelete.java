package com.example.pawpoint.util;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.R;

/**
 * Lets the user swipe a list row to the left to delete it.
 * The row slides back while the fragment asks for confirmation.
 */
public final class SwipeToDelete extends ItemTouchHelper.SimpleCallback {

    public interface Listener {
        void onSwipeToDelete(int position);
    }

    private final Listener listener;
    private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private SwipeToDelete(Listener listener, int backgroundColor) {
        super(0, ItemTouchHelper.LEFT);
        this.listener = listener;
        backgroundPaint.setColor(backgroundColor);
        backgroundPaint.setStyle(Paint.Style.FILL);
    }

    /** Attaches left-swipe deletion to a vertical list. */
    public static void attach(RecyclerView recycler, Listener listener) {
        if (recycler == null || listener == null) {
            return;
        }
        int color = ContextCompat.getColor(recycler.getContext(), R.color.pp_error);
        new ItemTouchHelper(new SwipeToDelete(listener, color)).attachToRecyclerView(recycler);
    }

    @Override
    public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder,
                          @NonNull RecyclerView.ViewHolder target) {
        return false;
    }

    @Override
    public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
        int position = viewHolder.getBindingAdapterPosition();
        // Put the row back under the confirmation dialog; the list reloads after deleting.
        viewHolder.itemView.animate().translationX(0f).setDuration(140).start();
        if (position != RecyclerView.NO_POSITION) {
            listener.onSwipeToDelete(position);
        }
    }

    @Override
    public void onChildDraw(@NonNull Canvas canvas, @NonNull RecyclerView recyclerView,
                            @NonNull RecyclerView.ViewHolder viewHolder, float dX, float dY,
                            int actionState, boolean isCurrentlyActive) {
        View item = viewHolder.itemView;
        if (dX < 0f && actionState == ItemTouchHelper.ACTION_STATE_SWIPE) {
            float radius = dp(item.getContext(), 16f);
            float left = Math.max(item.getLeft(), item.getRight() + dX);
            canvas.drawRoundRect(left, item.getTop(), item.getRight(), item.getBottom(),
                    radius, radius, backgroundPaint);

            Drawable icon = ContextCompat.getDrawable(item.getContext(), R.drawable.ic_delete);
            if (icon != null) {
                int size = (int) dp(item.getContext(), 26f);
                int centerX = (int) (item.getRight() - dp(item.getContext(), 36f));
                int centerY = (item.getTop() + item.getBottom()) / 2;
                Drawable wrapped = DrawableCompat.wrap(icon.mutate());
                DrawableCompat.setTint(wrapped, ContextCompat.getColor(item.getContext(),
                        R.color.pp_on_primary));
                wrapped.setBounds(centerX - size / 2, centerY - size / 2,
                        centerX + size / 2, centerY + size / 2);
                wrapped.draw(canvas);
            }
        }
        super.onChildDraw(canvas, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
    }

    private static float dp(Context context, float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics());
    }
}
