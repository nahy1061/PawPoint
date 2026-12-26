package com.example.pawpoint.model;

import java.util.Locale;

/** One pet profile owned by the signed-in user (Stage 6). */
public class Pet {

    public static final String TYPE_DOG = "Dog";
    public static final String TYPE_CAT = "Cat";
    public static final String TYPE_BIRD = "Bird";
    public static final String TYPE_RABBIT = "Rabbit";
    public static final String TYPE_OTHER = "Other";

    private long id;
    private String cloudId;
    private String name = "";
    private String type = TYPE_DOG;
    private String breed = "";
    private String birthDate = "";
    private String photoUri = "";
    private String ownerUid = "";
    private long updatedAt;

    public Pet() {
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getCloudId() {
        return cloudId;
    }

    public void setCloudId(String cloudId) {
        this.cloudId = cloudId;
    }

    public String getName() {
        return name == null ? "" : name;
    }

    public void setName(String name) {
        this.name = name == null ? "" : name;
    }

    public String getType() {
        return type == null ? TYPE_OTHER : type;
    }

    public void setType(String type) {
        this.type = type == null ? TYPE_OTHER : type;
    }

    public String getBreed() {
        return breed == null ? "" : breed;
    }

    public void setBreed(String breed) {
        this.breed = breed == null ? "" : breed;
    }

    public String getBirthDate() {
        return birthDate == null ? "" : birthDate;
    }

    public void setBirthDate(String birthDate) {
        this.birthDate = birthDate == null ? "" : birthDate;
    }

    /** Local path of the owner's copied photo, or empty when there is none. */
    public String getPhotoUri() {
        return photoUri == null ? "" : photoUri;
    }

    public void setPhotoUri(String photoUri) {
        this.photoUri = photoUri == null ? "" : photoUri;
    }

    public String getOwnerUid() {
        return ownerUid == null ? "" : ownerUid;
    }

    public void setOwnerUid(String ownerUid) {
        this.ownerUid = ownerUid == null ? "" : ownerUid;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }

    /** First letter used when the pet has no dog/cat avatar and no photo. */
    public String getInitial() {
        String trimmed = getName().trim();
        if (trimmed.isEmpty()) {
            return "?";
        }
        return trimmed.substring(0, 1).toUpperCase(Locale.ROOT);
    }
}
