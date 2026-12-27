package com.example.pawpoint.model;

/** One text-only community post (Stage 8). Counters are maintained by transactions. */
public class Post {

    private String id = "";
    private String authorUid = "";
    private String username = "";
    private String text = "";
    private String category = "";
    private String petType = "";
    private String city = "";
    private int likeCount;
    private int reportCount;
    private boolean hidden;
    private boolean vetVerified;
    private long createdAt;

    public Post() {
    }

    public String getId() {
        return id == null ? "" : id;
    }

    public void setId(String id) {
        this.id = id == null ? "" : id;
    }

    public String getAuthorUid() {
        return authorUid == null ? "" : authorUid;
    }

    public void setAuthorUid(String authorUid) {
        this.authorUid = authorUid == null ? "" : authorUid;
    }

    public boolean isOwnedBy(String uid) {
        return uid != null && !uid.isEmpty() && getAuthorUid().equals(uid);
    }

    public String getUsername() {
        return username == null ? "" : username;
    }

    public void setUsername(String username) {
        this.username = username == null ? "" : username;
    }

    public String getText() {
        return text == null ? "" : text;
    }

    public void setText(String text) {
        this.text = text == null ? "" : text;
    }

    public String getCategory() {
        return category == null ? "" : category;
    }

    public void setCategory(String category) {
        this.category = category == null ? "" : category;
    }

    public String getPetType() {
        return petType == null ? "" : petType;
    }

    public void setPetType(String petType) {
        this.petType = petType == null ? "" : petType;
    }

    public String getCity() {
        return city == null ? "" : city;
    }

    public void setCity(String city) {
        this.city = city == null ? "" : city;
    }

    public int getLikeCount() {
        return likeCount;
    }

    public void setLikeCount(int likeCount) {
        this.likeCount = Math.max(0, likeCount);
    }

    public int getReportCount() {
        return reportCount;
    }

    public void setReportCount(int reportCount) {
        this.reportCount = Math.max(0, reportCount);
    }

    public boolean isHidden() {
        return hidden;
    }

    public void setHidden(boolean hidden) {
        this.hidden = hidden;
    }

    public boolean isVetVerified() {
        return vetVerified;
    }

    public void setVetVerified(boolean vetVerified) {
        this.vetVerified = vetVerified;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }
}
