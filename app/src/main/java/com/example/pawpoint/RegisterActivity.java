package com.example.pawpoint;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.pawpoint.data.local.AppPrefs;
import com.example.pawpoint.data.repo.AuthRepository;
import com.example.pawpoint.util.GoogleAuthHelper;
import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.UiUtils;
import com.example.pawpoint.util.Validators;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Locale;

public class RegisterActivity extends AppCompatActivity {

    private TextInputLayout tilName;
    private TextInputLayout tilEmail;
    private TextInputLayout tilPassword;
    private TextInputLayout tilConfirm;
    private TextInputEditText etName;
    private TextInputEditText etEmail;
    private TextInputEditText etPassword;
    private TextInputEditText etConfirm;
    private AuthRepository auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_register);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar), R.string.register_title);

        auth = new AuthRepository(this);

        tilName = findViewById(R.id.til_name);
        tilEmail = findViewById(R.id.til_email);
        tilPassword = findViewById(R.id.til_password);
        tilConfirm = findViewById(R.id.til_confirm);
        etName = findViewById(R.id.et_name);
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        etConfirm = findViewById(R.id.et_confirm);

        findViewById(R.id.btn_register).setOnClickListener(v -> attemptRegister());
        // Google Sign-In creates the account on first use and logs in immediately.
        new GoogleAuthHelper(this, (Button) findViewById(R.id.btn_google), auth,
                (uid, name, email) -> {
                    new SessionManager(this).saveLogin(uid, name, email);
                    new AppPrefs(this).setOnboardingDone(true);
                    Intent intent = new Intent(this, MainActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                });
    }

    private void attemptRegister() {
        tilName.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
        tilConfirm.setError(null);

        String name = UiUtils.text(etName);
        String email = UiUtils.text(etEmail).toLowerCase(Locale.ROOT);
        String password = UiUtils.rawText(etPassword);
        String confirm = UiUtils.rawText(etConfirm);

        boolean ok = true;
        if (!Validators.isValidName(name)) {
            tilName.setError(getString(R.string.error_name));
            ok = false;
        }
        if (!Validators.isValidEmail(email)) {
            tilEmail.setError(getString(R.string.error_email));
            ok = false;
        }
        if (!Validators.isValidPassword(password)) {
            tilPassword.setError(getString(R.string.error_password_rule));
            ok = false;
        }
        if (!Validators.passwordsMatch(password, confirm)) {
            tilConfirm.setError(getString(R.string.error_password_match));
            ok = false;
        }
        if (!ok) {
            return;
        }

        // Firebase Auth creates the account and Firestore stores users/{uid}.
        auth.register(name, email, password, new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess(String uid, String registeredName) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(RegisterActivity.this, R.string.register_success, Toast.LENGTH_SHORT).show();
                finish(); // back to Login
            }

            @Override
            public void onError(String message, String code) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if ("ERROR_EMAIL_ALREADY_IN_USE".equals(code)) {
                    tilEmail.setError(message);
                } else if ("ERROR_WEAK_PASSWORD".equals(code)) {
                    tilPassword.setError(message);
                } else if ("ERROR_INVALID_EMAIL".equals(code)) {
                    tilEmail.setError(message);
                } else {
                    Toast.makeText(RegisterActivity.this, message, Toast.LENGTH_LONG).show();
                }
            }
        });
    }
}
