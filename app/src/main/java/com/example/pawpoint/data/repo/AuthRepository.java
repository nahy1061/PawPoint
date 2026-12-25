package com.example.pawpoint.data.repo;

import android.content.Context;

import androidx.annotation.Nullable;

import com.example.pawpoint.R;
import com.example.pawpoint.util.AuthErrorMapper;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;

/**
 * Firebase Auth (Stage 2): register, login, email reset link and logout.
 * Profile fields (name, email) are also saved to Firestore users/{uid}.
 */
public class AuthRepository {

    public interface AuthCallback {
        void onSuccess(String uid, String name);

        /** @param message friendly text, @param code Firebase error code (may be null) */
        void onError(String message, String code);
    }

    public interface GoogleCallback {
        void onSuccess(String uid, String name, String email);

        void onError(String message, String code);
    }

    public interface SimpleCallback {
        void onDone();

        void onError(String message, String code);
    }

    private final Context appContext;
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore firestore = FirebaseFirestore.getInstance();

    public AuthRepository(Context context) {
        appContext = context.getApplicationContext();
    }

    public boolean isSignedIn() {
        return auth.getCurrentUser() != null;
    }

    @Nullable
    public String currentUid() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null ? null : user.getUid();
    }

    public void signIn(String email, String password, AuthCallback cb) {
        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                cb.onError(failureMessage(task.getException()), errorCode(task.getException()));
                return;
            }
            FirebaseUser user = task.getResult().getUser();
            if (user == null) {
                cb.onError(appContext.getString(R.string.error_auth_generic), null);
                return;
            }
            // Read the saved name. If we are offline, Firestore fails: fall back to the
            // name stored in the Firebase profile or the first part of the email.
            firestore.collection("users").document(user.getUid()).get()
                    .addOnCompleteListener(docTask -> {
                        String name = null;
                        if (docTask.isSuccessful() && docTask.getResult() != null
                                && docTask.getResult().exists()) {
                            name = docTask.getResult().getString("name");
                        }
                        if (name == null || name.trim().isEmpty()) {
                            name = user.getDisplayName();
                        }
                        if (name == null || name.trim().isEmpty()) {
                            name = nameFromEmail(user.getEmail());
                        }
                        cb.onSuccess(user.getUid(), name);
                    });
        });
    }

    public void register(String name, String email, String password, AuthCallback cb) {
        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                cb.onError(failureMessage(task.getException()), errorCode(task.getException()));
                return;
            }
            FirebaseUser user = task.getResult().getUser();
            if (user == null) {
                cb.onError(appContext.getString(R.string.error_auth_generic), null);
                return;
            }
            UserProfileChangeRequest profileUpdate = new UserProfileChangeRequest.Builder()
                    .setDisplayName(name)
                    .build();
            user.updateProfile(profileUpdate);

            long now = System.currentTimeMillis();
            Map<String, Object> profile = new HashMap<>();
            profile.put("name", name);
            profile.put("email", email);
            profile.put("createdAt", now);
            profile.put("updatedAt", now);
            firestore.collection("users").document(user.getUid()).set(profile)
                    .addOnCompleteListener(docTask -> {
                        String uid = user.getUid();
                        // The account is created; the user signs in from the Login screen.
                        auth.signOut();
                        // Even if the profile write failed (offline), login works and the
                        // profile is written again on the next sync.
                        cb.onSuccess(uid, name);
                    });
        });
    }

    /** Exchanges the Google ID token for a Firebase session, then saves users/{uid}. */
    public void signInWithGoogleToken(String idToken, GoogleCallback cb) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        Task<com.google.firebase.auth.AuthResult> task = auth.signInWithCredential(credential);
        task.addOnCompleteListener(completed -> {
            if (!completed.isSuccessful()) {
                Exception e = completed.getException();
                cb.onError(failureMessage(e), errorCode(e));
                return;
            }
            FirebaseUser user = task.getResult().getUser();
            if (user == null) {
                cb.onError(appContext.getString(R.string.error_auth_generic), null);
                return;
            }
            String email = user.getEmail() == null ? "" : user.getEmail();
            String name = user.getDisplayName();
            if (name == null || name.trim().isEmpty()) {
                name = nameFromEmail(email);
            }
            boolean isNewUser = task.getResult().getAdditionalUserInfo() != null
                    && task.getResult().getAdditionalUserInfo().isNewUser();

            long now = System.currentTimeMillis();
            // Merge: keep createdAt on old accounts; only add it for brand new ones.
            Map<String, Object> profile = new HashMap<>();
            profile.put("name", name);
            profile.put("updatedAt", now);
            if (isNewUser) {
                profile.put("email", email);
                profile.put("createdAt", now);
            }
            final String finalName = name;
            firestore.collection("users").document(user.getUid())
                    .set(profile, SetOptions.merge())
                    .addOnCompleteListener(docTask ->
                            // Even if the profile write failed, the Firebase login already worked;
                            // SyncRepository writes the profile again on the next sync.
                            cb.onSuccess(user.getUid(), finalName, email));
        });
    }

    public void sendPasswordReset(String email, SimpleCallback cb) {
        auth.sendPasswordResetEmail(email).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                cb.onDone();
            } else {
                Exception e = task.getException();
                String code = errorCode(e);
                int res = AuthErrorMapper.resetResForCode(code);
                cb.onError(appContext.getString(res), code);
            }
        });
    }

    public void signOut() {
        auth.signOut();
    }

    private String failureMessage(Exception e) {
        return AuthErrorMapper.message(appContext, e);
    }

    @Nullable
    private static String errorCode(Exception e) {
        if (e instanceof FirebaseAuthException) {
            return ((FirebaseAuthException) e).getErrorCode();
        }
        return null;
    }

    private static String nameFromEmail(String email) {
        if (email == null || email.isEmpty()) {
            return "friend";
        }
        int at = email.indexOf('@');
        return at > 0 ? email.substring(0, at) : email;
    }
}
