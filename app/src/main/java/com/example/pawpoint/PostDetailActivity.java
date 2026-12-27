package com.example.pawpoint;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pawpoint.adapter.CommentAdapter;
import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.data.repo.CommunityRepository;
import com.example.pawpoint.model.Comment;
import com.example.pawpoint.model.Post;
import com.example.pawpoint.util.CommunityFormat;
import com.example.pawpoint.util.CommunityReportDialog;
import com.example.pawpoint.util.CommunityRules;
import com.example.pawpoint.util.NetworkUtils;
import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.UiUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;

/** Stage 8: one post with like, save, report and comments. */
public class PostDetailActivity extends AppCompatActivity implements CommentAdapter.Listener {

    private static final String EXTRA_POST_ID = "extra_community_post_id";

    private ScrollView scrollDetail;
    private View progressDetail;
    private View errorLayout;
    private TextView tvError;
    private AppCompatButton btnRetry;
    private TextView tvOffline;
    private TextView tvCategory;
    private TextView tvVet;
    private TextView tvTime;
    private TextView tvAuthor;
    private TextView tvMeta;
    private TextView tvText;
    private TextView tvHidden;
    private TextView tvLikeCount;
    private TextView tvReports;
    private View btnLike;
    private ImageView ivLike;
    private TextView tvLikeAction;
    private View btnSave;
    private ImageView ivSave;
    private TextView tvSaveAction;
    private View btnReport;
    private TextView tvCommentsStatus;
    private AppCompatButton btnCommentsRetry;
    private RecyclerView recyclerComments;
    private View layoutComposer;
    private TextInputLayout tilComment;
    private TextInputEditText etComment;
    private AppCompatButton btnSendComment;

    private CommentAdapter commentAdapter;
    private AppPrefs prefs;
    private String currentUid = "";
    private String postId = "";
    private Post currentPost;
    private boolean likedByMe;
    private boolean reportedByMe;
    private boolean likeBusy;
    private boolean commentBusy;
    private int loadToken;
    private int commentsToken;

