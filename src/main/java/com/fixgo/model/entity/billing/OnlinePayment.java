package com.fixgo.model.entity.billing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "online_payments")
public class OnlinePayment {
    @Id
    @Column(name = "transaction_id")
    private String transactionId;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public OnlinePayment() {
    }

    public OnlinePayment(String transactionId, BigDecimal amount, LocalDateTime createdAt) {
        setTransactionId(transactionId);
        setAmount(amount);
        setCreatedAt(createdAt);
    }

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        if (transactionId == null || transactionId.isBlank()) {
            throw new IllegalArgumentException("Ma giao dich khong duoc rong");
        }
        this.transactionId = transactionId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("So tien thanh toan phai lon hon 0");
        }
        this.amount = amount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        if (createdAt == null) {
            throw new IllegalArgumentException("Thoi diem thanh toan khong duoc null");
        }
        this.createdAt = createdAt;
    }

    @PrePersist
    @PreUpdate
    private void validate() {
        setTransactionId(transactionId);
        setAmount(amount);
        setCreatedAt(createdAt);
    }
}
