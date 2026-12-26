package com.example.pawpoint.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Unit tests for the WebView address guard: only normal http/https pages are allowed. */
public class WebAddressTest {

    @Test
    public void acceptsHttpAndHttpsAddresses() {
        assertTrue(WebAddress.isHttpUrl("https://www.openstreetmap.org/copyright"));
        assertTrue(WebAddress.isHttpUrl("http://example.com"));
        assertTrue(WebAddress.isHttpUrl("  https://example.com/path?q=1#part  "));
        assertTrue(WebAddress.isHttpUrl("HTTPS://Example.com:8443/page"));
    }

    @Test
    public void rejectsLocalAndScriptSchemes() {
        assertFalse(WebAddress.isHttpUrl("file:///android_asset/help.html"));
        assertFalse(WebAddress.isHttpUrl("content://com.example.pawpoint/secret"));
        assertFalse(WebAddress.isHttpUrl("javascript:alert(1)"));
        assertFalse(WebAddress.isHttpUrl("data:text/html,hi"));
        assertFalse(WebAddress.isHttpUrl("tel:0511234567"));
        assertFalse(WebAddress.isHttpUrl("mailto:help@example.com"));
        assertFalse(WebAddress.isHttpUrl("ftp://example.com/file"));
        assertFalse(WebAddress.isHttpUrl("intent://example.com"));
    }

    @Test
    public void rejectsMissingHostBadTextAndEmptyValues() {
        assertFalse(WebAddress.isHttpUrl(null));
        assertFalse(WebAddress.isHttpUrl(""));
        assertFalse(WebAddress.isHttpUrl("   "));
        assertFalse(WebAddress.isHttpUrl("example.com"));
        assertFalse(WebAddress.isHttpUrl("https://"));
        assertFalse(WebAddress.isHttpUrl("https:///path"));
        assertFalse(WebAddress.isHttpUrl("http://exa mple.com"));
        assertFalse(WebAddress.isHttpUrl("https://example.com/\nnext"));
    }
}
