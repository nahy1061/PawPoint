package com.example.pawpoint.model;

/** One spending entry for a pet, in Pakistani rupees (Stage 6). */
public class Expense {

    private long id;
    private String cloudId;
    private long petId;
    private String label = "";
    private double amount;
    private long date;
    private String ownerUid = "";
    private long updatedAt;

    public Expense() {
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

    public String getLabel() {
        return label == null ? "" : label;
    }

    public void setLabel(String label) {
        this.label = label == null ? "" : label;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public long getDate() {
        return date;
    }

    public void setDate(long date) {
        this.date = date;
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
