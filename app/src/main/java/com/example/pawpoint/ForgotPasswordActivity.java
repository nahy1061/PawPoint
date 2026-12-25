package com.example.pawpoint;

import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.pawpoint.data.repo.AuthRepository;
import com.example.pawpoint.util.UiUtils;
import com.example.pawpoint.util.Validators;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Locale;

/** Sends a real password reset email through Firebase Auth. */
public class ForgotPasswordActivity extends AppCompatActivity {

    private TextInputLayout tilEmail;
    private TextInputEditText etEmail;
    private Button btnSend;
    private AuthRepository auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_forgot_password);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar), R.string.forgot_title);

        auth = new AuthRepository(this);
        tilEmail = findViewById(R.id.til_email);
        etEmail = findViewById(R.id.et_email);

        btnSend = findViewById(R.id.btn_send);
        btnSend.setOnClickListener(v -> sendLink());
    }

    private void sendLink() {
        tilEmail.setError(null);
        String email = UiUtils.text(etEmail).toLowerCase(Locale.ROOT);

        if (!Validators.isValidEmail(email)) {
            tilEmail.setError(getString(R.string.error_email));
            return;
        }

        // Disable while Firebase is sending so a double tap cannot send two emails.
        btnSend.setEnabled(false);
        auth.sendPasswordReset(email, new AuthRepository.SimpleCallback() {
            @Override
            public void onDone() {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                // The same message is shown whether or not the email exists.
                Toast.makeText(ForgotPasswordActivity.this,
                        getString(R.string.recovery_sent, email), Toast.LENGTH_LONG).show();
                finish();
            }

            @Override
            public void onError(String message, String code) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                btnSend.setEnabled(true);
                if ("ERROR_USER_NOT_FOUND".equals(code)) {
                    tilEmail.setError(message);
                } else {
                    Toast.makeText(ForgotPasswordActivity.this, message, Toast.LENGTH_LONG).show();
                }
            }
        });
    }
}
