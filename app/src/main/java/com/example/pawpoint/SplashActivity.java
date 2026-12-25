package com.example.pawpoint;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.example.pawpoint.util.SessionManager;
import com.example.pawpoint.util.UiUtils;

/** Shows the logo for two seconds, then opens Login (or the dashboard if already logged in). */
public class SplashActivity extends AppCompatActivity {

    private static final long DELAY_MS = 2000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable goNext = () -> {
        boolean loggedIn = new SessionManager(this).isLoggedIn();
        // Explicit intent (A2)
        startActivity(new Intent(this, loggedIn ? MainActivity.class : LoginActivity.class));
        finish();
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_splash);
        UiUtils.applyInsets(findViewById(R.id.root));
    }

    @Override
    protected void onStart() {
        super.onStart();
        handler.postDelayed(goNext, DELAY_MS);
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacks(goNext);
    }
}
