package com.example.pawpoint.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.R;
import com.example.pawpoint.model.Post;
import com.example.pawpoint.util.CommunityFormat;
import com.example.pawpoint.util.CommunityRules;
import com.example.pawpoint.util.MotionUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Stage 8: community post cards. Likes toggle on the card; saving is local
 * and lives in the three-dot menu, together with edit/delete for the author.
 */
public class PostAdapter extends RecyclerView.Adapter<PostAdapter.PostViewHolder> {

    /** Any non-empty payload skips the change animation (plain rebind). */
    private static final String PAYLOAD_REBIND = "rebind";

    public interface Listener {
        void onPostClick(Post post);

        void onToggleLike(Post post);

        void onToggleSave(Post post);

        void onEditPost(Post post);

        void onDeletePost(Post post);

        void onReport(Post post);
    }

    private final List<Post> items = new ArrayList<>();
    private final Set<String> savedIds = new HashSet<>();
    private final Set<String> likedIds = new HashSet<>();
    private final Set<String> popLikeIds = new HashSet<>();
    private final Listener listener;
    private String currentUid = "";

    public PostAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setCurrentUid(String uid) {
        currentUid = uid == null ? "" : uid;
    }

    public void setSavedIds(Set<String> ids) {
        savedIds.clear();
        if (ids != null) {
            savedIds.addAll(ids);
        }
    }

    public void setLikedIds(Set<String> ids) {
        likedIds.clear();
        if (ids != null) {
            likedIds.addAll(ids);
        }
    }

    public void submit(List<Post> posts) {
        items.clear();
        if (posts != null) {
            items.addAll(posts);
        }
        notifyDataSetChanged();
    }

    /**
     * Rebinds one card after an optimistic or confirmed like change.
     * The payload tells RecyclerView to just rebind the row: without it the
     * default cross-fade draws the old row (old empty heart) on top of the
     * new one and cuts through the heart pop animation.
     */
    public void notifyPostChanged(String postId) {
        if (postId == null) {
            return;
        }
        for (int i = 0; i < items.size(); i++) {
            if (postId.equals(items.get(i).getId())) {
                notifyItemChanged(i, PAYLOAD_REBIND);
                return;
            }
        }
    }

    /**
     * Rebinds one card and pops its heart icon. Called on the tap itself
     * (Stage 9); the pop runs once during the rebind, then the id is forgotten.
     */
    public void popLike(String postId) {
        if (postId == null) {
            return;
        }
        for (int i = 0; i < items.size(); i++) {
            if (postId.equals(items.get(i).getId())) {
                popLikeIds.add(postId);
                notifyItemChanged(i, PAYLOAD_REBIND);
                return;
            }
        }
    }

    @NonNull
    @Override
    public PostViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_post, parent, false);
        return new PostViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PostViewHolder h, int position) {
        Post post = items.get(position);
        Context ctx = h.itemView.getContext();
        h.category.setText(ctx.getString(CommunityFormat.categoryLabelRes(post.getCategory())));
        CommunityFormat.applyCategoryTag(h.category, post.getCategory());
        h.vet.setVisibility(post.isVetVerified() ? View.VISIBLE : View.GONE);
        h.author.setText(CommunityFormat.authorCity(ctx, post.getUsername(), post.getCity()));
        h.text.setText(post.getText());
        h.pet.setText(ctx.getString(CommunityFormat.petLabelRes(post.getPetType())));
        h.time.setText(CommunityFormat.timeAgo(ctx, post.getCreatedAt(),
                System.currentTimeMillis()));

        boolean saved = post.getId() != null && savedIds.contains(post.getId());
        boolean liked = post.getId() != null && likedIds.contains(post.getId());
        int likeColor = ContextCompat.getColor(ctx, liked
                ? R.color.pp_heart : R.color.pp_text_secondary);
        h.likeIcon.setImageResource(liked
                ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        h.likeIcon.setImageTintList(ColorStateList.valueOf(likeColor));
        h.likes.setText(CommunityFormat.likeCount(ctx, post.getLikeCount()));
        h.likes.setTextColor(likeColor);
        h.likeButton.setContentDescription(ctx.getString(liked
                ? R.string.community_unlike : R.string.community_like));

        // Stage 9: pop the heart once after a confirmed like (no-op if motion is off).
        if (post.getId() != null && popLikeIds.remove(post.getId())) {
            MotionUtils.popHeart(h.likeIcon);
        }

        h.itemView.setOnClickListener(v -> listener.onPostClick(post));
        h.likeButton.setOnClickListener(v -> listener.onToggleLike(post));
        h.more.setOnClickListener(v -> showMenu(ctx, h.more, post, saved));
    }

    private void showMenu(Context ctx, View anchor, Post post, boolean saved) {
        PopupMenu popup = new PopupMenu(ctx, anchor);
        popup.inflate(R.menu.menu_post);
        MenuItem saveItem = popup.getMenu().findItem(R.id.action_post_save);
        if (saveItem != null) {
            saveItem.setTitle(saved ? R.string.community_unsave_cd : R.string.community_save);
        }
        MenuItem editItem = popup.getMenu().findItem(R.id.action_post_edit);
        if (editItem != null) {
            editItem.setVisible(CommunityRules.canEditPost(post, currentUid));
        }
        MenuItem deleteItem = popup.getMenu().findItem(R.id.action_post_delete);
        if (deleteItem != null) {
            deleteItem.setVisible(CommunityRules.canDeletePost(post, currentUid));
        }
        MenuItem reportItem = popup.getMenu().findItem(R.id.action_post_report);
        if (reportItem != null) {
            reportItem.setVisible(CommunityRules.canReportPost(post, currentUid));
        }
        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_post_save) {
                listener.onToggleSave(post);
                return true;
            }
            if (id == R.id.action_post_edit) {
                listener.onEditPost(post);
                return true;
            }
            if (id == R.id.action_post_delete) {
                listener.onDeletePost(post);
                return true;
            }
            if (id == R.id.action_post_report) {
                listener.onReport(post);
                return true;
            }
            return false;
        });
        popup.show();
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class PostViewHolder extends RecyclerView.ViewHolder {
        final TextView category;
        final TextView vet;
        final TextView author;
        final TextView text;
        final TextView pet;
        final TextView time;
        final View likeButton;
        final ImageView likeIcon;
        final TextView likes;
        final ImageButton more;

        PostViewHolder(@NonNull View itemView) {
            super(itemView);
            category = itemView.findViewById(R.id.tv_post_category);
            vet = itemView.findViewById(R.id.tv_post_vet);
            author = itemView.findViewById(R.id.tv_post_author);
            text = itemView.findViewById(R.id.tv_post_text);
            pet = itemView.findViewById(R.id.tv_post_pet);
            time = itemView.findViewById(R.id.tv_post_time);
            likeButton = itemView.findViewById(R.id.btn_post_like);
            likeIcon = itemView.findViewById(R.id.iv_post_like);
            likes = itemView.findViewById(R.id.tv_post_likes);
            more = itemView.findViewById(R.id.btn_post_more);
        }
    }
}
