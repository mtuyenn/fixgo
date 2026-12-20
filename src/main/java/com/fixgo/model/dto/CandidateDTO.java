package com.fixgo.model.dto;

import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.entity.order.ServiceOrderProcessing;

import java.util.List;

public class CandidateDTO implements Comparable<CandidateDTO> {
    private Technician technician;
    // các đơn thợ đang giữ
    private List<ServiceOrderProcessing> activeOrders;
    private int totalStars;
    private int reviewCount;
    private int ordersToday;
    private int ordersLast7Days;
    private double distance;
    private double score;

    public CandidateDTO() {
    }

    // điểm cao đứng trước, bằng điểm thì ít đơn hơn đứng trước
    @Override
    public int compareTo(CandidateDTO other) {
        if (score != other.score) {
            return Double.compare(other.score, score);
        }
        if (ordersLast7Days != other.ordersLast7Days) {
            return ordersLast7Days - other.ordersLast7Days;
        }
        return technician.getUserId().compareTo(other.technician.getUserId());
    }

    public Technician getTechnician() {
        return technician;
    }

    public void setTechnician(Technician technician) {
        this.technician = technician;
    }

    public List<ServiceOrderProcessing> getActiveOrders() {
        return activeOrders;
    }

    public void setActiveOrders(List<ServiceOrderProcessing> activeOrders) {
        this.activeOrders = activeOrders;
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
