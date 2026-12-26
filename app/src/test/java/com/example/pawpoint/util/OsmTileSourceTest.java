package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.MapTileIndex;

/**
 * Guards the OSM tile policy: the app must send its own User-Agent instead of osmdroid's
 * normalized package id, and must keep the tile server's concurrency and bulk limits.
 */
public class OsmTileSourceTest {

    @Test
    public void usesOfficialTileUrlAndPawPointCacheName() {
        XYTileSource source = OsmTileSource.get();

        assertEquals("PawPointMapnik", source.name());
        assertEquals("https://tile.openstreetmap.org/", OsmTileSource.TILE_URL);
        assertEquals("https://tile.openstreetmap.org/12/2973/1976.png",
                source.getTileURLString(MapTileIndex.getTileIndex(12, 2973, 1976)));
    }

    @Test
    public void sendsConfiguredMeaningfulUserAgentInsteadOfNormalizedPackageId() {
        TileSourcePolicy policy = OsmTileSource.get().getTileSourcePolicy();

        assertFalse(policy.normalizesUserAgent());
        assertTrue(policy.acceptsUserAgent(OverpassQuery.USER_AGENT));
        assertFalse(policy.acceptsUserAgent("osmdroid"));
        assertFalse(policy.acceptsUserAgent("   "));
    }

    @Test
    public void keepsOsmConcurrencyAndNoBulkLimits() {
        TileSourcePolicy policy = OsmTileSource.get().getTileSourcePolicy();

        assertEquals(2, policy.getMaxConcurrent());
        assertFalse(policy.acceptsBulkDownload());
        assertFalse(policy.acceptsPreventive());
        assertEquals(0, OsmTileSource.get().getMinimumZoomLevel());
        assertEquals(19, OsmTileSource.get().getMaximumZoomLevel());
    }
}
