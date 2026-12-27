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
import com.google.android.material.card.MaterialCardView;

/**
 * Lets the user swipe a list row to the left to delete it.
 * The row slides back before the fragment asks for confirmation.
 */
public final class SwipeToDelete extends ItemTouchHelper.SimpleCallback {

    public interface Listener {
        void onSwipeToDelete(int position);
    }

    private static final float TRIGGER_FRACTION = 0.25f;
    private static final float DEFAULT_CORNER_RADIUS_DP = 24f;

    private final Listener listener;
    private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RecyclerView.ViewHolder armedHolder;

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

    /**
     * Normally ItemTouchHelper slides a swiped row off screen, then calls onSwiped, and keeps
     * drawing its background. If the user cancels the dialog there is no row removal to clear
     * that state. We disable the automatic off-screen swipe so the row always snaps back;
     * clearView() then opens the confirmation after the snap-back finishes.
     */
    @Override
    public float getSwipeThreshold(@NonNull RecyclerView.ViewHolder viewHolder) {
        return Float.MAX_VALUE;
    }

    @Override
    public float getSwipeEscapeVelocity(float defaultValue) {
        return Float.MAX_VALUE;
    }

    @Override
    public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
        // Not called: getSwipeThreshold/getSwipeEscapeVelocity keep ItemTouchHelper in snap-back mode.
    }

    @Override
    public void onChildDraw(@NonNull Canvas canvas, @NonNull RecyclerView recyclerView,
                            @NonNull RecyclerView.ViewHolder viewHolder, float dX, float dY,
                            int actionState, boolean isCurrentlyActive) {
        View item = viewHolder.itemView;
        if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE) {
            if (isCurrentlyActive) {
                float trigger = item.getWidth() * TRIGGER_FRACTION;
                if (dX <= -trigger) {
                    armedHolder = viewHolder;
                } else if (armedHolder == viewHolder) {
                    armedHolder = null;
                }
            }
            if (dX < 0f) {
                drawDeleteBackground(canvas, item);
            }
        }
        super.onChildDraw(canvas, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
    }

    private void drawDeleteBackground(Canvas canvas, View item) {
        float radius = cornerRadius(item);
        // Draw the whole card shape at the original bounds so the red card matches the row.
        canvas.drawRoundRect(item.getLeft(), item.getTop(), item.getRight(), item.getBottom(),
                radius, radius, backgroundPaint);

        Drawable icon = ContextCompat.getDrawable(item.getContext(), R.drawable.ic_delete);
        if (icon == null) {
            return;
        }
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

    @Override
    public void clearView(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
        boolean confirm = armedHolder == viewHolder
                && recyclerView.isAttachedToWindow()
                && viewHolder.itemView.getParent() != null;
        if (armedHolder == viewHolder) {
            armedHolder = null;
        }
        super.clearView(recyclerView, viewHolder);

        if (!confirm) {
            return;
        }
        int position = viewHolder.getBindingAdapterPosition();
        if (position == RecyclerView.NO_POSITION) {
            return;
        }
        recyclerView.post(() -> {
            if (!recyclerView.isAttachedToWindow()) {
                return;
            }
            int currentPosition = viewHolder.getBindingAdapterPosition();
            if (currentPosition != RecyclerView.NO_POSITION) {
                listener.onSwipeToDelete(currentPosition);
            }
        });
    }

    private static float cornerRadius(View item) {
        if (item instanceof MaterialCardView) {
            float radius = ((MaterialCardView) item).getRadius();
            if (radius > 0f) {
                return radius;
            }
        }
        return dp(item.getContext(), DEFAULT_CORNER_RADIUS_DP);
    }

    private static float dp(Context context, float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics());
    }
}
