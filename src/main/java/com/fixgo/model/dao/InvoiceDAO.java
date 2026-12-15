package com.fixgo.model.dao;

import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.util.List;

public class InvoiceDAO {

    public void save(Invoice invoice) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(invoice);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void update(Invoice invoice) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(invoice);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public Invoice findById(Long invoiceId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            return em.find(Invoice.class, invoiceId);
        } finally {
            em.close();
        }
    }

    public List<Invoice> findAll() {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i ORDER BY i.invoiceId DESC";
            return em.createQuery(jpql, Invoice.class).getResultList();
        } finally {
            em.close();
        }
    }

    public Invoice findByOrderId(Long serviceOrderId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i "
                    + "LEFT JOIN FETCH i.serviceOrder "
                    + "LEFT JOIN FETCH i.onlinePayment "
                    + "WHERE i.serviceOrder.serviceOrderId = :orderId";
            List<Invoice> list = em.createQuery(jpql, Invoice.class)
                    .setParameter("orderId", serviceOrderId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }

    public Invoice findByTransactionId(String transactionId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i "
                    + "LEFT JOIN FETCH i.serviceOrder "
                    + "LEFT JOIN FETCH i.onlinePayment "
                    + "WHERE i.onlinePayment.transactionId = :txnId";
            List<Invoice> list = em.createQuery(jpql, Invoice.class)
                    .setParameter("txnId", transactionId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }

    public List<Invoice> findByCustomerId(Long customerId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i "
                    + "LEFT JOIN FETCH i.serviceOrder "
                    + "LEFT JOIN FETCH i.onlinePayment "
                    + "WHERE i.serviceOrder.customer.userId = :customerId "
                    + "ORDER BY i.invoiceId DESC";
            return em.createQuery(jpql, Invoice.class)
                    .setParameter("customerId", customerId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<Invoice> findUnpaidInvoices() {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i "
                    + "LEFT JOIN FETCH i.serviceOrder "
                    + "WHERE i.onlinePayment IS NULL "
                    + "ORDER BY i.invoiceId DESC";
            return em.createQuery(jpql, Invoice.class).getResultList();
        } finally {
            em.close();
        }
    }
}
