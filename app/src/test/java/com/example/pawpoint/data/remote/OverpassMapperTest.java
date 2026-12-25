package com.example.pawpoint.data.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.pawpoint.data.Place;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Unit tests for turning Overpass JSON elements into Place rows. No network is used. */
public class OverpassMapperTest {

    private static OverpassElement element(String type, long id, Double lat, Double lon,
                                           Map<String, String> tags) {
        OverpassElement e = new OverpassElement();
        e.type = type;
        e.id = id;
        e.lat = lat;
        e.lon = lon;
        e.tags = tags;
        return e;
    }

    private static Map<String, String> tagMap(String... keyValues) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            map.put(keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    private static OverpassResponse response(OverpassElement... elements) {
        OverpassResponse r = new OverpassResponse();
        r.elements = new ArrayList<>(Arrays.asList(elements));
        return r;
    }

    @Test
    public void nodeVetMapsRealTagsWithoutInventingRating() {
        Map<String, String> tags = tagMap(
                "amenity", "veterinary",
                "name", "  Test Vet  ",
                "phone", "0300-0000009; 051-111",
                "contact:whatsapp", "+92 300 0000009",
                "addr:housenumber", "12",
                "addr:street", "Murree Road",
                "addr:suburb", "Satellite Town",
                "addr:city", "Rawalpindi",
                "opening_hours", "24/7");

        List<Place> places = OverpassMapper.map(
                response(element("node", 101, 33.6, 73.0, tags)),
                "Rawalpindi", "Near Rawalpindi");

        assertEquals(1, places.size());
        Place p = places.get(0);
        assertEquals("node/101", p.getOsmId());
        assertEquals("Test Vet", p.getName());
        assertEquals(Place.VET, p.getCategory());
        assertEquals("12, Murree Road, Satellite Town, Rawalpindi", p.getAddress());
        assertEquals("0300-0000009", p.getPhone());
        assertEquals("+92 300 0000009", p.getWhatsapp());
        assertTrue(p.isOpen24());
        assertEquals(0.0, p.getRating(), 0.0);
        assertEquals(33.6, p.getLat(), 0.0001);
        assertEquals(73.0, p.getLng(), 0.0001);
        assertEquals(Place.SOURCE_OSM, p.getSource());
        assertEquals("Rawalpindi", p.getCity());
        assertFalse(p.isUserAdded());
        assertFalse(p.isFavourite());
    }

    @Test
    public void wayUsesCenterAndFallbackAddressAndShopCategory() {
        OverpassElement way = element("way", 202, null, null,
                tagMap("shop", "pet", "name", "Pet Store", "contact:mobile", "+92 300 1111111"));
        way.center = new OverpassCenter();
        way.center.lat = 33.7;
        way.center.lon = 73.1;

        List<Place> places = OverpassMapper.map(response(way), "Islamabad", "Near Islamabad");

        assertEquals(1, places.size());
        Place p = places.get(0);
        assertEquals("way/202", p.getOsmId());
        assertEquals(Place.SHOP, p.getCategory());
        assertEquals("Near Islamabad", p.getAddress());
        assertEquals("+92 300 1111111", p.getPhone());
        assertEquals("", p.getWhatsapp());
        assertEquals(33.7, p.getLat(), 0.0001);
        assertEquals(73.1, p.getLng(), 0.0001);
        assertFalse(p.isOpen24());
    }

    @Test
    public void relationShelterUsesCenterAndNormalOpeningHours() {
        OverpassElement relation = element("relation", 303, null, null,
                tagMap("amenity", "animal_shelter", "name", "Test Shelter",
                        "opening_hours", "Mo-Fr 09:00-17:00"));
        relation.center = new OverpassCenter();
        relation.center.lat = 33.8;
        relation.center.lon = 73.2;

        List<Place> places = OverpassMapper.map(response(relation), "Rawalpindi", "Near Rawalpindi");

        assertEquals(1, places.size());
        Place p = places.get(0);
        assertEquals("relation/303", p.getOsmId());
        assertEquals(Place.SHELTER, p.getCategory());
        assertEquals("", p.getPhone());
        assertEquals("Near Rawalpindi", p.getAddress());
        assertFalse(p.isOpen24());
    }

    @Test
    public void invalidOrIncompleteElementsAreSkipped() {
        List<OverpassElement> elements = new ArrayList<>();
        elements.add(null);
        elements.add(element("node", 1, 33.6, 73.0, tagMap("amenity", "veterinary"))); // no name
        elements.add(element("node", 2, 33.6, 73.0, tagMap("name", "No Category")));
        elements.add(element("node", 3, 33.6, 73.0, tagMap("amenity", "school", "name", "School")));
        elements.add(element("node", 0, 33.6, 73.0, tagMap("amenity", "veterinary", "name", "Zero Id")));
        elements.add(element("node", 4, null, null, tagMap("amenity", "veterinary", "name", "No Coords")));
        elements.add(element("node", 5, 0.0, 0.0, tagMap("amenity", "veterinary", "name", "Null Island")));
        elements.add(element("node", 6, 91.0, 73.0, tagMap("amenity", "veterinary", "name", "Bad Lat")));
        elements.add(element("node", 7, 33.6, 181.0, tagMap("amenity", "veterinary", "name", "Bad Lon")));
        elements.add(element("", 8, 33.6, 73.0, tagMap("amenity", "veterinary", "name", "No Type")));
        OverpassElement noTags = element("node", 9, 33.6, 73.0, null);
        elements.add(noTags);

        OverpassResponse r = new OverpassResponse();
        r.elements = elements;
        assertTrue(OverpassMapper.map(r, "Rawalpindi", "Near Rawalpindi").isEmpty());
    }

    @Test
    public void duplicateOsmIdsAreOnlyAddedOnceAndFirstWins() {
        OverpassElement first = element("node", 10, 33.6, 73.0,
                tagMap("amenity", "veterinary", "name", "First"));
        OverpassElement second = element("node", 10, 33.7, 73.1,
                tagMap("amenity", "veterinary", "name", "Second"));

        List<Place> places = OverpassMapper.map(response(first, second), "Rawalpindi", "X");

        assertEquals(1, places.size());
        assertEquals("First", places.get(0).getName());
        assertEquals("node/10", places.get(0).getOsmId());
    }

    @Test
    public void nullResponsesAreSafe() {
        assertTrue(OverpassMapper.map(null, "Rawalpindi", "X").isEmpty());
        OverpassResponse r = new OverpassResponse();
        assertTrue(OverpassMapper.map(r, "Rawalpindi", "X").isEmpty());
    }

    @Test
    public void nullFallbackAddressBecomesEmptyText() {
        OverpassElement way = element("way", 20, null, null,
                tagMap("shop", "pet", "name", "No Address"));
        way.center = new OverpassCenter();
        way.center.lat = 33.7;
        way.center.lon = 73.1;

        List<Place> places = OverpassMapper.map(response(way), "Islamabad", null);

        assertEquals(1, places.size());
        assertEquals("", places.get(0).getAddress());
    }
}
