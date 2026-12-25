package com.fixgo.model.dao;

import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.util.List;

public class ServiceOrderDAO {

    public void save(ServiceOrder order) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(order);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void update(ServiceOrder order) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(order);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void delete(Long orderId) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            ServiceOrder order = em.find(ServiceOrder.class, orderId);
            if (order != null) {
                em.remove(order);
            }
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public ServiceOrder findById(Long orderId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            return em.find(ServiceOrder.class, orderId);
        } finally {
            em.close();
        }
    }

    public List<ServiceOrder> findAll() {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT o FROM ServiceOrder o ORDER BY o.bookingTime DESC";
            return em.createQuery(jpql, ServiceOrder.class).getResultList();
        } finally {
            em.close();
        }
    }

    public ServiceOrder findByIdWithDetails(Long orderId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT DISTINCT o FROM ServiceOrder o "
                    + "LEFT JOIN FETCH o.customer "
                    + "LEFT JOIN FETCH o.serviceDetails d "
                    + "LEFT JOIN FETCH d.service s "
                    + "LEFT JOIN FETCH s.serviceCategory "
                    + "LEFT JOIN FETCH o.processing p "
                    + "LEFT JOIN FETCH p.technician "
                    + "LEFT JOIN FETCH p.quotation "
                    + "WHERE o.serviceOrderId = :id";
            List<ServiceOrder> list = em.createQuery(jpql, ServiceOrder.class)
                    .setParameter("id", orderId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }

    public List<ServiceOrder> findByCustomerId(Long customerId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT o FROM ServiceOrder o "
                    + "LEFT JOIN FETCH o.processing p "
                    + "LEFT JOIN FETCH p.technician "
                    + "WHERE o.customer.userId = :customerId "
                    + "ORDER BY o.bookingTime DESC";
            return em.createQuery(jpql, ServiceOrder.class)
                    .setParameter("customerId", customerId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<ServiceOrder> findByTechnicianId(Long technicianId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT o FROM ServiceOrder o "
                    + "LEFT JOIN FETCH o.customer "
                    + "LEFT JOIN FETCH o.processing p "
                    + "WHERE p.technician.userId = :techId "
                    + "ORDER BY o.bookingTime DESC";
            return em.createQuery(jpql, ServiceOrder.class)
                    .setParameter("techId", technicianId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<ServiceOrder> findByStatus(OrderProcessingStatus status) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT o FROM ServiceOrder o "
                    + "LEFT JOIN FETCH o.customer "
                    + "LEFT JOIN FETCH o.processing p "
                    + "LEFT JOIN FETCH p.technician "
                    + "WHERE p.processingStatus = :status "
                    + "ORDER BY o.bookingTime DESC";
            return em.createQuery(jpql, ServiceOrder.class)
                    .setParameter("status", status)
                    .getResultList();
        } finally {
            em.close();
        }
    }
}
