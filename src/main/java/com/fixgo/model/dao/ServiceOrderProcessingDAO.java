package com.fixgo.model.dao;

import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ServiceOrderProcessingDAO {

    public record OrderCounts(int today, int last7Days) {
    }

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

    public ServiceOrderProcessing lockProcessing(EntityManager em, Long orderId) {
        return em.find(ServiceOrderProcessing.class, orderId, LockModeType.PESSIMISTIC_WRITE);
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
                    + "WHERE p.processingStatus = :status "
                    + "ORDER BY p.serviceOrder.bookingTime DESC";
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

    public List<ServiceOrderProcessing> findActiveOrdersByTechnicians(List<Long> technicianIds) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            return queryActiveOrdersForTechnicians(em, technicianIds);
        } finally {
            em.close();
        }
    }

    // lấy các đơn của thợ phù hợp nhưng đang bận làm đơn đó để kiểm tra trùng lịch
    public List<ServiceOrderProcessing> queryActiveOrdersForTechnicians(EntityManager em, List<Long> technicianIds) {
        List<OrderProcessingStatus> activeStatuses = List.of(
                OrderProcessingStatus.ACCEPTED,
                OrderProcessingStatus.ON_THE_WAY,
                OrderProcessingStatus.IN_PROGRESS
        );
        String jpql = "SELECT p FROM ServiceOrderProcessing p "
                + "LEFT JOIN FETCH p.serviceOrder o "
                + "LEFT JOIN FETCH o.serviceDetails d "
                + "LEFT JOIN FETCH d.service "
                + "WHERE p.technician.userId IN :technicianIds "
                + "AND p.processingStatus IN :statuses";
        return em.createQuery(jpql, ServiceOrderProcessing.class)
                .setParameter("technicianIds", technicianIds)
                .setParameter("statuses", activeStatuses)
                .getResultList();
    }

    // Đếm đơn theo giờ đặt, bỏ qua đơn đã hủy.
    public Map<Long, OrderCounts> countRecentOrdersByTechnicians(List<Long> technicianIds,
            LocalDateTime startOfDay, LocalDateTime sevenDaysAgo) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT p.technician.userId, "
                    + "SUM(CASE WHEN p.serviceOrder.bookingTime >= :startOfDay THEN 1 ELSE 0 END), COUNT(p) "
                    + "FROM ServiceOrderProcessing p "
                    + "WHERE p.technician.userId IN :technicianIds "
                    + "AND p.processingStatus <> :cancelled "
                    + "AND p.serviceOrder.bookingTime >= :sevenDaysAgo "
                    + "GROUP BY p.technician.userId";
            List<Object[]> rows = em.createQuery(jpql, Object[].class)
                    .setParameter("technicianIds", technicianIds)
                    .setParameter("cancelled", OrderProcessingStatus.CANCELLED)
                    .setParameter("startOfDay", startOfDay)
                    .setParameter("sevenDaysAgo", sevenDaysAgo)
                    .getResultList();

            Map<Long, OrderCounts> counts = new HashMap<>();
            for (Object[] row : rows) {
                Long technicianId = (Long) row[0];
                int today = ((Number) row[1]).intValue();
                int last7Days = ((Number) row[2]).intValue();
                counts.put(technicianId, new OrderCounts(today, last7Days));
            }
            return counts;
        } finally {
            em.close();
        }
    }

    // Chỉ hủy nếu đơn vẫn đang chờ thợ nhận tại thời điểm cập nhật.
    public boolean cancelIfPending(Long orderId) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            String jpql = "UPDATE ServiceOrderProcessing p "
                    + "SET p.processingStatus = :cancelled "
                    + "WHERE p.serviceOrderId = :orderId "
                    + "AND p.processingStatus = :pending";
            int rows = em.createQuery(jpql)
                    .setParameter("cancelled", OrderProcessingStatus.CANCELLED)
                    .setParameter("orderId", orderId)
                    .setParameter("pending", OrderProcessingStatus.PENDING_ACCEPTANCE)
                    .executeUpdate();
            tx.commit();
            return rows == 1;
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    // Khách chỉ được hủy khi thợ chưa xuất phát (PENDING_ACCEPTANCE hoặc ACCEPTED).
    public boolean cancelByCustomer(Long orderId) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            String jpql = "UPDATE ServiceOrderProcessing p "
                    + "SET p.processingStatus = :cancelled "
                    + "WHERE p.serviceOrderId = :orderId "
                    + "AND p.processingStatus IN :cancellable";
            int rows = em.createQuery(jpql)
                    .setParameter("cancelled", OrderProcessingStatus.CANCELLED)
                    .setParameter("orderId", orderId)
                    .setParameter("cancellable", List.of(
                            OrderProcessingStatus.PENDING_ACCEPTANCE,
                            OrderProcessingStatus.ACCEPTED))
                    .executeUpdate();
            tx.commit();
            return rows == 1;
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }
}
