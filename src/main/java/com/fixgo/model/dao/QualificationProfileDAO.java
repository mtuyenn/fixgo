package com.fixgo.model.dao;

import com.fixgo.model.entity.identity.Admin;
import com.fixgo.model.entity.identity.QualificationProfile;
import com.fixgo.model.dto.PendingProfileDTO;
import com.fixgo.model.enumeration.ApprovalStatus;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;
import java.util.Objects;

import java.util.List;

public class QualificationProfileDAO {

    public List<PendingProfileDTO> findPendingProfiles() {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT NEW com.fixgo.model.dto.PendingProfileDTO("
                    + "qp.profileId, t.fullName, a.email, c.categoryName, qp.experienceYears, qp.certificate) "
                    + "FROM QualificationProfile qp JOIN qp.technician t JOIN qp.serviceCategory c "
                    + "LEFT JOIN Account a ON a.user.userId = t.userId "
                    + "WHERE qp.approvalStatus = :status ORDER BY qp.profileId";
            return em.createQuery(jpql, PendingProfileDTO.class)
                    .setParameter("status", ApprovalStatus.PENDING_APPROVAL)
                    .getResultList();
        }
    }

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
        JpaUtil.insert(profile);
    }

    public void update(QualificationProfile profile) {
        JpaUtil.update(profile);
    }

    public List<QualificationProfile> findByTechnicianId(Long technicianId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT qp FROM QualificationProfile qp "
                    + "LEFT JOIN FETCH qp.serviceCategory "
                    + "WHERE qp.technician.userId = :techId";
            return em.createQuery(jpql, QualificationProfile.class)
                    .setParameter("techId", technicianId)
                    .getResultList();
        }
    }

    public List<QualificationProfile> findByApprovalStatus(ApprovalStatus status) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT qp FROM QualificationProfile qp "
                    + "LEFT JOIN FETCH qp.technician "
                    + "LEFT JOIN FETCH qp.serviceCategory "
                    + "WHERE qp.approvalStatus = :status";
            return em.createQuery(jpql, QualificationProfile.class)
                    .setParameter("status", status)
                    .getResultList();
        }
    }

    public QualificationProfile findByCertificate(String certificatePath) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT qp FROM QualificationProfile qp "
                    + "JOIN FETCH qp.technician "
                    + "WHERE qp.certificate = :cert";
            List<QualificationProfile> list = em.createQuery(jpql, QualificationProfile.class)
                    .setParameter("cert", certificatePath)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        }
    }

    public boolean review(Long profileId, Long adminId, ApprovalStatus status) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                Admin admin = em.find(Admin.class, adminId);
                QualificationProfile profile = em.find(QualificationProfile.class, profileId,
                        LockModeType.PESSIMISTIC_WRITE);
                if (admin == null || profile == null || profile.getApprovalStatus() != ApprovalStatus.PENDING_APPROVAL) {
                    return false;
                }
                admin.approveProfile(profile, status);
                tx.commit();
                return true;
            } finally {
                if (tx.isActive()) tx.rollback();
            }
        }
    }
}
