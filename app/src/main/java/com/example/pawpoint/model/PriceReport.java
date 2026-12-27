package com.example.pawpoint.model;

/** One user-reported shop price (Stage 8). Weight is always in kilograms. */
public class PriceReport {

    private String id = "";
    private String ownerUid = "";
    private String item = "";
    private String brand = "";
    private double weightKg;
    private double price;
    private String shop = "";
    private String city = "";
    private long reportedAt;
    private long createdAt;
    private long updatedAt;

    public PriceReport() {
    }

    public String getId() {
        return id == null ? "" : id;
    }

    public void setId(String id) {
        this.id = id == null ? "" : id;
    }

    public String getOwnerUid() {
        return ownerUid == null ? "" : ownerUid;
    }

    public void setOwnerUid(String ownerUid) {
        this.ownerUid = ownerUid == null ? "" : ownerUid;
    }

    public boolean isOwnedBy(String uid) {
        return uid != null && !uid.isEmpty() && getOwnerUid().equals(uid);
    }

    public String getItem() {
        return item == null ? "" : item;
    }

    public void setItem(String item) {
        this.item = item == null ? "" : item;
    }

    public String getBrand() {
        return brand == null ? "" : brand;
    }

    public void setBrand(String brand) {
        this.brand = brand == null ? "" : brand;
    }

    public double getWeightKg() {
        return weightKg;
    }

    public void setWeightKg(double weightKg) {
        this.weightKg = weightKg;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public String getShop() {
        return shop == null ? "" : shop;
    }

    public void setShop(String shop) {
        this.shop = shop == null ? "" : shop;
    }

    public String getCity() {
        return city == null ? "" : city;
    }

    public void setCity(String city) {
        this.city = city == null ? "" : city;
    }

    public long getReportedAt() {
        return reportedAt;
    }

    public void setReportedAt(long reportedAt) {
        this.reportedAt = reportedAt;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }
}
