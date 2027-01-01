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
        String jpql = "SELECT DISTINCT t.userId FROM Technician t JOIN t.qualificationProfiles qp "
                + "WHERE t.availabilityStatus = :avail "
                + "AND qp.approvalStatus = :approved "
                + "AND qp.serviceCategory.categoryId = :catId "
                + "AND EXISTS (SELECT a FROM Account a WHERE a.user = t AND a.status = :active)";
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.createQuery(jpql, Long.class)
                    .setParameter("avail", AvailabilityStatus.AVAILABLE)
                    .setParameter("approved", ApprovalStatus.APPROVED)
                    .setParameter("catId", categoryId)
                    .setParameter("active", AccountStatus.ACTIVE)
                    .getResultList();
        }
    }
}
