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

    public void save(Wallet wallet) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(wallet);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void update(Wallet wallet) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(wallet);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public Wallet findById(Long walletId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            return em.find(Wallet.class, walletId);
        } finally {
            em.close();
        }
    }

    public Wallet findByTechnicianId(Long technicianId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT w FROM Wallet w WHERE w.technician.userId = :techId";
            List<Wallet> list = em.createQuery(jpql, Wallet.class)
                    .setParameter("techId", technicianId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }

    // lấy ví của thợ, nếu chưa có thì khóa và khởi tạo ví mới với số dư 0
    public Wallet findOrCreateByTechnicianId(Long technicianId) {
        if (technicianId == null) {
            throw new IllegalArgumentException("Mã thợ không hợp lệ");
        }
        Wallet existing = findByTechnicianId(technicianId);
        if (existing != null) {
            return existing;
        }
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Wallet wallet = lockAndRefresh(em, technicianId);
            tx.commit();
            return wallet;
        } catch (RuntimeException e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    // khóa dòng ví và đọc lại số dư mới nhất từ database (dùng chung khi cộng tiền đơn và rút tiền)
    public Wallet lockAndRefresh(EntityManager em, Long technicianId) {
        if (technicianId == null) {
            throw new IllegalArgumentException("Mã thợ không hợp lệ");
        }
        Wallet wallet = findWithLock(em, technicianId);
        if (wallet != null) {
            em.refresh(wallet, LockModeType.PESSIMISTIC_WRITE);
            return wallet;
        }

        Technician technician = em.find(Technician.class, technicianId, LockModeType.PESSIMISTIC_WRITE);
        if (technician == null) {
            throw new IllegalArgumentException("Không tìm thấy thợ #" + technicianId);
        }

        wallet = findWithLock(em, technicianId);
        if (wallet != null) {
            em.refresh(wallet, LockModeType.PESSIMISTIC_WRITE);
            return wallet;
        }

        Wallet created = new Wallet(technician);
        em.persist(created);
        return created;
    }

    // khóa và làm mới số dư ví trước khi trừ tiền rút để không bị lệch khi có giao dịch đồng thời
    public Wallet withdraw(Long technicianId, BigDecimal amount) {
        if (technicianId == null) {
            throw new IllegalArgumentException("Mã thợ không hợp lệ");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Số tiền rút phải lớn hơn 0");
        }
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Wallet wallet = lockAndRefresh(em, technicianId);
            wallet.deductFunds(amount);
            tx.commit();
            return wallet;
        } catch (RuntimeException e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    private Wallet findWithLock(EntityManager em, Long technicianId) {
        List<Wallet> list = em.createQuery(
                "SELECT w FROM Wallet w WHERE w.technician.userId = :techId", Wallet.class)
                .setParameter("techId", technicianId)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
        return list.isEmpty() ? null : list.get(0);
    }
}
