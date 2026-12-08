package com.fixgo.model.entity.billing;

import com.fixgo.model.entity.identity.Technician;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "wallets")
public class Wallet {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "wallet_id")
    private Long walletId;

    @Column(name = "balance", nullable = false, precision = 15, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "technician_id", nullable = false, unique = true)
    private Technician technician;

    public Wallet() {
    }

    public Wallet(Technician technician) {
        setTechnician(technician);
    }

    public Long getWalletId() {
        return walletId;
    }

    public void setWalletId(Long walletId) {
        this.walletId = walletId;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        if (balance == null || balance.signum() < 0) {
            throw new IllegalArgumentException("So du khong duoc null hoac am");
        }
        this.balance = balance;
    }

    public Technician getTechnician() {
        return technician;
    }

    public void setTechnician(Technician technician) {
        if (technician == null) {
            throw new IllegalArgumentException("Tho khong duoc null");
        }
        if (this.technician != null && this.technician != technician) {
            throw new IllegalStateException("Vi da thuoc tho khac");
        }
        if (technician.getWallet() != null && technician.getWallet() != this) {
            throw new IllegalStateException("Tho da co vi");
        }
        this.technician = technician;
        if (technician.getWallet() != this) {
            technician.setWallet(this);
        }
    }

    public void addFunds(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("So tien nap phai lon hon 0");
        }
        this.balance = this.balance.add(amount);
    }

    public void deductFunds(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("So tien tru phai lon hon 0");
        }
        if (this.balance.compareTo(amount) < 0) {
            throw new IllegalStateException("So du vi khong du");
        }
        this.balance = this.balance.subtract(amount);
    }

    @PrePersist
    @PreUpdate
    private void validate() {
        setBalance(balance);
    }
}
