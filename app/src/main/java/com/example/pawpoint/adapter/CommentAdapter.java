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
import com.example.pawpoint.model.Comment;
import com.example.pawpoint.util.CommunityFormat;
import com.example.pawpoint.util.CommunityRules;

import java.util.ArrayList;
import java.util.List;

/** Stage 8: comments under a post; only the comment author sees the delete button. */
public class CommentAdapter extends RecyclerView.Adapter<CommentAdapter.CommentViewHolder> {

    public interface Listener {
        void onDelete(Comment comment);
    }

    private final List<Comment> items = new ArrayList<>();
    private final Listener listener;
    private String currentUid = "";

    public CommentAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setCurrentUid(String uid) {
        currentUid = uid == null ? "" : uid;
    }

    public void submit(List<Comment> comments) {
        items.clear();
        if (comments != null) {
            items.addAll(comments);
        }
        notifyDataSetChanged();
    }

    public void add(Comment comment) {
        if (comment == null) {
            return;
        }
        items.add(comment);
        notifyItemInserted(items.size() - 1);
    }

    public void remove(Comment comment) {
        if (comment == null) {
            return;
        }
        int index = -1;
        for (int i = 0; i < items.size(); i++) {
            if (comment.getId().equals(items.get(i).getId())) {
                index = i;
                break;
            }
        }
        if (index >= 0) {
            items.remove(index);
            notifyItemRemoved(index);
        }
    }

    public int size() {
        return items.size();
    }

    @NonNull
    @Override
    public CommentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_comment, parent, false);
        return new CommentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CommentViewHolder h, int position) {
        Comment comment = items.get(position);
        Context ctx = h.itemView.getContext();
        h.author.setText(comment.getUsername());
        h.time.setText(CommunityFormat.timeAgo(ctx, comment.getCreatedAt(),
                System.currentTimeMillis()));
        h.text.setText(comment.getText());
        boolean canDelete = CommunityRules.canDeleteComment(comment, currentUid);
        h.delete.setVisibility(canDelete ? View.VISIBLE : View.GONE);
        h.delete.setOnClickListener(canDelete ? v -> listener.onDelete(comment) : null);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class CommentViewHolder extends RecyclerView.ViewHolder {
        final TextView author;
        final TextView time;
        final TextView text;
        final ImageButton delete;

        CommentViewHolder(@NonNull View itemView) {
            super(itemView);
            author = itemView.findViewById(R.id.tv_comment_author);
            time = itemView.findViewById(R.id.tv_comment_time);
            text = itemView.findViewById(R.id.tv_comment_text);
            delete = itemView.findViewById(R.id.btn_delete_comment);
        }
    }
}
