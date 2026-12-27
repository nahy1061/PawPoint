package com.example.pawpoint.model;

/** One text comment on a community post (Stage 8). */
public class Comment {

    private String id = "";
    private String authorUid = "";
    private String username = "";
    private String text = "";
    private long createdAt;

    public Comment() {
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

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }
}
