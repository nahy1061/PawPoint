package com.example.pawpoint;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.data.repo.AuthRepository;
import com.example.pawpoint.util.GoogleAuthHelper;
import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.UiUtils;
import com.example.pawpoint.util.Validators;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Locale;

public class LoginActivity extends AppCompatActivity {

    private TextInputLayout tilEmail;
    private TextInputLayout tilPassword;
    private TextInputEditText etEmail;
    private TextInputEditText etPassword;
    private Button btnLogin;
    private AuthRepository auth;
    private SessionManager session;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);
        UiUtils.applyInsets(findViewById(R.id.root));

        auth = new AuthRepository(this);
        session = new SessionManager(this);

        tilEmail = findViewById(R.id.til_email);
        tilPassword = findViewById(R.id.til_password);
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);

        btnLogin = findViewById(R.id.btn_login);
        btnLogin.setOnClickListener(v -> attemptLogin());

        findViewById(R.id.tv_register).setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));
        findViewById(R.id.tv_forgot).setOnClickListener(v ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)));
        // Google Sign-In: same result as a normal login (session + open Home).
        new GoogleAuthHelper(this, (Button) findViewById(R.id.btn_google), auth,
                (uid, name, email) -> {
                    session.saveLogin(uid, name, email);
                    new AppPrefs(LoginActivity.this).setOnboardingDone(true);
                    goToHome();
                });
    }

    private void attemptLogin() {
        tilEmail.setError(null);
        tilPassword.setError(null);

        String email = UiUtils.text(etEmail).toLowerCase(Locale.ROOT);
        String password = UiUtils.rawText(etPassword);

        boolean ok = true;
        if (!Validators.isValidEmail(email)) {
            tilEmail.setError(getString(R.string.error_email));
            ok = false;
        }
        if (password.isEmpty()) {
            tilPassword.setError(getString(R.string.error_password_required));
            ok = false;
        }
        if (!ok) {
            return;
        }

        // Firebase Auth (Stage 2). Disable the button while the request is running.
        btnLogin.setEnabled(false);
        auth.signIn(email, password, new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess(String uid, String name) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                btnLogin.setEnabled(true);
                session.saveLogin(uid, name, email);
                new AppPrefs(LoginActivity.this).setOnboardingDone(true);
                goToHome();
            }

            @Override
            public void onError(String message, String code) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                btnLogin.setEnabled(true);
                Toast.makeText(LoginActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void goToHome() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}
