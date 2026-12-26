package com.example.pawpoint;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.pawpoint.util.UiUtils;

/** About screen: what PawPoint does and the vet disclaimer. */
public class AboutActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_about);
        UiUtils.applyInsets(findViewById(R.id.root));
        UiUtils.setupBackToolbar(this, (Toolbar) findViewById(R.id.toolbar), R.string.title_about);
        findViewById(R.id.card_about_osm).setOnClickListener(v -> WebViewActivity.open(
                this, getString(R.string.osm_copyright_url), getString(R.string.web_title_osm)));
    }
}
