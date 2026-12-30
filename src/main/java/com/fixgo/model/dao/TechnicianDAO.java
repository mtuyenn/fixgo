package com.fixgo.model.dao;

import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.ApprovalStatus;
import com.fixgo.model.enumeration.AvailabilityStatus;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import java.util.List;

public class TechnicianDAO {

    public void update(Technician technician) {
        JpaUtil.update(technician);
    }

    public Technician findById(Long userId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.find(Technician.class, userId);
        }
    }

    public Technician lockTechnician(EntityManager em, Long technicianId) {
        return em.find(Technician.class, technicianId, LockModeType.PESSIMISTIC_WRITE);
    }

    public List<Long> findAvailableIdsByCategory(Long categoryId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return findEligibleIds(em, categoryId, null);
        }
    }

    // Khi nhận đơn, kiểm tra một thợ bằng EntityManager đang giữ khóa.
    public boolean isEligibleForCategory(EntityManager em, Long technicianId, Long categoryId) {
        return technicianId != null && !findEligibleIds(em, categoryId, technicianId).isEmpty();
    }

    // Dùng cùng điều kiện khi xếp hàng và khi thợ nhận đơn.
    private List<Long> findEligibleIds(EntityManager em, Long categoryId, Long technicianId) {
        String jpql = """
                SELECT DISTINCT t.userId FROM Technician t JOIN t.qualificationProfiles qp
                WHERE t.availabilityStatus = :avail AND qp.approvalStatus = :approved
                AND qp.serviceCategory.categoryId = :catId
                AND EXISTS (SELECT a FROM Account a WHERE a.user = t AND a.status = :active)
                """;
        if (technicianId != null) {
            jpql += " AND t.userId = :techId";
        }
        var query = em.createQuery(jpql, Long.class)
                .setParameter("avail", AvailabilityStatus.AVAILABLE)
                .setParameter("approved", ApprovalStatus.APPROVED)
                .setParameter("catId", categoryId)
                .setParameter("active", AccountStatus.ACTIVE);
        if (technicianId != null) {
            query.setParameter("techId", technicianId);
        }
        return query.getResultList();
    }
}
