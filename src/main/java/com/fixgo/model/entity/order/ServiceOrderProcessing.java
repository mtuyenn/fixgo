package com.fixgo.model.entity.order;

import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "service_order_processings")
public class ServiceOrderProcessing {
    @Id
    @Column(name = "service_order_id")
    private Long serviceOrderId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "service_order_id")
    private ServiceOrder serviceOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "technician_id")
    private Technician technician;

    @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "quotation_id", unique = true)
    private Quotation quotation;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_status", nullable = false)
    private OrderProcessingStatus processingStatus = OrderProcessingStatus.PENDING_ACCEPTANCE;

    // hạn chót có thợ nhận đơn, quá hạn mà chưa ai nhận thì hủy đơn
    @Column(name = "acceptance_deadline")
    private LocalDateTime acceptanceDeadline;

    public ServiceOrderProcessing() {
    }

    public ServiceOrderProcessing(ServiceOrder serviceOrder) {
        setServiceOrder(serviceOrder);
    }

    public ServiceOrderProcessing(ServiceOrder serviceOrder, Technician technician,
                                  Quotation quotation, OrderProcessingStatus processingStatus) {
        setProcessingStatus(processingStatus);
        this.technician = technician;
        this.quotation = quotation;
        setServiceOrder(serviceOrder);
    }

    public Long getServiceOrderId() {
        return serviceOrderId;
    }

    public void setServiceOrderId(Long serviceOrderId) {
        this.serviceOrderId = serviceOrderId;
    }

    public ServiceOrder getServiceOrder() {
        return serviceOrder;
    }

    public void setServiceOrder(ServiceOrder serviceOrder) {
        if (serviceOrder == null) {
            throw new IllegalArgumentException("Don dich vu khong duoc null");
        }
        if (this.serviceOrder != null && this.serviceOrder != serviceOrder) {
            throw new IllegalStateException("Phan xu ly da thuoc don khac");
        }
        if (serviceOrder.getProcessing() != null && serviceOrder.getProcessing() != this) {
            throw new IllegalStateException("Don da co phan xu ly");
        }
        this.serviceOrder = serviceOrder;
        if (serviceOrder.getProcessing() != this) {
            serviceOrder.setProcessing(this);
        }
    }

    public Technician getTechnician() {
        return technician;
    }

    public void setTechnician(Technician technician) {
        this.technician = technician;
    }

    public Quotation getQuotation() {
        return quotation;
    }

    public void setQuotation(Quotation quotation) {
        this.quotation = quotation;
    }

    public OrderProcessingStatus getProcessingStatus() {
        return processingStatus;
    }

    public void setProcessingStatus(OrderProcessingStatus processingStatus) {
        if (processingStatus == null) {
            throw new IllegalArgumentException("Trang thai xu ly khong duoc null");
        }
        this.processingStatus = processingStatus;
    }

    public LocalDateTime getAcceptanceDeadline() {
        return acceptanceDeadline;
    }

    public void setAcceptanceDeadline(LocalDateTime acceptanceDeadline) {
        this.acceptanceDeadline = acceptanceDeadline;
    }
}
