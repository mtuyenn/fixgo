package com.fixgo.model.dao;

import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.enumeration.QuotationStatus;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.util.List;

public class QuotationDAO {

    public void save(Quotation quotation) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(quotation);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void update(Quotation quotation) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(quotation);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void delete(Long quotationId) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Quotation quotation = em.find(Quotation.class, quotationId);
            if (quotation != null) {
                em.remove(quotation);
            }
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public Quotation findById(Long quotationId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            return em.find(Quotation.class, quotationId);
        } finally {
            em.close();
        }
    }

    public Quotation findByIdWithMaterials(Long quotationId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT q FROM Quotation q LEFT JOIN FETCH q.materials WHERE q.quotationId = :id";
            List<Quotation> list = em.createQuery(jpql, Quotation.class)
                    .setParameter("id", quotationId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }

    public List<Quotation> findByStatus(QuotationStatus status) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT q FROM Quotation q WHERE q.status = :status ORDER BY q.createdAt DESC";
            return em.createQuery(jpql, Quotation.class)
                    .setParameter("status", status)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public Quotation findByOrderId(Long serviceOrderId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT DISTINCT q FROM ServiceOrderProcessing p "
                    + "JOIN p.quotation q "
                    + "LEFT JOIN FETCH q.materials "
                    + "WHERE p.serviceOrderId = :orderId";
            List<Quotation> list = em.createQuery(jpql, Quotation.class)
                    .setParameter("orderId", serviceOrderId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }
}
