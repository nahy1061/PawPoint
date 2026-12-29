package com.example.pawpoint.data.repo;

import android.content.Context;

import com.example.pawpoint.R;
import com.example.pawpoint.model.Comment;
import com.example.pawpoint.model.Post;
import com.example.pawpoint.util.AuthErrorMapper;
import com.example.pawpoint.util.CityCoords;
import com.example.pawpoint.util.CommunityRules;
import com.example.pawpoint.util.LikeSyncRules;
import com.example.pawpoint.util.NetworkUtils;
import com.example.pawpoint.util.PriceBoardRules;
import com.example.pawpoint.util.SessionManager;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.Transaction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Stage 8: Firestore access for posts, comments, likes and reports.
 * Likes and reports use transactions so the counters and child documents
 * change together, exactly as the security rules require.
 */
public final class CommunityRepository {

    public interface PostsCallback {
        void onSuccess(List<Post> posts, Set<String> likedPostIds);

        void onError(String message);
    }

    public interface CommentsCallback {
        void onSuccess(List<Comment> comments);

        void onError(String message);
    }

    public interface PostStateCallback {
        void onSuccess(Post post, boolean likedByMe, boolean reportedByMe);

        void onError(String message);
    }

    public interface LikeCallback {
        void onSuccess(boolean liked, int likeCount);

        void onError(String message);
    }

    public interface ReportCallback {
        void onSuccess(boolean hiddenNow);

        void onError(String message);
    }

    public interface CommentCallback {
        void onSuccess(Comment comment);

        void onError(String message);
    }

    public interface ActionCallback {
        void onSuccess();

        void onError(String message);
    }

    private static final class LikeState {
        boolean liked;
        int count;
    }

    private CommunityRepository() {
    }

    // ------------------------------------------------------------- reading

    public static void loadVisiblePosts(Context context, PostsCallback cb) {
        final Context app = context.getApplicationContext();
        SessionManager session = new SessionManager(app);
        final String uid = session.getUid();
        if (!session.isLoggedIn() || uid.isEmpty()) {
            cb.onError(app.getString(R.string.error_signin_required));
            return;
        }
        final boolean online = NetworkUtils.isOnline(app);
        final FirebaseFirestore db = FirebaseFirestore.getInstance();
        final Query query = db.collection("posts").whereEqualTo("hidden", false);

        // Stage 9 speed fix: two phases. Phase 1 reads Firestore's local cache,
        // which already holds every write this phone has seen, so the feed can
        // paint in milliseconds instead of waiting for the server.
        query.get(Source.CACHE).addOnCompleteListener(cacheTask -> {
            boolean delivered = cacheTask.isSuccessful();
            if (delivered) {
                deliverFeed(cacheTask.getResult(), uid, Source.CACHE, db, cb);
            }
            if (!online) {
                // Offline: the cache is all we get. Report only if it failed.
                if (!delivered) {
                    cb.onError(errorMessage(app, cacheTask.getException()));
                }
                return;
            }
            // Phase 2: ask the server for the fresh truth. If it fails but the
            // cache already painted, keep the stale feed and the offline banner
            // instead of replacing it with an error screen.
            query.get(Source.SERVER).addOnCompleteListener(serverTask -> {
                if (serverTask.isSuccessful()) {
                    deliverFeed(serverTask.getResult(), uid, Source.SERVER, db, cb);
                } else if (!delivered) {
                    cb.onError(errorMessage(app, serverTask.getException()));
                }
            });
        });
    }

