package com.example.pawpoint.util;

import android.content.Intent;
import android.widget.Button;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.pawpoint.R;
import com.example.pawpoint.data.repo.AuthRepository;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.CommonStatusCodes;
import com.google.android.gms.tasks.Task;

/**
 * Google Sign-In UI + token hand-off (shared by Login and Register screens).
 * Steps: pick a Google account -> get an ID token -> AuthRepository swaps it for a Firebase session.
 */
public class GoogleAuthHelper {

    public interface OnSignedIn {
        void onSignedIn(String uid, String name, String email);
    }

    private final AppCompatActivity activity;
    private final Button button;
    private final AuthRepository auth;
    private final OnSignedIn onSignedIn;
    private final ActivityResultLauncher<Intent> launcher;
    private GoogleSignInClient client;

    public GoogleAuthHelper(AppCompatActivity activity, Button button, AuthRepository auth,
                            OnSignedIn onSignedIn) {
        this.activity = activity;
        this.button = button;
        this.auth = auth;
        this.onSignedIn = onSignedIn;
        this.launcher = activity.registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getData() == null) {
                        // User pressed back before picking an account.
                        button.setEnabled(true);
                        return;
                    }
                    handleGoogleResult(result.getData());
                });
        button.setOnClickListener(v -> start());
    }

    /** The web client id is added to resources by the google-services plugin. */
    private String webClientId() {
        int id = activity.getResources().getIdentifier(
                "default_web_client_id", "string", activity.getPackageName());
        return id == 0 ? "" : activity.getString(id);
    }

    private void start() {
        String webClientId = webClientId();
        if (webClientId.isEmpty()) {
            Toast.makeText(activity, R.string.error_google_config, Toast.LENGTH_LONG).show();
            return;
        }
        GoogleSignInOptions options = new GoogleSignInOptions.Builder(
                GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId)
                .requestEmail()
                .requestProfile()
                .build();
        client = GoogleSignIn.getClient(activity, options);
        button.setEnabled(false);
        // Sign out of the Google layer first so the account picker always appears.
        client.signOut().addOnCompleteListener(task -> launcher.launch(client.getSignInIntent()));
    }

    private void handleGoogleResult(Intent data) {
        Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
        task.addOnCompleteListener(completed -> {
            if (!completed.isSuccessful()) {
                button.setEnabled(true);
                showError(completed.getException());
                return;
            }
            GoogleSignInAccount account = task.getResult();
            String idToken = account == null ? null : account.getIdToken();
            if (idToken == null) {
                button.setEnabled(true);
                Toast.makeText(activity, R.string.error_google_config, Toast.LENGTH_LONG).show();
                return;
            }
            auth.signInWithGoogleToken(idToken, new AuthRepository.GoogleCallback() {
                @Override
                public void onSuccess(String uid, String name, String email) {
                    button.setEnabled(true);
                    if (activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    onSignedIn.onSignedIn(uid, name, email);
                }

                @Override
                public void onError(String message, String code) {
                    button.setEnabled(true);
                    if (activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private void showError(Exception e) {
        int status = e instanceof ApiException
                ? ((ApiException) e).getStatus().getStatusCode()
                : CommonStatusCodes.INTERNAL_ERROR;
        if (status == GoogleSignInStatusCodes.SIGN_IN_CANCELLED
                || status == CommonStatusCodes.CANCELED) {
            return;
        }
        int message;
        if (status == CommonStatusCodes.DEVELOPER_ERROR
                || status == CommonStatusCodes.API_NOT_CONNECTED) {
            message = R.string.error_google_config;
        } else if (status == CommonStatusCodes.NETWORK_ERROR) {
            message = R.string.error_network;
        } else {
            message = R.string.error_auth_generic;
        }
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
    }
}
