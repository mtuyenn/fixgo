package com.fixgo.model.entity.order;

import com.fixgo.model.enumeration.WarrantyStatus;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "warranty_requests")
public class WarrantyRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "warranty_id")
    private Long warrantyId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_order_detail_id", nullable = false)
    private ServiceOrderDetail serviceOrderDetail;

    @Column(name = "description")
    private String description;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private WarrantyStatus status = WarrantyStatus.PENDING;

    @Column(name = "resolution_result")
    private String resolutionResult;

    public WarrantyRequest() {
    }

    public WarrantyRequest(ServiceOrderDetail serviceOrderDetail, String description,
                           LocalDateTime createdAt) {
        this.serviceOrderDetail = serviceOrderDetail;
        this.description = description;
        this.createdAt = createdAt;
    }

    public WarrantyRequest(ServiceOrderDetail serviceOrderDetail, String description) {
        this(serviceOrderDetail, description, LocalDateTime.now());
    }

    public Long getWarrantyId() {
        return warrantyId;
    }

    public void setWarrantyId(Long warrantyId) {
        this.warrantyId = warrantyId;
    }

    public ServiceOrderDetail getServiceOrderDetail() {
        return serviceOrderDetail;
    }

    public void setServiceOrderDetail(ServiceOrderDetail serviceOrderDetail) {
        this.serviceOrderDetail = serviceOrderDetail;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public WarrantyStatus getStatus() {
        return status;
    }

    public void setStatus(WarrantyStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Trang thai bao hanh khong duoc null");
        }
        this.status = status;
    }

    public String getResolutionResult() {
        return resolutionResult;
    }

    public void setResolutionResult(String resolutionResult) {
        this.resolutionResult = resolutionResult;
    }
}
