package com.example.pawpoint;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.pawpoint.util.NetworkUtils;
import com.example.pawpoint.util.UiUtils;
import com.example.pawpoint.util.WebAddress;

/**
 * Stage 4: a small in-app browser with a back arrow, progress bar and error/retry state.
 * Used for OpenStreetMap credits now, and ready for animal welfare pages or the owner's
 * own website through WebViewActivity.open(context, url, title).
 */
public class WebViewActivity extends AppCompatActivity {

    public static final String EXTRA_URL = "extra_url";
    public static final String EXTRA_TITLE = "extra_title";

    private WebView webView;
    private ProgressBar progress;
    private View errorState;
    private TextView errorText;
    private String url;

    public static void open(Context context, String url, String title) {
        Intent intent = new Intent(context, WebViewActivity.class);
        intent.putExtra(EXTRA_URL, url == null ? "" : url);
        intent.putExtra(EXTRA_TITLE, title == null ? "" : title);
        if (!(context instanceof Activity)) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_webview);
        UiUtils.applyInsets(findViewById(R.id.root));

        Toolbar toolbar = findViewById(R.id.toolbar);
        UiUtils.setupBackToolbar(this, toolbar, R.string.title_web);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        if (title != null && !title.trim().isEmpty()) {
            setTitle(title.trim());
        }
        toolbar.setNavigationOnClickListener(v -> goBack());

        webView = findViewById(R.id.web_view);
        progress = findViewById(R.id.web_progress);
        errorState = findViewById(R.id.web_error_state);
        errorText = findViewById(R.id.tv_web_error);
        url = getIntent().getStringExtra(EXTRA_URL);

        setupWebView();
        findViewById(R.id.btn_web_retry).setOnClickListener(v -> loadPage());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goBack();
            }
        });

        boolean restored = false;
        if (savedInstanceState != null) {
            restored = webView.restoreState(savedInstanceState) != null;
        }
        if (restored) {
            showContent();
        } else {
            loadPage();
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        WebSettings settings = webView.getSettings();
        // Some welfare pages use JavaScript for menus. The WebView has no JavaScript bridge
        // and cannot open local files, so web content stays inside normal browser sandboxing.
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);

        webView.setBackgroundColor(getColor(R.color.pp_background));
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (progress == null) {
                    return;
                }
                if (newProgress >= 100) {
                    progress.setVisibility(View.GONE);
                } else {
                    progress.setVisibility(View.VISIBLE);
                    progress.setProgress(newProgress);
                }
            }
        });
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return openOutsideOrBlock(request == null ? null : request.getUrl());
            }

            @Override
            public void onPageStarted(WebView view, String pageUrl, android.graphics.Bitmap favicon) {
                progress.setVisibility(View.VISIBLE);
                progress.setProgress(0);
            }

            @Override
            public void onPageFinished(WebView view, String pageUrl) {
                progress.setVisibility(View.GONE);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    showError();
                }
            }
        });
    }

    private void loadPage() {
        if (!WebAddress.isHttpUrl(url)) {
            showBadUrl();
            return;
        }
        showLoading();
        webView.loadUrl(url.trim());
    }

    private void showLoading() {
        webView.setVisibility(View.VISIBLE);
        errorState.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        progress.setProgress(0);
    }

    private void showContent() {
        webView.setVisibility(View.VISIBLE);
        errorState.setVisibility(View.GONE);
        progress.setVisibility(View.GONE);
    }

    private void showError() {
        progress.setVisibility(View.GONE);
        errorText.setText(NetworkUtils.isOnline(this)
                ? R.string.web_error_generic : R.string.web_error_offline);
        webView.setVisibility(View.GONE);
        errorState.setVisibility(View.VISIBLE);
    }

    private void showBadUrl() {
        progress.setVisibility(View.GONE);
        errorText.setText(R.string.web_error_bad_url);
        webView.setVisibility(View.GONE);
        errorState.setVisibility(View.VISIBLE);
    }

    /** http/https stays in this WebView; phone/mail/map links open their own app. */
    private boolean openOutsideOrBlock(Uri uri) {
        if (uri == null) {
            return true;
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if ("http".equals(scheme) || "https".equals(scheme)) {
            return false;
        }
        if ("tel".equals(scheme) || "mailto".equals(scheme) || "geo".equals(scheme)) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, uri));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, R.string.no_app_found, Toast.LENGTH_SHORT).show();
            }
        }
        return true;
    }

    private void goBack() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.onResume();
        }
    }

    @Override
    protected void onPause() {
        if (webView != null) {
            webView.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.loadUrl("about:blank");
            webView.stopLoading();
            if (webView.getParent() instanceof android.view.ViewGroup) {
                ((android.view.ViewGroup) webView.getParent()).removeView(webView);
            }
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
