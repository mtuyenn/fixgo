package com.fixgo.model.entity.order;

import com.fixgo.model.entity.catalog.Service;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "service_order_details")
public class ServiceOrderDetail {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "detail_id")
    private Long detailId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_order_id", nullable = false)
    private ServiceOrder serviceOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id", nullable = false)
    private Service service;

    @Column(name = "unit_price_at_booking", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPriceAtBooking;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    public ServiceOrderDetail() {
    }

    public ServiceOrderDetail(ServiceOrder serviceOrder, Service service,
                              BigDecimal unitPriceAtBooking, int quantity) {
        this.service = service;
        setUnitPriceAtBooking(unitPriceAtBooking);
        setQuantity(quantity);
        if (serviceOrder == null) {
            throw new IllegalArgumentException("Don dich vu khong duoc null");
        }
        setServiceOrder(serviceOrder);
    }

    public Long getDetailId() {
        return detailId;
    }

    public void setDetailId(Long detailId) {
        this.detailId = detailId;
    }

    public ServiceOrder getServiceOrder() {
        return serviceOrder;
    }

    public void setServiceOrder(ServiceOrder serviceOrder) {
        if (this.serviceOrder == serviceOrder) {
            return;
        }
        if (this.serviceOrder != null && serviceOrder != null) {
            throw new IllegalStateException("Chi tiet da thuoc don khac");
        }
        if (this.serviceOrder != null) {
            this.serviceOrder.getServiceDetails().remove(this);
        }
        this.serviceOrder = serviceOrder;
        if (serviceOrder != null && !serviceOrder.getServiceDetails().contains(this)) {
            serviceOrder.getServiceDetails().add(this);
        }
    }

    public Service getService() {
        return service;
    }

    public void setService(Service service) {
        this.service = service;
    }

    public BigDecimal getUnitPriceAtBooking() {
        return unitPriceAtBooking;
    }

    public void setUnitPriceAtBooking(BigDecimal unitPriceAtBooking) {
        if (unitPriceAtBooking == null || unitPriceAtBooking.signum() < 0) {
            throw new IllegalArgumentException("Don gia luc dat khong duoc null hoac am");
        }
        this.unitPriceAtBooking = unitPriceAtBooking;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("So luong phai lon hon 0");
        }
        this.quantity = quantity;
    }

    @PrePersist
    @PreUpdate
    private void validate() {
        setUnitPriceAtBooking(unitPriceAtBooking);
        setQuantity(quantity);
    }
}
