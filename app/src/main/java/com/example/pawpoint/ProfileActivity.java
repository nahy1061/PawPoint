package com.example.pawpoint;

import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.UiUtils;

import java.util.Locale;

public class ProfileActivity extends AppCompatActivity {

    private TextView tvFavourites;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_profile);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar), R.string.profile_title);

        SessionManager session = new SessionManager(this);
        String name = session.getName();

        ((TextView) findViewById(R.id.tv_avatar)).setText(
                name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.getDefault()));
        ((TextView) findViewById(R.id.tv_name)).setText(name);
        ((TextView) findViewById(R.id.tv_email)).setText(session.getEmail());
        tvFavourites = findViewById(R.id.tv_favourites_count);

        findViewById(R.id.btn_logout).setOnClickListener(v -> UiUtils.confirmLogout(this));
    }

    @Override
    protected void onResume() {
        super.onResume();
        tvFavourites.setText(getString(R.string.profile_favourites,
                DBHelper.getInstance(this).countFavourites()));
    }
}
