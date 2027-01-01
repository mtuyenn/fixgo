package com.fixgo.model.dto;

import com.fixgo.model.entity.order.ServiceOrder;

import java.math.BigDecimal;

// Tập hợp thông tin một lời mời đơn để hiển thị trên trang offers.jsp.
public class OfferDTO {
    private ServiceOrder order;
    private long remainingSeconds;
    private BigDecimal laborCost;
    private int repairMinutes;
    private String area;
    private String appointmentText;

    public OfferDTO() {
    }

    public OfferDTO(ServiceOrder order, long remainingSeconds, BigDecimal laborCost,
                    int repairMinutes, String area, String appointmentText) {
        this.order = order;
        this.remainingSeconds = remainingSeconds;
        this.laborCost = laborCost;
        this.repairMinutes = repairMinutes;
        this.area = area;
        this.appointmentText = appointmentText;
    }

    public ServiceOrder getOrder() {
        return order;
    }

    public void setOrder(ServiceOrder order) {
        this.order = order;
    }

    public long getRemainingSeconds() {
        return remainingSeconds;
    }

    public void setRemainingSeconds(long remainingSeconds) {
        this.remainingSeconds = remainingSeconds;
    }

    public BigDecimal getLaborCost() {
        return laborCost;
    }

    public void setLaborCost(BigDecimal laborCost) {
        this.laborCost = laborCost;
    }

    public int getRepairMinutes() {
        return repairMinutes;
    }

    public void setRepairMinutes(int repairMinutes) {
        this.repairMinutes = repairMinutes;
    }

    public String getArea() {
        return area;
    }

    public void setArea(String area) {
        this.area = area;
    }

    public String getAppointmentText() {
        return appointmentText;
    }

    public void setAppointmentText(String appointmentText) {
        this.appointmentText = appointmentText;
    }
}
