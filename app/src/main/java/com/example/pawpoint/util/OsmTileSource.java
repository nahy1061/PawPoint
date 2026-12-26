package com.example.pawpoint.util;

import org.osmdroid.tileprovider.tilesource.TileSourcePolicy;
import org.osmdroid.tileprovider.tilesource.XYTileSource;

/**
 * Stage 4: OpenStreetMap's standard tiles with PawPoint's own User-Agent.
 *
 * osmdroid's built-in MAPNIK source has FLAG_USER_AGENT_NORMALIZED, so it ignores the
 * User-Agent we configure and sends "com.example.pawpoint/<version>" instead. OSM's tile
 * servers block that generic package id with a 403 "Access blocked" tile.
 *
 * This source uses the same official tile URL and the same usage limits (2 downloads at once,
 * no bulk/no preventive downloads), but leaves out NORMALIZED so osmdroid sends the meaningful
 * User-Agent set in PawPointApp. The new name also gives the tiles a fresh cache key, so any
 * blocked tiles kept by the old "Mapnik" source are not reused.
 */
public final class OsmTileSource {

    public static final String NAME = "PawPointMapnik";
    public static final String TILE_URL = "https://tile.openstreetmap.org/";
    public static final String COPYRIGHT = "\u00A9 OpenStreetMap contributors";

    private static final XYTileSource INSTANCE = new XYTileSource(
            NAME,
            0,
            19,
            256,
            ".png",
            new String[]{TILE_URL},
            COPYRIGHT,
            new TileSourcePolicy(2,
                    TileSourcePolicy.FLAG_NO_BULK
                            | TileSourcePolicy.FLAG_NO_PREVENTIVE
                            | TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL
            )
    );

    private OsmTileSource() {
    }

    public static XYTileSource get() {
        return INSTANCE;
    }
}
