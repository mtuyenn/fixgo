package com.fixgo.model.dao;

import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.util.JpaUtil;

import java.time.LocalDateTime;
import java.util.List;

public class CustomerOrderListDAO {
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
}
