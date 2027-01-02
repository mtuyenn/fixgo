package com.fixgo.model.dao;

import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;

import java.time.LocalDateTime;
import java.util.List;

public class ServiceOrderDAO {

    public List<ServiceOrder> findPendingOffers(List<Long> orderIds) {
        if (orderIds.isEmpty()) {
            return List.of();
        }
        String jpql = """
                SELECT DISTINCT o FROM ServiceOrder o
                JOIN FETCH o.processing p
                JOIN FETCH o.customer
                JOIN FETCH o.serviceDetails d
                JOIN FETCH d.service
                WHERE o.serviceOrderId IN :orderIds AND p.processingStatus = :pending
                ORDER BY o.bookingTime DESC, o.serviceOrderId DESC
                """;
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.createQuery(jpql, ServiceOrder.class)
                    .setParameter("orderIds", orderIds)
                    .setParameter("pending", OrderProcessingStatus.PENDING_ACCEPTANCE)
                    .getResultList();
        }
    }

    public ServiceOrder findByIdWithDetails(Long orderId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT DISTINCT o FROM ServiceOrder o "
                    + "LEFT JOIN FETCH o.customer "
                    + "LEFT JOIN FETCH o.serviceDetails d "
                    + "LEFT JOIN FETCH d.service s "
                    + "LEFT JOIN FETCH s.serviceCategory "
                    + "LEFT JOIN FETCH o.processing p "
                    + "LEFT JOIN FETCH p.technician "
                    + "WHERE o.serviceOrderId = :id";
            List<ServiceOrder> list = em.createQuery(jpql, ServiceOrder.class)
                    .setParameter("id", orderId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        }
    }

    public List<ServiceOrder> findByTechnicianId(Long technicianId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            // Đơn đang làm lên trước, trong mỗi nhóm đơn mới nhất lên đầu.
            String jpql = """
                    SELECT o FROM ServiceOrder o
                    JOIN FETCH o.processing p
                    WHERE p.technician.userId = :techId
                    ORDER BY CASE WHEN p.processingStatus IN :active THEN 0 ELSE 1 END, o.bookingTime DESC
                    """;
            return em.createQuery(jpql, ServiceOrder.class)
                    .setParameter("active", OrderProcessingStatus.ACTIVE)
                    .setParameter("techId", technicianId)
                    .getResultList();
        }
    }

    // Tải kèm dịch vụ để trang danh sách đọc được tên sau khi đóng EntityManager.
    public List<ServiceOrder> findOrders(long customerId, LocalDateTime from, LocalDateTime until) {
        String jpql = """
                SELECT DISTINCT o FROM ServiceOrder o
                LEFT JOIN FETCH o.processing
                LEFT JOIN FETCH o.serviceDetails d
                LEFT JOIN FETCH d.service
                WHERE o.customer.userId = :customerId
                """;
        if (from != null) {
            jpql += " AND o.bookingTime >= :from";
        }
        if (until != null) {
            jpql += " AND o.bookingTime < :until";
        }
        jpql += " ORDER BY o.bookingTime DESC, o.serviceOrderId DESC";
        try (var em = JpaUtil.getEntityManager()) {
            var query = em.createQuery(jpql, ServiceOrder.class).setParameter("customerId", customerId);
            if (from != null) {
                query.setParameter("from", from);
            }
            if (until != null) {
                query.setParameter("until", until);
            }
            return query.getResultList();
        }
    }

    public void save(EntityManager em, ServiceOrder order) {
        em.persist(order);
    }
}
