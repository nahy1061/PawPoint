package com.example.pawpoint;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.util.UiUtils;
import com.example.pawpoint.util.Validators;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Simulated password recovery: checks the email exists, then opens the reset screen. */
public class ForgotPasswordActivity extends AppCompatActivity {

    private TextInputLayout tilEmail;
    private TextInputEditText etEmail;
    private DBHelper db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_forgot_password);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar), R.string.forgot_title);

        db = DBHelper.getInstance(this);
        tilEmail = findViewById(R.id.til_email);
        etEmail = findViewById(R.id.et_email);

        findViewById(R.id.btn_send).setOnClickListener(v -> sendLink());
    }

    private void sendLink() {
        tilEmail.setError(null);
        String email = UiUtils.text(etEmail);

        if (!Validators.isValidEmail(email)) {
            tilEmail.setError(getString(R.string.error_email));
            return;
        }
        if (!db.emailExists(email)) {
            tilEmail.setError(getString(R.string.error_email_not_found));
            return;
        }

        Toast.makeText(this, getString(R.string.recovery_sent, email), Toast.LENGTH_LONG).show();
        Intent intent = new Intent(this, ResetPasswordActivity.class);
        intent.putExtra(ResetPasswordActivity.EXTRA_EMAIL, email);
        startActivity(intent);
        finish();
    }
}
