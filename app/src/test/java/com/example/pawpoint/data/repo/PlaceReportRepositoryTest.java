package com.example.pawpoint.data.repo;

import static org.junit.Assert.assertEquals;

import com.example.pawpoint.data.Place;

import org.junit.Test;

/** Unit tests for stable report document ids (no Firebase or network is used). */
public class PlaceReportRepositoryTest {

    @Test
    public void samplePlaceKeyUsesLocalId() {
        Place p = new Place();
        p.setId(7);
        p.setSource(Place.SOURCE_SAMPLE);

        assertEquals("sample_7", PlaceReportRepository.placeKey(p));
        assertEquals("uidA_sample_7", PlaceReportRepository.reportId("uidA", p));
    }

    @Test
    public void osmPlaceKeyIsSafeForADocumentId() {
        Place p = new Place();
        p.setOsmId("node/123");
        p.setSource(Place.SOURCE_OSM);

        assertEquals("osm_node_123", PlaceReportRepository.placeKey(p));
    }

    @Test
    public void cloudPlaceKeyWinsOverOsmId() {
        Place p = new Place();
        p.setCloudId("abc123");
        p.setOsmId("node/123");

        assertEquals("place_abc123", PlaceReportRepository.placeKey(p));
        assertEquals("uidA_place_abc123", PlaceReportRepository.reportId("uidA", p));
    }

    @Test
    public void oddCharactersInKeysAreReplaced() {
        Place p = new Place();
        p.setCloudId("a/b c");

        assertEquals("place_a_b_c", PlaceReportRepository.placeKey(p));
    }
}
