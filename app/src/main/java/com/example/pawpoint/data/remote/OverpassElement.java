package com.example.pawpoint.data.remote;

import java.util.Map;

/** One node, way or relation returned by Overpass (ways/relations use center). */
public class OverpassElement {
    public String type;
    public long id;
    public Double lat;
    public Double lon;
    public OverpassCenter center;
    public Map<String, String> tags;
}
