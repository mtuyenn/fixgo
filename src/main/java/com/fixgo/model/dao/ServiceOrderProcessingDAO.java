package com.fixgo.model.dao;

import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.time.LocalDateTime;
import java.util.List;

public class ServiceOrderProcessingDAO {

    public void save(ServiceOrderProcessing processing) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(processing);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void update(ServiceOrderProcessing processing) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(processing);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public ServiceOrderProcessing findByOrderId(Long serviceOrderId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            return em.find(ServiceOrderProcessing.class, serviceOrderId);
        } finally {
            em.close();
        }
    }

    public List<ServiceOrderProcessing> findAll() {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT p FROM ServiceOrderProcessing p";
            return em.createQuery(jpql, ServiceOrderProcessing.class).getResultList();
        } finally {
            em.close();
        }
    }

    public List<ServiceOrderProcessing> findByTechnicianId(Long technicianId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT p FROM ServiceOrderProcessing p "
                    + "LEFT JOIN FETCH p.serviceOrder "
                    + "WHERE p.technician.userId = :techId";
            return em.createQuery(jpql, ServiceOrderProcessing.class)
                    .setParameter("techId", technicianId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<ServiceOrderProcessing> findByStatus(OrderProcessingStatus status) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT p FROM ServiceOrderProcessing p "
                    + "LEFT JOIN FETCH p.serviceOrder "
                    + "LEFT JOIN FETCH p.technician "
                    + "WHERE p.processingStatus = :status";
            return em.createQuery(jpql, ServiceOrderProcessing.class)
                    .setParameter("status", status)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<ServiceOrderProcessing> findByTechnicianIdAndStatus(Long technicianId, OrderProcessingStatus status) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT p FROM ServiceOrderProcessing p "
                    + "LEFT JOIN FETCH p.serviceOrder "
                    + "WHERE p.technician.userId = :techId "
                    + "AND p.processingStatus = :status";
            return em.createQuery(jpql, ServiceOrderProcessing.class)
                    .setParameter("techId", technicianId)
                    .setParameter("status", status)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<ServiceOrderProcessing> findActiveByTechnicianId(Long technicianId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            List<OrderProcessingStatus> activeStatuses = List.of(
                    OrderProcessingStatus.ACCEPTED,
                    OrderProcessingStatus.ON_THE_WAY,
                    OrderProcessingStatus.IN_PROGRESS
            );
            String jpql = "SELECT p FROM ServiceOrderProcessing p "
                    + "LEFT JOIN FETCH p.serviceOrder o "
                    + "LEFT JOIN FETCH o.serviceDetails d "
                    + "LEFT JOIN FETCH d.service "
                    + "WHERE p.technician.userId = :techId "
                    + "AND p.processingStatus IN :statuses";
            return em.createQuery(jpql, ServiceOrderProcessing.class)
                    .setParameter("techId", technicianId)
                    .setParameter("statuses", activeStatuses)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    // đếm số đơn thợ đã nhận từ thời điểm from, không tính đơn đã hủy
    public int countOrdersSince(Long technicianId, LocalDateTime from) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT COUNT(p) FROM ServiceOrderProcessing p "
                    + "WHERE p.technician.userId = :techId "
                    + "AND p.processingStatus <> :cancelled "
                    + "AND p.serviceOrder.bookingTime >= :from";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("techId", technicianId)
                    .setParameter("cancelled", OrderProcessingStatus.CANCELLED)
                    .setParameter("from", from)
                    .getSingleResult();
            return count.intValue();
        } finally {
            em.close();
        }
    }
}
