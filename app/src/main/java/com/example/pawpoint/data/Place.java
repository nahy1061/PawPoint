package com.example.pawpoint.data;

/** A place in the PawPoint directory (vet, pet shop or shelter). */
public class Place {

    public static final String VET = "Vet";
    public static final String SHOP = "Shop";
    public static final String SHELTER = "Shelter";

    /** Where a row came from. Sample rows stay on the phone; user rows sync to Firestore. */
    public static final String SOURCE_SAMPLE = "sample";
    public static final String SOURCE_USER = "user";

    /** Order matches the category spinner and the category_labels string array. */
    public static final String[] CATEGORIES = {VET, SHOP, SHELTER};

    private long id;
    private String name;
    private String category;
    private String address;
    private String phone;
    private boolean open24;
    private double rating;
    private boolean favourite;
    private boolean userAdded;

    // Stage 2 sync fields: every syncable row has a cloud id and updatedAt.
    private String cloudId;
    private long updatedAt;
    private String ownerUid;
    private String source = SOURCE_SAMPLE;

    public Place() {
    }

    public Place(long id, String name, String category, String address, String phone,
                 boolean open24, double rating, boolean favourite, boolean userAdded) {
        this(id, name, category, address, phone, open24, rating, favourite, userAdded,
                null, 0, null, userAdded ? SOURCE_USER : SOURCE_SAMPLE);
    }

    public Place(long id, String name, String category, String address, String phone,
                 boolean open24, double rating, boolean favourite, boolean userAdded,
                 String cloudId, long updatedAt, String ownerUid, String source) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.address = address;
        this.phone = phone;
        this.open24 = open24;
        this.rating = rating;
        this.favourite = favourite;
        this.userAdded = userAdded;
        this.cloudId = cloudId;
        this.updatedAt = updatedAt;
        this.ownerUid = ownerUid;
        this.source = source == null ? SOURCE_SAMPLE : source;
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

    public static int categoryIndex(String category) {
        for (int i = 0; i < CATEGORIES.length; i++) {
            if (CATEGORIES[i].equals(category)) {
                return i;
            }
        }
        return 0;
    }
}
