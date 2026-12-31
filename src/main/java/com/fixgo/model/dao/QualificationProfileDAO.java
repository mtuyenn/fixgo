package com.fixgo.model.dao;

import com.fixgo.model.entity.identity.QualificationProfile;
import com.fixgo.model.enumeration.ApprovalStatus;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;
import java.util.Objects;

import java.util.List;

public class QualificationProfileDAO {

    public boolean replaceCertificateIfUnchanged(Long profileId, Long technicianId, String oldCertificate,
                                                   String newCertificate, int years) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            QualificationProfile profile = em.find(QualificationProfile.class, profileId, LockModeType.PESSIMISTIC_WRITE);
            if (profile == null || !profile.getTechnician().getUserId().equals(technicianId)
                    || profile.getApprovalStatus() == ApprovalStatus.APPROVED
                    || !Objects.equals(profile.getCertificate(), oldCertificate)) {
                tx.rollback();
                return false;
            }
            profile.setCertificate(newCertificate);
            profile.setExperienceYears(years);
            profile.setApprovalStatus(ApprovalStatus.PENDING_APPROVAL);
            profile.setApprovedBy(null);
            tx.commit();
            return true;
        } catch (RuntimeException e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void save(QualificationProfile profile) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(profile);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void update(QualificationProfile profile) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(profile);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void delete(Long profileId) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            QualificationProfile profile = em.find(QualificationProfile.class, profileId);
            if (profile != null) {
                em.remove(profile);
            }
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public QualificationProfile findById(Long profileId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            return em.find(QualificationProfile.class, profileId);
        } finally {
            em.close();
        }
    }

    public List<QualificationProfile> findAll() {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT qp FROM QualificationProfile qp";
            return em.createQuery(jpql, QualificationProfile.class).getResultList();
        } finally {
            em.close();
        }
    }

    public List<QualificationProfile> findByTechnicianId(Long technicianId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT qp FROM QualificationProfile qp "
                    + "LEFT JOIN FETCH qp.serviceCategory "
                    + "WHERE qp.technician.userId = :techId";
            return em.createQuery(jpql, QualificationProfile.class)
                    .setParameter("techId", technicianId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<QualificationProfile> findByApprovalStatus(ApprovalStatus status) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT qp FROM QualificationProfile qp "
                    + "LEFT JOIN FETCH qp.technician "
                    + "LEFT JOIN FETCH qp.serviceCategory "
                    + "WHERE qp.approvalStatus = :status";
            return em.createQuery(jpql, QualificationProfile.class)
                    .setParameter("status", status)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public QualificationProfile findByCertificate(String certificatePath) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT qp FROM QualificationProfile qp "
                    + "JOIN FETCH qp.technician "
                    + "WHERE qp.certificate = :cert";
            List<QualificationProfile> list = em.createQuery(jpql, QualificationProfile.class)
                    .setParameter("cert", certificatePath)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }
}
