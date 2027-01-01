package com.fixgo.model.dao;

import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

import java.math.BigDecimal;
import java.util.List;

public class WalletDAO {

    public Wallet findByTechnicianId(Long technicianId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return findWallet(em, technicianId);
        }
    }

    private Wallet findWallet(EntityManager em, Long technicianId) {
        List<Wallet> wallets = em.createQuery("SELECT w FROM Wallet w WHERE w.technician.userId = :id", Wallet.class)
                .setParameter("id", technicianId)
                .getResultList();
        return wallets.isEmpty() ? null : wallets.get(0);
    }

    public Wallet findOrCreateByTechnicianId(Long technicianId) {
        Wallet wallet = findByTechnicianId(technicianId);
        return wallet != null ? wallet : updateWallet(technicianId, null);
    }

    public Wallet withdraw(Long technicianId, BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Số tiền rút phải lớn hơn 0");
        }
        return updateWallet(technicianId, amount);
    }

    // Khi chỉ tạo ví, không có khoản rút.
    private Wallet updateWallet(Long technicianId, BigDecimal withdrawal) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                Wallet wallet = lockAndRefresh(em, technicianId);
                if (withdrawal != null) wallet.deductFunds(withdrawal);
                tx.commit();
                return wallet;
            } finally {
                if (tx.isActive()) tx.rollback();
            }
        }
    }

    // Dùng chung khi tạo ví, rút tiền và cộng tiền VNPay.
    public Wallet lockAndRefresh(EntityManager em, Long technicianId) {
        if (technicianId == null) throw new IllegalArgumentException("Mã thợ không hợp lệ");
        Technician technician = em.find(Technician.class, technicianId, LockModeType.PESSIMISTIC_WRITE);
        if (technician == null) throw new IllegalArgumentException("Không tìm thấy thợ #" + technicianId);

        // Đọc sau khi khóa thợ để hai giao dịch không tạo hai ví cho cùng một người.
        Wallet wallet = findWallet(em, technicianId);
        if (wallet == null) {
            wallet = new Wallet(technician);
            em.persist(wallet);
        } else {
            em.refresh(wallet, LockModeType.PESSIMISTIC_WRITE);
        }
        return wallet;
    }
}
