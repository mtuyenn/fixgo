package com.fixgo.model.dto;

public class CandidateDTO {
    private Long technicianId;
    private int totalStars;
    private int reviewCount;
    private int ordersToday;
    private int ordersLast7Days;
    private double distance;
    private double score;

    public CandidateDTO() {
    }

    public Long getTechnicianId() {
        return technicianId;
    }

    public void setTechnicianId(Long technicianId) {
        this.technicianId = technicianId;
    }

    public int getTotalStars() {
        return totalStars;
    }

    public void setTotalStars(int totalStars) {
        this.totalStars = totalStars;
    }

    public int getReviewCount() {
        return reviewCount;
    }

    public void setReviewCount(int reviewCount) {
        this.reviewCount = reviewCount;
    }

    public int getOrdersToday() {
        return ordersToday;
    }

    public void setOrdersToday(int ordersToday) {
        this.ordersToday = ordersToday;
    }

    public int getOrdersLast7Days() {
        return ordersLast7Days;
    }

    public void setOrdersLast7Days(int ordersLast7Days) {
        this.ordersLast7Days = ordersLast7Days;
    }

    public double getDistance() {
        return distance;
    }

    public void setDistance(double distance) {
        this.distance = distance;
    }

    public double getScore() {
        return score;
    }

    public void setScore(double score) {
        this.score = score;
    }
}
