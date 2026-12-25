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

public class ResetPasswordActivity extends AppCompatActivity {

    public static final String EXTRA_EMAIL = "extra_email";

    private TextInputLayout tilPassword;
    private TextInputLayout tilConfirm;
    private TextInputEditText etPassword;
    private TextInputEditText etConfirm;
    private DBHelper db;
    private String email;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_reset_password);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar), R.string.reset_title);

        email = getIntent().getStringExtra(EXTRA_EMAIL);
        if (email == null) {
            finish();
            return;
        }

        db = DBHelper.getInstance(this);
        tilPassword = findViewById(R.id.til_password);
        tilConfirm = findViewById(R.id.til_confirm);
        etPassword = findViewById(R.id.et_password);
        etConfirm = findViewById(R.id.et_confirm);

        findViewById(R.id.btn_reset).setOnClickListener(v -> resetPassword());
    }

    private void resetPassword() {
        tilPassword.setError(null);
        tilConfirm.setError(null);

        String password = UiUtils.rawText(etPassword);
        String confirm = UiUtils.rawText(etConfirm);

        boolean ok = true;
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

        if (db.updatePassword(email, password)) {
            Toast.makeText(this, R.string.reset_success, Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        }
    }
}
