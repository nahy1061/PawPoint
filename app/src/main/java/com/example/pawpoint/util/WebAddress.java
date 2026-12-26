package com.example.pawpoint.util;

import java.net.URI;
import java.net.URISyntaxException;

/** Keeps the WebView to normal web pages only (http or https). Pure Java for unit tests. */
public final class WebAddress {

    private WebAddress() {
    }

    public static boolean isHttpUrl(String raw) {
        if (raw == null) {
            return false;
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return false;
        }
        try {
            URI uri = new URI(text);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null || host.isEmpty()) {
                return false;
            }
            return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
