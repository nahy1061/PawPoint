package com.example.pawpoint.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.R;
import com.example.pawpoint.model.Post;
import com.example.pawpoint.util.CommunityFormat;
import com.example.pawpoint.util.CommunityRules;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Stage 8: community post cards. Saving is local; reports and likes are on the detail screen. */
public class PostAdapter extends RecyclerView.Adapter<PostAdapter.PostViewHolder> {

    public interface Listener {
        void onPostClick(Post post);

        void onToggleSave(Post post);

        void onReport(Post post);
    }

    private final List<Post> items = new ArrayList<>();
    private final Set<String> savedIds = new HashSet<>();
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

    public void submit(List<Post> posts) {
        items.clear();
        if (posts != null) {
            items.addAll(posts);
        }
        notifyDataSetChanged();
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
        h.vet.setVisibility(post.isVetVerified() ? View.VISIBLE : View.GONE);
        h.author.setText(CommunityFormat.authorCity(ctx, post.getUsername(), post.getCity()));
        h.text.setText(post.getText());
        h.pet.setText(ctx.getString(CommunityFormat.petLabelRes(post.getPetType())));
        h.time.setText(CommunityFormat.timeAgo(ctx, post.getCreatedAt(),
                System.currentTimeMillis()));
        h.likes.setText(CommunityFormat.likeCount(ctx, post.getLikeCount()));

        boolean saved = post.getId() != null && savedIds.contains(post.getId());
        h.save.setImageResource(saved ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        h.save.setContentDescription(ctx.getString(
                saved ? R.string.community_unsave_cd : R.string.community_save_cd));

        h.itemView.setOnClickListener(v -> listener.onPostClick(post));
        h.save.setOnClickListener(v -> listener.onToggleSave(post));
        h.more.setOnClickListener(v -> showMenu(ctx, h.more, post, saved));
    }

    private void showMenu(Context ctx, View anchor, Post post, boolean saved) {
        PopupMenu popup = new PopupMenu(ctx, anchor);
        popup.inflate(R.menu.menu_post);
        MenuItem saveItem = popup.getMenu().findItem(R.id.action_post_save);
        if (saveItem != null) {
            saveItem.setTitle(saved ? R.string.community_unsave_cd : R.string.community_save);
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
        final TextView likes;
        final ImageButton save;
        final ImageButton more;

        PostViewHolder(@NonNull View itemView) {
            super(itemView);
            category = itemView.findViewById(R.id.tv_post_category);
            vet = itemView.findViewById(R.id.tv_post_vet);
            author = itemView.findViewById(R.id.tv_post_author);
            text = itemView.findViewById(R.id.tv_post_text);
            pet = itemView.findViewById(R.id.tv_post_pet);
            time = itemView.findViewById(R.id.tv_post_time);
            likes = itemView.findViewById(R.id.tv_post_likes);
            save = itemView.findViewById(R.id.btn_post_save);
            more = itemView.findViewById(R.id.btn_post_more);
        }
    }
}
