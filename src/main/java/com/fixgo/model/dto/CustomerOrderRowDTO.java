package com.fixgo.model.dto;

public class CustomerOrderRowDTO {
    private final long orderId;
    private final String code;
    private final String services;
    private final String date;
    private final String dateIso;
    private final String status;

    public CustomerOrderRowDTO(long orderId, String code, String services,
                               String date, String dateIso, String status) {
        this.orderId = orderId;
        this.code = code;
        this.services = services;
        this.date = date;
        this.dateIso = dateIso;
        this.status = status;
    }

    public long getOrderId() {
        return orderId;
    }

    public String getCode() {
        return code;
    }

    public String getServices() {
        return services;
    }

    public String getDate() {
        return date;
    }

    public String getDateIso() {
        return dateIso;
    }

    public String getStatus() {
        return status;
    }
}
