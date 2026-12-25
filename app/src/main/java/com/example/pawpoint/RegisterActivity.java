package com.example.pawpoint;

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

public class RegisterActivity extends AppCompatActivity {

    private TextInputLayout tilName;
    private TextInputLayout tilEmail;
    private TextInputLayout tilPassword;
    private TextInputLayout tilConfirm;
    private TextInputEditText etName;
    private TextInputEditText etEmail;
    private TextInputEditText etPassword;
    private TextInputEditText etConfirm;
    private DBHelper db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_register);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar), R.string.register_title);

        db = DBHelper.getInstance(this);

        tilName = findViewById(R.id.til_name);
        tilEmail = findViewById(R.id.til_email);
        tilPassword = findViewById(R.id.til_password);
        tilConfirm = findViewById(R.id.til_confirm);
        etName = findViewById(R.id.et_name);
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        etConfirm = findViewById(R.id.et_confirm);

        findViewById(R.id.btn_register).setOnClickListener(v -> attemptRegister());
    }

    private void attemptRegister() {
        tilName.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
        tilConfirm.setError(null);

        String name = UiUtils.text(etName);
        String email = UiUtils.text(etEmail);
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

        if (db.emailExists(email)) {
            tilEmail.setError(getString(R.string.error_email_taken));
            return;
        }

        if (db.registerUser(name, email, password)) {
            Toast.makeText(this, R.string.register_success, Toast.LENGTH_SHORT).show();
            finish(); // back to Login
        }
    }
}
