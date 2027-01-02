package com.fixgo.model.dto;

import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrder;

import java.math.BigDecimal;
import java.util.List;

public class CustomerOrderDetailDTO {
    private final long orderId;
    private final String orderCode;
    private final String address;
    private final String bookingTime;
    private final String appointment;
    private final String statusLabel;
    private final boolean pendingAcceptance;
    private final boolean canCancel;
    private final String technicianName;
    private final String technicianPhone;
    private final List<ServiceLine> services;
    private final BigDecimal laborCost;
    private final ServiceOrder order;
    private final Quotation quotation;
    private final Invoice invoice;
    private final BigDecimal materialCost;
    private final BigDecimal totalAmount;
    private final boolean codWaiting;

    public static class ServiceLine {
        private final String serviceName;
        private final int quantity;
        private final BigDecimal unitPrice;

        public ServiceLine(String serviceName, int quantity, BigDecimal unitPrice) {
            this.serviceName = serviceName;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
        }

        public String getServiceName() {
            return serviceName;
        }

        public int getQuantity() {
            return quantity;
        }

        public BigDecimal getUnitPrice() {
            return unitPrice;
        }
    }

    public CustomerOrderDetailDTO(long orderId, String orderCode, String address, String bookingTime,
                                  String appointment, String statusLabel, boolean pendingAcceptance,
                                  boolean canCancel, String technicianName, String technicianPhone,
                                  List<ServiceLine> services, BigDecimal laborCost, ServiceOrder order,
                                  Quotation quotation, Invoice invoice, BigDecimal materialCost,
                                  BigDecimal totalAmount, boolean codWaiting) {
        this.orderId = orderId;
        this.orderCode = orderCode;
        this.address = address;
        this.bookingTime = bookingTime;
        this.appointment = appointment;
        this.statusLabel = statusLabel;
        this.pendingAcceptance = pendingAcceptance;
        this.canCancel = canCancel;
        this.technicianName = technicianName;
        this.technicianPhone = technicianPhone;
        this.services = services;
        this.laborCost = laborCost;
        this.order = order;
        this.quotation = quotation;
        this.invoice = invoice;
        this.materialCost = materialCost;
        this.totalAmount = totalAmount;
        this.codWaiting = codWaiting;
    }

    public long getOrderId() {
        return orderId;
    }

    public String getOrderCode() {
        return orderCode;
    }

    public String getAddress() {
        return address;
    }

    public String getBookingTime() {
        return bookingTime;
    }

    public String getAppointment() {
        return appointment;
    }

    public String getStatusLabel() {
        return statusLabel;
    }

    public boolean isPendingAcceptance() {
        return pendingAcceptance;
    }

    public boolean isCanCancel() {
        return canCancel;
    }

    public String getTechnicianName() {
        return technicianName;
    }

    public String getTechnicianPhone() {
        return technicianPhone;
    }

    public List<ServiceLine> getServices() {
        return services;
    }

    public BigDecimal getLaborCost() {
        return laborCost;
    }

    public ServiceOrder getOrder() {
        return order;
    }

    public Quotation getQuotation() {
        return quotation;
    }

    public Invoice getInvoice() {
        return invoice;
    }

    public BigDecimal getMaterialCost() {
        return materialCost;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public boolean isCodWaiting() {
        return codWaiting;
    }
}
