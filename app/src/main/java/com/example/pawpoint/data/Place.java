package com.example.pawpoint.data;

/**
 * One place in the PawPoint directory (vet, pet shop or shelter).
 * Stage 1: basic details. Stage 2: sync fields. Stage 3: coordinates, WhatsApp,
 * source = osm, OpenStreetMap id and the city the OSM row was cached for.
 */
public class Place {

    public static final String VET = "Vet";
    public static final String SHOP = "Shop";
    public static final String SHELTER = "Shelter";

    /** Where a row came from: local sample, a signed-in user, or the Overpass API. */
    public static final String SOURCE_SAMPLE = "sample";
    public static final String SOURCE_USER = "user";
    public static final String SOURCE_OSM = "osm";

    /** Order matches the category spinner and the category_labels string array. */
    public static final String[] CATEGORIES = {VET, SHOP, SHELTER};

    private long id;
    private String name;
    private String category;
    private String address;
    private String phone;
    private String whatsapp;
    private double lat;
    private double lng;
    private double rating;
    private boolean open24;
    private boolean favourite;
    private boolean userAdded;

    // Sync fields: every syncable row has a cloud id, updatedAt and owner uid.
    private String cloudId;
    private long updatedAt;
    private String ownerUid;
    private String source = SOURCE_SAMPLE;

    // OpenStreetMap cache fields.
    private String osmId;
    private String city;

    public Place() {
    }

    public Place(long id, String name, String category, String address, String phone,
                 String whatsapp, double lat, double lng, boolean open24, double rating,
                 boolean favourite, boolean userAdded, String cloudId, long updatedAt,
                 String ownerUid, String source, String osmId, String city) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.address = address;
        this.phone = phone;
        this.whatsapp = whatsapp;
        this.lat = lat;
        this.lng = lng;
        this.open24 = open24;
        this.rating = rating;
        this.favourite = favourite;
        this.userAdded = userAdded;
        this.cloudId = cloudId;
        this.updatedAt = updatedAt;
        this.ownerUid = ownerUid;
        this.source = source == null ? SOURCE_SAMPLE : source;
        this.osmId = osmId;
        this.city = city;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getWhatsapp() { return whatsapp; }
    public void setWhatsapp(String whatsapp) { this.whatsapp = whatsapp; }

    public double getLat() { return lat; }
    public void setLat(double lat) { this.lat = lat; }

    public double getLng() { return lng; }
    public void setLng(double lng) { this.lng = lng; }

    public boolean isOpen24() { return open24; }
    public void setOpen24(boolean open24) { this.open24 = open24; }

    public double getRating() { return rating; }
    public void setRating(double rating) { this.rating = rating; }

    public boolean isFavourite() { return favourite; }
    public void setFavourite(boolean favourite) { this.favourite = favourite; }

    public boolean isUserAdded() { return userAdded; }
    public void setUserAdded(boolean userAdded) { this.userAdded = userAdded; }

    public String getCloudId() { return cloudId; }
    public void setCloudId(String cloudId) { this.cloudId = cloudId; }

    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }

    public String getOwnerUid() { return ownerUid; }
    public void setOwnerUid(String ownerUid) { this.ownerUid = ownerUid; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public String getOsmId() { return osmId; }
    public void setOsmId(String osmId) { this.osmId = osmId; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    /** True only when this row was added in the app by the given signed-in user. */
    public boolean isOwnedBy(String uid) {
        return SOURCE_USER.equals(source) && uid != null && !uid.isEmpty()
                && uid.equals(ownerUid);
    }

    /** Sample rows have no real coordinates, so distance is only shown when set. */
    public boolean hasCoordinates() {
        return lat != 0 || lng != 0;
    }

    public static int categoryIndex(String category) {
        for (int i = 0; i < CATEGORIES.length; i++) {
            if (CATEGORIES[i].equals(category)) {
                return i;
            }
        }
        return 0;
    }
}
