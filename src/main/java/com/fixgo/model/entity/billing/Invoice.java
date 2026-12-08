package com.fixgo.model.entity.billing;

import com.fixgo.model.entity.order.ServiceOrder;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "invoices")
public class Invoice {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "invoice_id")
    private Long invoiceId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_order_id", nullable = false, unique = true)
    private ServiceOrder serviceOrder;

    @Column(name = "labor_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal laborCost = BigDecimal.ZERO;

    @Column(name = "material_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal materialCost = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @OneToOne(cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id", unique = true)
    private OnlinePayment onlinePayment;

    public Invoice() {
    }

    public Invoice(ServiceOrder serviceOrder, BigDecimal laborCost, BigDecimal materialCost) {
        this.serviceOrder = serviceOrder;
        updateCosts(laborCost, materialCost);
    }

    public Long getInvoiceId() {
        return invoiceId;
    }

    public void setInvoiceId(Long invoiceId) {
        this.invoiceId = invoiceId;
    }

    public ServiceOrder getServiceOrder() {
        return serviceOrder;
    }

    public void setServiceOrder(ServiceOrder serviceOrder) {
        this.serviceOrder = serviceOrder;
    }

    public BigDecimal getLaborCost() {
        return laborCost;
    }

    public BigDecimal getMaterialCost() {
        return materialCost;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void updateCosts(BigDecimal laborCost, BigDecimal materialCost) {
        if (laborCost == null || laborCost.signum() < 0
                || materialCost == null || materialCost.signum() < 0) {
            throw new IllegalArgumentException("Chi phi khong duoc null hoac am");
        }
        this.laborCost = laborCost;
        this.materialCost = materialCost;
        this.totalAmount = laborCost.add(materialCost);
    }

    public OnlinePayment getOnlinePayment() {
        return onlinePayment;
    }

    public void setOnlinePayment(OnlinePayment onlinePayment) {
        this.onlinePayment = onlinePayment;
    }

    @PrePersist
    @PreUpdate
    private void validate() {
        if (laborCost == null || laborCost.signum() < 0
                || materialCost == null || materialCost.signum() < 0) {
            throw new IllegalArgumentException("Chi phi khong duoc null hoac am");
        }
        if (totalAmount == null || totalAmount.compareTo(laborCost.add(materialCost)) != 0) {
            throw new IllegalArgumentException("Tong tien khong khop voi chi phi");
        }
    }
}
