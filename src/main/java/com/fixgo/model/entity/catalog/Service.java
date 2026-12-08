package com.fixgo.model.entity.catalog;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "services")
public class Service {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "service_id")
    private Long serviceId;

    @Column(name = "service_name", nullable = false)
    private String serviceName;

    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;

    // thời lượng ước tính
    @Column(name = "estimated_duration")
    private int estimatedDuration;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private ServiceCategory serviceCategory;

    public Service() {
    }

    public Service(String serviceName, BigDecimal unitPrice,
                   int estimatedDuration, ServiceCategory serviceCategory) {
        this.serviceName = serviceName;
        setUnitPrice(unitPrice);
        setEstimatedDuration(estimatedDuration);
        setServiceCategory(serviceCategory);
    }

    public Long getServiceId() {
        return serviceId;
    }

    public void setServiceId(Long serviceId) {
        this.serviceId = serviceId;
    }

    public String getServiceName() {
        return serviceName;
    }

    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        if (unitPrice == null || unitPrice.signum() < 0) {
            throw new IllegalArgumentException("Don gia khong duoc null hoac am");
        }
        this.unitPrice = unitPrice;
    }

    public int getEstimatedDuration() {
        return estimatedDuration;
    }

    public void setEstimatedDuration(int estimatedDuration) {
        if (estimatedDuration <= 0) {
            throw new IllegalArgumentException("Thoi luong phai lon hon 0");
        }
        this.estimatedDuration = estimatedDuration;
    }

    public ServiceCategory getServiceCategory() {
        return serviceCategory;
    }

    public void setServiceCategory(ServiceCategory serviceCategory) {
        if (serviceCategory == null) {
            throw new IllegalArgumentException("Nhom dich vu khong duoc null");
        }
        if (this.serviceCategory == serviceCategory) {
            return;
        }
        if (this.serviceCategory != null) {
            this.serviceCategory.getServices().remove(this);
        }
        this.serviceCategory = serviceCategory;
        if (!serviceCategory.getServices().contains(this)) {
            serviceCategory.getServices().add(this);
        }
    }

    @PrePersist
    @PreUpdate
    private void validate() {
        setUnitPrice(unitPrice);
        setEstimatedDuration(estimatedDuration);
    }
}
