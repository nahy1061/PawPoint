package com.example.pawpoint.model;

/** One vaccine or deworming reminder for a pet (Stage 6). */
public class Reminder {

    private long id;
    private String cloudId;
    private long petId;
    private String title = "";
    private long dueDate;
    private String repeatDays = "";
    private boolean done;
    private String ownerUid = "";
    private long updatedAt;

    public Reminder() {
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

    public long getPetId() {
        return petId;
    }

    public void setPetId(long petId) {
        this.petId = petId;
    }

    public String getTitle() {
        return title == null ? "" : title;
    }

    public void setTitle(String title) {
        this.title = title == null ? "" : title;
    }

    public long getDueDate() {
        return dueDate;
    }

    public void setDueDate(long dueDate) {
        this.dueDate = dueDate;
    }

    /** Empty for a one-time reminder, otherwise a number of days ("30"). */
    public String getRepeatDays() {
        return repeatDays == null ? "" : repeatDays;
    }

    public void setRepeatDays(String repeatDays) {
        this.repeatDays = repeatDays == null ? "" : repeatDays;
    }

    public boolean isDone() {
        return done;
    }

    public void setDone(boolean done) {
        this.done = done;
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
}
