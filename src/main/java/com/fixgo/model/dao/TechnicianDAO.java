package com.fixgo.model.dao;

import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.ApprovalStatus;
import com.fixgo.model.enumeration.AvailabilityStatus;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.util.List;

public class TechnicianDAO {

    public void save(Technician technician) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(technician);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void update(Technician technician) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(technician);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void delete(Long userId) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Technician technician = em.find(Technician.class, userId);
            if (technician != null) {
                em.remove(technician);
            }
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public Technician findById(Long userId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            return em.find(Technician.class, userId);
        } finally {
            em.close();
        }
    }

    public List<Technician> findAll() {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT t FROM Technician t";
            return em.createQuery(jpql, Technician.class).getResultList();
        } finally {
            em.close();
        }
    }

    public List<Technician> findByAvailabilityStatus(AvailabilityStatus status) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT t FROM Technician t WHERE t.availabilityStatus = :status";
            return em.createQuery(jpql, Technician.class)
                    .setParameter("status", status)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<Technician> findAvailableByCategory(Long categoryId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT DISTINCT t FROM Technician t "
                    + "JOIN t.qualificationProfiles qp "
                    + "WHERE t.availabilityStatus = :avail "
                    + "AND qp.approvalStatus = :approved "
                    + "AND qp.serviceCategory.categoryId = :catId "
                    + "AND EXISTS (SELECT a FROM Account a WHERE a.user = t AND a.status = :active)";
            return em.createQuery(jpql, Technician.class)
                    .setParameter("avail", AvailabilityStatus.AVAILABLE)
                    .setParameter("approved", ApprovalStatus.APPROVED)
                    .setParameter("catId", categoryId)
                    .setParameter("active", AccountStatus.ACTIVE)
                    .getResultList();
        } finally {
            em.close();
        }
    }
}
