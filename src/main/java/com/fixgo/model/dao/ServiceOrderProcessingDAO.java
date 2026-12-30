package com.fixgo.model.dao;

import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ServiceOrderProcessingDAO {

    public ServiceOrderProcessing lockProcessing(EntityManager em, Long orderId) {
        return em.find(ServiceOrderProcessing.class, orderId, LockModeType.PESSIMISTIC_WRITE);
    }

    public List<ServiceOrderProcessing> findByStatus(OrderProcessingStatus status) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT p FROM ServiceOrderProcessing p "
                    + "WHERE p.processingStatus = :status "
                    + "ORDER BY p.serviceOrder.bookingTime DESC";
            return em.createQuery(jpql, ServiceOrderProcessing.class)
                    .setParameter("status", status)
                    .getResultList();
        }
    }

    public List<ServiceOrderProcessing> findActiveOrdersByTechnicians(Collection<Long> technicianIds) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return queryActiveOrdersForTechnicians(em, technicianIds);
        }
    }

    // lấy các đơn của thợ phù hợp nhưng đang bận làm đơn đó để kiểm tra trùng lịch
    public List<ServiceOrderProcessing> queryActiveOrdersForTechnicians(EntityManager em, Collection<Long> technicianIds) {
        String jpql = "SELECT p FROM ServiceOrderProcessing p "
                + "LEFT JOIN FETCH p.serviceOrder o "
                + "LEFT JOIN FETCH o.serviceDetails d "
                + "LEFT JOIN FETCH d.service "
                + "WHERE p.technician.userId IN :technicianIds "
                + "AND p.processingStatus IN :statuses";
        return em.createQuery(jpql, ServiceOrderProcessing.class)
                .setParameter("technicianIds", technicianIds)
                .setParameter("statuses", OrderProcessingStatus.ACTIVE)
                .getResultList();
    }

    // Đếm đơn đặt trong ngày của từng thợ, bỏ qua đơn đã hủy.
    public Map<Long, Integer> countOrdersTodayByTechnicians(Collection<Long> technicianIds, LocalDateTime startOfDay) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT p.technician.userId, COUNT(p) "
                    + "FROM ServiceOrderProcessing p "
                    + "WHERE p.technician.userId IN :technicianIds "
                    + "AND p.processingStatus <> :cancelled "
                    + "AND p.serviceOrder.bookingTime >= :startOfDay "
                    + "AND p.serviceOrder.bookingTime < :nextDay "
                    + "GROUP BY p.technician.userId";
            List<Object[]> rows = em.createQuery(jpql, Object[].class)
                    .setParameter("technicianIds", technicianIds)
                    .setParameter("cancelled", OrderProcessingStatus.CANCELLED)
                    .setParameter("startOfDay", startOfDay)
                    .setParameter("nextDay", startOfDay.plusDays(1))
                    .getResultList();

            Map<Long, Integer> counts = new HashMap<>();
            for (Object[] row : rows) {
                Long technicianId = (Long) row[0];
                int today = ((Number) row[1]).intValue();
                counts.put(technicianId, today);
            }
            return counts;
        }
    }

    public boolean cancelIfPending(Long orderId) {
        return cancel(orderId, List.of(OrderProcessingStatus.PENDING_ACCEPTANCE));
    }

    // Khách được hủy cả đơn đã nhận nếu thợ chưa xuất phát.
    public boolean cancelByCustomer(Long orderId) {
        return cancel(orderId, List.of(OrderProcessingStatus.PENDING_ACCEPTANCE, OrderProcessingStatus.ACCEPTED));
    }

    private boolean cancel(Long orderId, List<OrderProcessingStatus> allowed) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                int rows = em.createQuery("UPDATE ServiceOrderProcessing p SET p.processingStatus = :cancelled "
                                + "WHERE p.serviceOrderId = :orderId AND p.processingStatus IN :allowed")
                        .setParameter("cancelled", OrderProcessingStatus.CANCELLED)
                        .setParameter("orderId", orderId)
                        .setParameter("allowed", allowed)
                        .executeUpdate();
                tx.commit();
                return rows == 1;
            } finally {
                if (tx.isActive()) tx.rollback();
            }
        }
    }

    // Chỉ hủy các đơn thợ chưa xuất phát tại thời điểm cập nhật.
    public void cancelLateAcceptedOrders(LocalDateTime cutoff) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                em.createQuery("UPDATE ServiceOrderProcessing p SET p.processingStatus = :cancelled "
                                + "WHERE p.processingStatus = :accepted AND p.serviceOrderId IN ("
                                + "SELECT o.serviceOrderId FROM ServiceOrder o WHERE o.appointmentTime < :cutoff)")
                        .setParameter("cancelled", OrderProcessingStatus.CANCELLED)
                        .setParameter("accepted", OrderProcessingStatus.ACCEPTED)
                        .setParameter("cutoff", cutoff)
                        .executeUpdate();
                tx.commit();
            } finally {
                if (tx.isActive()) {
                    tx.rollback();
                }
            }
        }
    }

    // Chỉ thợ đang phụ trách mới được xuất phát khi đơn vừa được nhận.
    public boolean startMoving(Long serviceOrderId, Long technicianId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                int rows = em.createQuery("UPDATE ServiceOrderProcessing p SET p.processingStatus = :next "
                                + "WHERE p.serviceOrderId = :id AND p.technician.userId = :techId "
                                + "AND p.processingStatus = :accepted")
                        .setParameter("next", OrderProcessingStatus.ON_THE_WAY)
                        .setParameter("id", serviceOrderId)
                        .setParameter("techId", technicianId)
                        .setParameter("accepted", OrderProcessingStatus.ACCEPTED)
                        .executeUpdate();
                tx.commit();
                return rows == 1;
            } finally {
                if (tx.isActive()) tx.rollback();
            }
        }
    }
}
