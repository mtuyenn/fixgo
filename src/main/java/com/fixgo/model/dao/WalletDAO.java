package com.fixgo.model.dao;

import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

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
}