    public static Intent intentFor(Context context, String postId) {
        Intent intent = new Intent(context, PostDetailActivity.class);
        intent.putExtra(EXTRA_POST_ID, postId);
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_post_detail);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar),
                R.string.community_detail_title);

        prefs = new AppPrefs(this);
        SessionManager session = new SessionManager(this);
        currentUid = session.getUid();
        postId = getIntent() == null ? "" : getIntent().getStringExtra(EXTRA_POST_ID);
        if (postId == null) {
            postId = "";
        }
        bindViews();

        commentAdapter = new CommentAdapter(this);
        commentAdapter.setCurrentUid(currentUid);
        recyclerComments.setLayoutManager(new LinearLayoutManager(this));
        recyclerComments.setAdapter(commentAdapter);

        btnRetry.setOnClickListener(v -> loadAll());
        btnLike.setOnClickListener(v -> toggleLike());
        btnSave.setOnClickListener(v -> toggleSave());
        btnReport.setOnClickListener(v -> report());
        btnCommentsRetry.setOnClickListener(v -> loadComments());
        btnSendComment.setOnClickListener(v -> sendComment());

        loadAll();
    }

    private void bindViews() {
        scrollDetail = findViewById(R.id.scroll_detail);
        progressDetail = findViewById(R.id.progress_detail);
        errorLayout = findViewById(R.id.layout_detail_error);
        tvError = findViewById(R.id.tv_detail_error);
        btnRetry = findViewById(R.id.btn_detail_retry);
        tvOffline = findViewById(R.id.tv_detail_offline);
        tvCategory = findViewById(R.id.tv_detail_category);
        tvVet = findViewById(R.id.tv_detail_vet);
        tvTime = findViewById(R.id.tv_detail_time);
        tvAuthor = findViewById(R.id.tv_detail_author);
        tvMeta = findViewById(R.id.tv_detail_meta);
        tvText = findViewById(R.id.tv_detail_text);
        tvHidden = findViewById(R.id.tv_detail_hidden);
        tvLikeCount = findViewById(R.id.tv_detail_like_count);
        tvReports = findViewById(R.id.tv_detail_reports);
        btnLike = findViewById(R.id.btn_detail_like);
        ivLike = findViewById(R.id.iv_detail_like);
        tvLikeAction = findViewById(R.id.tv_detail_like_action);
        btnSave = findViewById(R.id.btn_detail_save);
        ivSave = findViewById(R.id.iv_detail_save);
        tvSaveAction = findViewById(R.id.tv_detail_save_action);
        btnReport = findViewById(R.id.btn_detail_report);
        tvCommentsStatus = findViewById(R.id.tv_comments_status);
        btnCommentsRetry = findViewById(R.id.btn_comments_retry);
        recyclerComments = findViewById(R.id.recycler_comments);
        layoutComposer = findViewById(R.id.layout_comment_composer);
        tilComment = findViewById(R.id.til_comment);
        etComment = findViewById(R.id.et_comment);
        btnSendComment = findViewById(R.id.btn_send_comment);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tvOffline != null) {
            tvOffline.setVisibility(NetworkUtils.isOnline(this) ? View.GONE : View.VISIBLE);
        }
    }

    private void updateOfflineBanner() {
        tvOffline.setVisibility(NetworkUtils.isOnline(this) ? View.GONE : View.VISIBLE);
    }

    private void loadAll() {
        final int token = ++loadToken;
        commentsToken++;
        scrollDetail.setVisibility(View.GONE);
        errorLayout.setVisibility(View.GONE);
        layoutComposer.setVisibility(View.GONE);
        progressDetail.setVisibility(View.VISIBLE);
        currentPost = null;
        stopCommentLoading();
        updateOfflineBanner();

        if (postId.isEmpty()) {
            showError(getString(R.string.community_error_post_not_found));
            return;
        }
        CommunityRepository.loadPost(this, postId, new CommunityRepository.PostStateCallback() {
            @Override
            public void onSuccess(Post post, boolean liked, boolean reported) {
                if (token != loadToken || isFinishing() || isDestroyed()) {
                    return;
                }
                currentPost = post;
                likedByMe = liked;
                reportedByMe = reported;
                likeBusy = false;
                commentBusy = false;
                progressDetail.setVisibility(View.GONE);
                errorLayout.setVisibility(View.GONE);
                scrollDetail.setVisibility(View.VISIBLE);
                renderPost();
                showCommentsState();
                loadComments();
            }

            @Override
            public void onError(String message) {
                if (token != loadToken || isFinishing() || isDestroyed()) {
                    return;
                }
                showError(message);
            }
        });
    }

    private void showError(String message) {
        progressDetail.setVisibility(View.GONE);
        scrollDetail.setVisibility(View.GONE);
        layoutComposer.setVisibility(View.GONE);
        tvError.setText(message);
        errorLayout.setVisibility(View.VISIBLE);
        updateOfflineBanner();
    }

    private void renderPost() {
        if (currentPost == null) {
            return;
        }
        tvCategory.setText(getString(CommunityFormat.categoryLabelRes(
                currentPost.getCategory())));
        CommunityFormat.applyCategoryTag(tvCategory, currentPost.getCategory());
        tvVet.setVisibility(currentPost.isVetVerified() ? View.VISIBLE : View.GONE);
        tvTime.setText(CommunityFormat.timeAgo(this, currentPost.getCreatedAt(),
                System.currentTimeMillis()));
        tvAuthor.setText(currentPost.getUsername());
        tvMeta.setText(CommunityFormat.petCity(this, currentPost.getPetType(),
                currentPost.getCity()));
        tvText.setText(currentPost.getText());
        tvHidden.setVisibility(currentPost.isHidden() ? View.VISIBLE : View.GONE);

        tvLikeCount.setText(CommunityFormat.likeCount(this, currentPost.getLikeCount()));
        boolean showReports = currentPost.getReportCount() > 0;
        tvReports.setVisibility(showReports ? View.VISIBLE : View.GONE);
        if (showReports) {
            tvReports.setText(getString(R.string.community_report_count,
                    currentPost.getReportCount(), CommunityRules.REPORTS_TO_HIDE));
        }

        boolean canLike = !currentPost.isHidden() && !likeBusy;
        int likeColor = ContextCompat.getColor(this,
                likedByMe ? R.color.pp_rose_text : R.color.pp_text_secondary);
        ivLike.setImageResource(likedByMe
                ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        ivLike.setImageTintList(ColorStateList.valueOf(likeColor));
        tvLikeAction.setText(likedByMe
                ? R.string.community_liked : R.string.community_like);
        tvLikeAction.setTextColor(likeColor);
        btnLike.setEnabled(canLike);
        btnLike.setAlpha(canLike ? 1f : 0.45f);

        boolean saved = prefs.isPostSaved(currentUid, currentPost.getId());
        int saveColor = ContextCompat.getColor(this,
                saved ? R.color.pp_mint_text : R.color.pp_text_secondary);
        ivSave.setImageResource(saved
                ? R.drawable.ic_bookmark : R.drawable.ic_bookmark_border);
        ivSave.setImageTintList(ColorStateList.valueOf(saveColor));
        tvSaveAction.setText(saved
                ? R.string.community_saved : R.string.community_save);
        tvSaveAction.setTextColor(saveColor);

        boolean canReport = CommunityRules.canReportPost(currentPost, currentUid)
                && !reportedByMe;
        btnReport.setVisibility(canReport ? View.VISIBLE : View.GONE);
        btnReport.setEnabled(canReport);

        layoutComposer.setVisibility(currentPost.isHidden() ? View.GONE : View.VISIBLE);
    }

    private void toggleLike() {
        if (currentPost == null || currentPost.isHidden() || likeBusy) {
            return;
        }
        likeBusy = true;
        renderPost();
        final int token = loadToken;
        CommunityRepository.toggleLike(this, postId, new CommunityRepository.LikeCallback() {
            @Override
            public void onSuccess(boolean liked, int likeCount) {
                if (token != loadToken || isFinishing() || isDestroyed()) {
                    return;
                }
                likeBusy = false;
                likedByMe = liked;
                if (currentPost != null) {
                    currentPost.setLikeCount(likeCount);
                }
                renderPost();
            }

            @Override
            public void onError(String message) {
                if (token != loadToken || isFinishing() || isDestroyed()) {
                    return;
                }
                likeBusy = false;
                renderPost();
                Toast.makeText(PostDetailActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void toggleSave() {
        if (currentPost == null) {
            return;
        }
        boolean nowSaved = !prefs.isPostSaved(currentUid, currentPost.getId());
        prefs.setPostSaved(currentUid, currentPost.getId(), nowSaved);
        renderPost();
        Toast.makeText(this, nowSaved ? R.string.community_post_saved
                : R.string.community_post_unsaved, Toast.LENGTH_SHORT).show();
    }

    private void report() {
        if (currentPost == null || reportedByMe
                || !CommunityRules.canReportPost(currentPost, currentUid)) {
            Toast.makeText(this, R.string.community_report_unavailable,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        CommunityReportDialog.show(this, currentPost, hiddenNow -> {
            if (isFinishing() || isDestroyed() || currentPost == null) {
                return;
            }
            reportedByMe = true;
            currentPost.setReportCount(currentPost.getReportCount() + 1);
            if (hiddenNow) {
                currentPost.setHidden(true);
            }
            renderPost();
        });
    }

    // ------------------------------------------------------------- comments

    private void showCommentsState() {
        btnCommentsRetry.setVisibility(View.GONE);
        if (commentAdapter.size() == 0) {
            tvCommentsStatus.setText(R.string.community_comments_empty);
            tvCommentsStatus.setVisibility(View.VISIBLE);
            recyclerComments.setVisibility(View.GONE);
        } else {
            tvCommentsStatus.setVisibility(View.GONE);
            recyclerComments.setVisibility(View.VISIBLE);
        }
    }

    private void loadComments() {
        if (currentPost == null || postId.isEmpty()) {
            return;
        }
        final int token = ++commentsToken;
        btnCommentsRetry.setVisibility(View.GONE);
        if (commentAdapter.size() == 0) {
            tvCommentsStatus.setText(R.string.community_comments_loading);
            tvCommentsStatus.setVisibility(View.VISIBLE);
            recyclerComments.setVisibility(View.GONE);
        }
        CommunityRepository.loadComments(this, postId,
                new CommunityRepository.CommentsCallback() {
                    @Override
                    public void onSuccess(List<Comment> comments) {
                        if (token != commentsToken || isFinishing() || isDestroyed()) {
                            return;
                        }
                        commentAdapter.submit(comments);
                        showCommentsState();
                    }

                    @Override
                    public void onError(String message) {
                        if (token != commentsToken || isFinishing() || isDestroyed()) {
                            return;
                        }
                        recyclerComments.setVisibility(View.GONE);
                        tvCommentsStatus.setText(message);
                        tvCommentsStatus.setVisibility(View.VISIBLE);
                        btnCommentsRetry.setVisibility(View.VISIBLE);
                    }
                });
    }

    private void sendComment() {
        if (currentPost == null || currentPost.isHidden() || commentBusy) {
            return;
        }
        tilComment.setError(null);
        String text = UiUtils.text(etComment).trim();
        if (!CommunityRules.isValidCommentText(text)) {
            tilComment.setError(getString(R.string.community_error_invalid_comment));
            return;
        }
        if (!NetworkUtils.isOnline(this)) {
            tilComment.setError(getString(R.string.error_offline_write));
            return;
        }
        commentBusy = true;
        btnSendComment.setEnabled(false);
        btnSendComment.setText(R.string.saving);
        final int token = loadToken;
        CommunityRepository.createComment(this, postId, text,
                new CommunityRepository.CommentCallback() {
                    @Override
                    public void onSuccess(Comment comment) {
                        if (token != loadToken || isFinishing() || isDestroyed()) {
                            return;
                        }
                        stopCommentLoading();
                        etComment.setText("");
                        tilComment.setError(null);
                        commentAdapter.add(comment);
                        showCommentsState();
                        Toast.makeText(PostDetailActivity.this,
                                R.string.community_comment_added,
                                Toast.LENGTH_SHORT).show();
                        if (commentAdapter.size() > 0) {
                            recyclerComments.smoothScrollToPosition(commentAdapter.size() - 1);
                        }
                    }

                    @Override
                    public void onError(String message) {
                        if (token != loadToken || isFinishing() || isDestroyed()) {
                            return;
                        }
                        stopCommentLoading();
                        tilComment.setError(message);
                    }
                });
    }

    private void stopCommentLoading() {
        commentBusy = false;
        btnSendComment.setEnabled(true);
        btnSendComment.setText(R.string.community_comment_send);
    }

    @Override
    public void onDelete(Comment comment) {
        if (currentPost == null || comment == null) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.community_delete_comment_title)
                .setMessage(R.string.community_delete_comment_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, which) -> deleteComment(comment))
                .show();
    }

    private void deleteComment(Comment comment) {
        if (!NetworkUtils.isOnline(this)) {
            Toast.makeText(this, R.string.error_offline_write, Toast.LENGTH_SHORT).show();
            return;
        }
        final int token = loadToken;
        CommunityRepository.deleteComment(this, postId, comment,
                new CommunityRepository.ActionCallback() {
                    @Override
                    public void onSuccess() {
                        if (token != loadToken || isFinishing() || isDestroyed()) {
                            return;
                        }
                        commentAdapter.remove(comment);
                        showCommentsState();
                        Toast.makeText(PostDetailActivity.this,
                                R.string.community_comment_deleted,
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String message) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(PostDetailActivity.this, message,
                                Toast.LENGTH_LONG).show();
                    }
                });
    }
}
