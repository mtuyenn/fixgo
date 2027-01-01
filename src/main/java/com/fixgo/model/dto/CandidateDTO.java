package com.fixgo.model.dto;

public class CandidateDTO implements Comparable<CandidateDTO> {
    private Long technicianId;
    private int totalStars;
    private int reviewCount;
    private int ordersToday;
    private double distance;
    private double score;

    public CandidateDTO() {
    }

    // Điểm cao hơn đứng trước; nếu bằng điểm thì thợ có mã nhỏ hơn đứng trước.
    @Override
    public int compareTo(CandidateDTO other) {
        int byScore = Double.compare(other.score, this.score);
        if (byScore != 0) {
            return byScore;
        }
        return this.technicianId.compareTo(other.technicianId);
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