    /** Parses one query result, fires onSuccess, then fills the feed hearts. */
    private static void deliverFeed(QuerySnapshot snapshot, String uid, Source source,
                                    FirebaseFirestore db, PostsCallback cb) {
        List<Post> posts = new ArrayList<>();
        if (snapshot != null) {
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                Post post = parsePost(doc);
                if (post != null && !post.isHidden()
                        && CommunityRules.isDisplayablePost(post)) {
                    posts.add(post);
                }
            }
        }
        final List<Post> visible = CommunityRules.filterAndSort(
                posts, "", "", "", false, null);
        if (visible.isEmpty()) {
            cb.onSuccess(visible, new HashSet<>());
            return;
        }
        // Load this user's like document for each visible post so feed hearts start filled.
        final List<String> postIds = new ArrayList<>();
        final List<Task<DocumentSnapshot>> likeTasks = new ArrayList<>();
        for (Post post : visible) {
            postIds.add(post.getId());
            likeTasks.add(db.collection("posts").document(post.getId())
                    .collection("likes").document(uid).get(source));
        }
        Tasks.whenAllComplete(likeTasks).addOnCompleteListener(allTask -> {
            Set<String> likedIds = new HashSet<>();
            for (int i = 0; i < likeTasks.size(); i++) {
                Task<DocumentSnapshot> likeTask = likeTasks.get(i);
                if (likeTask.isSuccessful() && likeTask.getResult() != null
                        && likeTask.getResult().exists()) {
                    likedIds.add(postIds.get(i));
                }
            }
            cb.onSuccess(visible, likedIds);
        });
    }

    public static void loadPost(Context context, String postId, PostStateCallback cb) {
        final Context app = context.getApplicationContext();
        SessionManager session = new SessionManager(app);
        final String uid = session.getUid();
        if (!session.isLoggedIn() || uid.isEmpty()) {
            cb.onError(app.getString(R.string.error_signin_required));
            return;
        }
        if (postId == null || postId.trim().isEmpty()) {
            cb.onError(app.getString(R.string.community_error_post_not_found));
            return;
        }
        final boolean online = NetworkUtils.isOnline(app);
        final DocumentReference postRef = FirebaseFirestore.getInstance()
                .collection("posts").document(postId);

        // Phase 1: paint from the local cache the moment it is on disk.
        postRef.get(Source.CACHE).addOnCompleteListener(cacheTask -> {
            final boolean delivered = cacheTask.isSuccessful()
                    && deliverPost(postRef, cacheTask.getResult(),
                    uid, Source.CACHE, cb);
            if (!online) {
                if (!delivered) {
                    cb.onError(cacheTask.isSuccessful()
                            ? app.getString(R.string.community_error_post_not_found)
                            : errorMessage(app, cacheTask.getException()));
                }
                return;
            }
            // Phase 2: the server has the final word (fresh edits, deletions).
            postRef.get(Source.SERVER).addOnCompleteListener(serverTask -> {
                if (serverTask.isSuccessful()) {
                    if (!deliverPost(postRef, serverTask.getResult(),
                            uid, Source.SERVER, cb)) {
                        cb.onError(app.getString(R.string.community_error_post_not_found));
                    }
                } else if (!delivered) {
                    cb.onError(errorMessage(app, serverTask.getException()));
                }
            });
        });
    }

    /** Renders one post read (post + this user's like/report docs) from one source. */
    private static boolean deliverPost(DocumentReference postRef, DocumentSnapshot doc,
                                       String uid, Source source, PostStateCallback cb) {
        Post post = parsePost(doc);
        if (post == null || !CommunityRules.isDisplayablePost(post)
                || (post.isHidden() && !post.isOwnedBy(uid))) {
            return false;
        }
        final Task<DocumentSnapshot> likeTask = postRef.collection("likes")
                .document(uid).get(source);
        final Task<DocumentSnapshot> reportTask = postRef.collection("reports")
                .document(uid).get(source);
        Tasks.whenAllComplete(likeTask, reportTask).addOnCompleteListener(allTask -> {
            boolean liked = likeTask.isSuccessful() && likeTask.getResult() != null
                    && likeTask.getResult().exists();
            boolean reported = reportTask.isSuccessful() && reportTask.getResult() != null
                    && reportTask.getResult().exists();
            cb.onSuccess(post, liked, reported);
        });
        return true;
    }

    public static void loadComments(Context context, String postId, CommentsCallback cb) {
        final Context app = context.getApplicationContext();
        if (!signedIn(app)) {
            cb.onError(app.getString(R.string.error_signin_required));
            return;
        }
        if (postId == null || postId.trim().isEmpty()) {
            cb.onError(app.getString(R.string.community_error_comments));
            return;
        }
        final boolean online = NetworkUtils.isOnline(app);
        final Query query = FirebaseFirestore.getInstance()
                .collection("posts").document(postId)
                .collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(200);

        // Phase 1: cached comments paint instantly; phase 2 refreshes them.
        query.get(Source.CACHE).addOnCompleteListener(cacheTask -> {
            boolean delivered = cacheTask.isSuccessful();
            if (delivered) {
                deliverComments(cacheTask.getResult(), cb);
            }
            if (!online) {
                if (!delivered) {
                    cb.onError(errorMessage(app, cacheTask.getException()));
                }
                return;
            }
            query.get(Source.SERVER).addOnCompleteListener(serverTask -> {
                if (serverTask.isSuccessful()) {
                    deliverComments(serverTask.getResult(), cb);
                } else if (!delivered) {
                    cb.onError(errorMessage(app, serverTask.getException()));
                }
            });
        });
    }

    private static void deliverComments(QuerySnapshot snapshot, CommentsCallback cb) {
        List<Comment> comments = new ArrayList<>();
        if (snapshot != null) {
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                Comment comment = parseComment(doc);
                if (comment != null) {
                    comments.add(comment);
                }
            }
        }
        cb.onSuccess(comments);
    }

    // ------------------------------------------------------------- writing

    public static void createPost(Context context, String category, String petType,
                                  String city, String text, ActionCallback cb) {
        final Context app = context.getApplicationContext();
        SessionManager session = new SessionManager(app);
        String uid = session.getUid();
        if (!session.isLoggedIn() || uid.isEmpty()) {
            cb.onError(app.getString(R.string.error_signin_required));
            return;
        }
        if (!NetworkUtils.isOnline(app)) {
            cb.onError(app.getString(R.string.error_offline_write));
            return;
        }
        String safeCategory = category == null ? "" : category.trim();
        String safePetType = petType == null ? "" : petType.trim();
        String safeCity = CityCoords.normalize(city);
        String safeText = text == null ? "" : text.trim();
        if (!CommunityRules.isValidPostDraft(safeCategory, safePetType,
                safeCity == null ? "" : safeCity, safeText)) {
            cb.onError(app.getString(R.string.community_error_invalid_post));
            return;
        }
        Map<String, Object> data = new HashMap<>();
        data.put("authorUid", uid);
        data.put("username", CommunityRules.username(session.getName()));
        data.put("text", safeText);
        data.put("category", safeCategory);
        data.put("petType", safePetType);
        data.put("city", safeCity);
        data.put("likeCount", 0);
        data.put("reportCount", 0);
        data.put("hidden", false);
        data.put("vetVerified", false);
        data.put("createdAt", System.currentTimeMillis());
        FirebaseFirestore.getInstance().collection("posts").add(data)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        cb.onSuccess();
                    } else {
                        cb.onError(errorMessage(app, task.getException()));
                    }
                });
    }

    /** Updates only the editable content fields of an author's own visible post. */
    public static void updatePost(Context context, String postId, String category,
                                  String petType, String city, String text,
                                  ActionCallback cb) {
        final Context app = context.getApplicationContext();
        SessionManager session = new SessionManager(app);
        String uid = session.getUid();
        if (!session.isLoggedIn() || uid.isEmpty()) {
            cb.onError(app.getString(R.string.error_signin_required));
            return;
        }
        if (!NetworkUtils.isOnline(app)) {
            cb.onError(app.getString(R.string.error_offline_write));
            return;
        }
        if (postId == null || postId.trim().isEmpty()) {
            cb.onError(app.getString(R.string.community_error_post_not_found));
            return;
        }
        String safeCategory = category == null ? "" : category.trim();
        String safePetType = petType == null ? "" : petType.trim();
        String safeCity = CityCoords.normalize(city);
        String safeText = text == null ? "" : text.trim();
        if (!CommunityRules.isValidPostDraft(safeCategory, safePetType,
                safeCity == null ? "" : safeCity, safeText)) {
            cb.onError(app.getString(R.string.community_error_invalid_post));
            return;
        }
        Map<String, Object> changes = new HashMap<>();
        changes.put("category", safeCategory);
        changes.put("petType", safePetType);
        changes.put("city", safeCity);
        changes.put("text", safeText);
        FirebaseFirestore.getInstance().collection("posts").document(postId.trim())
                .update(changes)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        cb.onSuccess();
                    } else {
                        cb.onError(errorMessage(app, task.getException()));
                    }
                });
    }

    /** Deletes the author's own post document. */
    public static void deletePost(Context context, String postId, ActionCallback cb) {
        final Context app = context.getApplicationContext();
        SessionManager session = new SessionManager(app);
        String uid = session.getUid();
        if (!session.isLoggedIn() || uid.isEmpty()) {
            cb.onError(app.getString(R.string.error_signin_required));
            return;
        }
        if (!NetworkUtils.isOnline(app)) {
            cb.onError(app.getString(R.string.error_offline_write));
            return;
        }
        if (postId == null || postId.trim().isEmpty()) {
            cb.onError(app.getString(R.string.community_error_post_not_found));
            return;
        }
        FirebaseFirestore.getInstance().collection("posts").document(postId.trim())
                .delete()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        cb.onSuccess();
                    } else {
                        cb.onError(errorMessage(app, task.getException()));
                    }
                });
    }

    public static void createComment(Context context, String postId, String text,
                                     CommentCallback cb) {
        final Context app = context.getApplicationContext();
        SessionManager session = new SessionManager(app);
        String uid = session.getUid();
        if (!session.isLoggedIn() || uid.isEmpty()) {
            cb.onError(app.getString(R.string.error_signin_required));
            return;
        }
        if (!NetworkUtils.isOnline(app)) {
            cb.onError(app.getString(R.string.error_offline_write));
            return;
        }
        String safeText = text == null ? "" : text.trim();
        if (postId == null || postId.trim().isEmpty()
                || !CommunityRules.isValidCommentText(safeText)) {
            cb.onError(app.getString(R.string.community_error_invalid_comment));
            return;
        }
        final String username = CommunityRules.username(session.getName());
        final long createdAt = System.currentTimeMillis();
        Map<String, Object> data = new HashMap<>();
        data.put("authorUid", uid);
        data.put("username", username);
        data.put("text", safeText);
        data.put("createdAt", createdAt);
        FirebaseFirestore.getInstance().collection("posts").document(postId)
                .collection("comments").add(data)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        cb.onError(errorMessage(app, task.getException()));
                        return;
                    }
                    Comment comment = new Comment();
                    comment.setId(task.getResult().getId());
                    comment.setAuthorUid(uid);
                    comment.setUsername(username);
                    comment.setText(safeText);
                    comment.setCreatedAt(createdAt);
                    cb.onSuccess(comment);
                });
    }

    public static void deleteComment(Context context, String postId, Comment comment,
                                     ActionCallback cb) {
        final Context app = context.getApplicationContext();
        SessionManager session = new SessionManager(app);
        String uid = session.getUid();
        if (!session.isLoggedIn() || uid.isEmpty()) {
            cb.onError(app.getString(R.string.error_signin_required));
            return;
        }
        if (!NetworkUtils.isOnline(app)) {
            cb.onError(app.getString(R.string.error_offline_write));
            return;
        }
        if (comment == null || comment.getId().isEmpty()
                || !CommunityRules.canDeleteComment(comment, uid)) {
            cb.onError(app.getString(R.string.community_error_comment_owner));
            return;
        }
        FirebaseFirestore.getInstance().collection("posts").document(postId)
                .collection("comments").document(comment.getId())
                .delete()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        cb.onSuccess();
                    } else {
                        cb.onError(errorMessage(app, task.getException()));
                    }
                });
    }

    /**
     * Stage 9: makes the server match desiredLiked instead of blindly flipping
     * it. Taps can queue up while a request is in flight, so a call that finds
     * the server already correct does nothing (LikeSyncRules.NOOP) and a call
     * that lost the race can simply be repeated.
     */
    public static void setLike(Context context, String postId, boolean desiredLiked,
                               LikeCallback cb) {
        final Context app = context.getApplicationContext();
        SessionManager session = new SessionManager(app);
        final String uid = session.getUid();
        if (!session.isLoggedIn() || uid.isEmpty()) {
            cb.onError(app.getString(R.string.error_signin_required));
            return;
        }
        if (!NetworkUtils.isOnline(app)) {
            cb.onError(app.getString(R.string.error_offline_write));
            return;
        }
        if (postId == null || postId.trim().isEmpty()) {
            cb.onError(app.getString(R.string.community_error_post_not_found));
            return;
        }
        final FirebaseFirestore db = FirebaseFirestore.getInstance();
        final DocumentReference postRef = db.collection("posts").document(postId);
        final DocumentReference likeRef = postRef.collection("likes").document(uid);
        db.runTransaction(new Transaction.Function<LikeState>() {
            @Override
            public LikeState apply(Transaction transaction) throws FirebaseFirestoreException {
                DocumentSnapshot post = transaction.get(postRef);
                DocumentSnapshot like = transaction.get(likeRef);
                LikeSyncRules.Action action = LikeSyncRules.nextAction(
                        post.exists(),
                        Boolean.TRUE.equals(post.getBoolean("hidden")),
                        like.exists(),
                        desiredLiked);
                if (action == LikeSyncRules.Action.REJECT) {
                    throw new FirebaseFirestoreException("Post is not available",
                            FirebaseFirestoreException.Code.NOT_FOUND);
                }
                LikeState state = new LikeState();
                state.liked = desiredLiked;
                state.count = LikeSyncRules.nextCount(intValue(post.get("likeCount")), action);
                if (action == LikeSyncRules.Action.CREATE) {
                    Map<String, Object> likeData = new HashMap<>();
                    likeData.put("uid", uid);
                    likeData.put("createdAt", System.currentTimeMillis());
                    transaction.set(likeRef, likeData);
                    transaction.update(postRef, "likeCount", state.count);
                } else if (action == LikeSyncRules.Action.DELETE) {
                    transaction.delete(likeRef);
                    transaction.update(postRef, "likeCount", state.count);
                }
                // NOOP writes nothing: the rules reject a same-value update,
                // and the server state we just read is already the truth.
                return state;
            }
        }).addOnCompleteListener(task -> {
            if (task.isSuccessful() && task.getResult() != null) {
                cb.onSuccess(task.getResult().liked, task.getResult().count);
            } else {
                cb.onError(errorMessage(app, task.getException()));
            }
        });
    }

    /** Adds one report; the third report also sets hidden = true in the same transaction. */
    public static void reportPost(Context context, String postId, String reason,
                                  ReportCallback cb) {
        final Context app = context.getApplicationContext();
        SessionManager session = new SessionManager(app);
        final String uid = session.getUid();
        if (!session.isLoggedIn() || uid.isEmpty()) {
            cb.onError(app.getString(R.string.error_signin_required));
            return;
        }
        if (!NetworkUtils.isOnline(app)) {
            cb.onError(app.getString(R.string.error_offline_write));
            return;
        }
        final String safeReason = reason == null ? "" : reason.trim();
        if (postId == null || postId.trim().isEmpty()
                || !CommunityRules.isValidReportReason(safeReason)) {
            cb.onError(app.getString(R.string.community_error_report_failed));
            return;
        }
        final FirebaseFirestore db = FirebaseFirestore.getInstance();
        final DocumentReference postRef = db.collection("posts").document(postId);
        final DocumentReference reportRef = postRef.collection("reports").document(uid);
        db.runTransaction(new Transaction.Function<Boolean>() {
            @Override
            public Boolean apply(Transaction transaction) throws FirebaseFirestoreException {
                DocumentSnapshot post = transaction.get(postRef);
                if (!post.exists() || Boolean.TRUE.equals(post.getBoolean("hidden"))
                        || uid.equals(post.getString("authorUid"))) {
                    throw new FirebaseFirestoreException("Post is not available",
                            FirebaseFirestoreException.Code.NOT_FOUND);
                }
                DocumentSnapshot existing = transaction.get(reportRef);
                if (existing.exists()) {
                    throw new FirebaseFirestoreException("Already reported",
                            FirebaseFirestoreException.Code.ALREADY_EXISTS);
                }
                int nextCount = intValue(post.get("reportCount")) + 1;
                boolean hiddenNow = CommunityRules.isHiddenAfterReports(nextCount);
                Map<String, Object> data = new HashMap<>();
                data.put("uid", uid);
                data.put("reason", safeReason);
                data.put("createdAt", System.currentTimeMillis());
                transaction.set(reportRef, data);
                transaction.update(postRef, "reportCount", nextCount, "hidden", hiddenNow);
                return hiddenNow;
            }
        }).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                cb.onSuccess(Boolean.TRUE.equals(task.getResult()));
            } else {
                cb.onError(errorMessage(app, task.getException()));
            }
        });
    }

    // -------------------------------------------------------------- helpers

    private static boolean signedIn(Context app) {
        SessionManager session = new SessionManager(app);
        return session.isLoggedIn() && !session.getUid().isEmpty();
    }

    private static Post parsePost(DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) {
            return null;
        }
        Post post = new Post();
        post.setId(doc.getId());
        post.setAuthorUid(stringValue(doc.get("authorUid")));
        post.setUsername(stringValue(doc.get("username")));
        post.setText(stringValue(doc.get("text")));
        post.setCategory(stringValue(doc.get("category")));
        post.setPetType(stringValue(doc.get("petType")));
        post.setCity(stringValue(doc.get("city")));
        post.setLikeCount(intValue(doc.get("likeCount")));
        post.setReportCount(intValue(doc.get("reportCount")));
        post.setHidden(Boolean.TRUE.equals(doc.getBoolean("hidden")));
        post.setVetVerified(Boolean.TRUE.equals(doc.getBoolean("vetVerified")));
        post.setCreatedAt(longValue(doc.get("createdAt")));
        return post;
    }

    private static Comment parseComment(DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) {
            return null;
        }
        Comment comment = new Comment();
        comment.setId(doc.getId());
        comment.setAuthorUid(stringValue(doc.get("authorUid")));
        comment.setUsername(stringValue(doc.get("username")));
        comment.setText(stringValue(doc.get("text")));
        comment.setCreatedAt(longValue(doc.get("createdAt")));
        if (comment.getAuthorUid().isEmpty()
                || !PriceBoardRules.isValidText(comment.getUsername(),
                CommunityRules.MAX_USERNAME)
                || !CommunityRules.isValidCommentText(comment.getText())
                || comment.getCreatedAt() <= 0) {
            return null;
        }
        return comment;
    }

    private static String stringValue(Object value) {
        return value instanceof String ? ((String) value).trim() : "";
    }

    private static int intValue(Object value) {
        return value instanceof Number ? Math.max(0, ((Number) value).intValue()) : 0;
    }

    private static long longValue(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0L;
    }

    private static String errorMessage(Context app, Exception e) {
        if (e instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code =
                    ((FirebaseFirestoreException) e).getCode();
            if (code == FirebaseFirestoreException.Code.ALREADY_EXISTS) {
                return app.getString(R.string.community_error_already_reported);
            }
            if (code == FirebaseFirestoreException.Code.NOT_FOUND) {
                return app.getString(R.string.community_error_post_not_found);
            }
        }
        if (e == null) {
            return app.getString(R.string.community_error_generic);
        }
        return AuthErrorMapper.message(app, e);
    }
}
