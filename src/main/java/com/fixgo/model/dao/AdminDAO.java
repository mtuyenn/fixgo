package com.fixgo.model.dao;

import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.identity.Admin;
import com.fixgo.model.entity.identity.QualificationProfile;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.ApprovalStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;
import java.util.Objects;

public class AdminDAO {
    public enum CatalogStatus { UPDATED, NOT_FOUND, SERVICE_IN_USE, CATEGORY_IN_USE }
    public record CatalogResult(CatalogStatus status, Long categoryId) { }

    public CatalogResult updateCatalog(String action, Long id, String name) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Long categoryId = null;
            if ("deleteService".equals(action)) {
                Service service = em.find(Service.class, id, LockModeType.PESSIMISTIC_WRITE);
                if (service == null) { tx.rollback(); return new CatalogResult(CatalogStatus.NOT_FOUND, null); }
                categoryId = service.getServiceCategory().getCategoryId();
                if (new ServiceDAO().isUsedInOrder(em, id)) {
                    tx.rollback(); return new CatalogResult(CatalogStatus.SERVICE_IN_USE, categoryId);
                }
                em.remove(service);
            } else {
                ServiceCategory category = em.find(ServiceCategory.class, id, LockModeType.PESSIMISTIC_WRITE);
                if (category == null) { tx.rollback(); return new CatalogResult(CatalogStatus.NOT_FOUND, null); }
                if ("editCategory".equals(action)) {
                    category.setCategoryName(name.trim());
                    categoryId = id;
                } else {
                    long services = em.createQuery("SELECT COUNT(s) FROM Service s WHERE s.serviceCategory.categoryId = :id", Long.class).setParameter("id", id).getSingleResult();
                    long profiles = em.createQuery("SELECT COUNT(p) FROM QualificationProfile p WHERE p.serviceCategory.categoryId = :id", Long.class).setParameter("id", id).getSingleResult();
                    if (services > 0 || profiles > 0) {
                        tx.rollback(); return new CatalogResult(CatalogStatus.CATEGORY_IN_USE, id);
                    }
                    em.remove(category);
                }
            }
            tx.commit();
            return new CatalogResult(CatalogStatus.UPDATED, categoryId);
        } catch (RuntimeException e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally { em.close(); }
    }

    public boolean updateProfileStatus(Long profileId, Long accountId, ApprovalStatus status,
                                       String certificate, int years) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Account account = em.find(Account.class, accountId);
            QualificationProfile profile = em.find(QualificationProfile.class, profileId, LockModeType.PESSIMISTIC_WRITE);
            if (account == null || account.getRole() != Role.ADMIN || account.getStatus() != AccountStatus.ACTIVE
                    || account.getUser() == null || profile == null
                    || profile.getApprovalStatus() != ApprovalStatus.PENDING_APPROVAL
                    || !Objects.equals(profile.getCertificate(), certificate) || profile.getExperienceYears() != years) {
                tx.rollback(); return false;
            }
            Admin admin = em.find(Admin.class, account.getUser().getUserId());
            if (admin == null) { tx.rollback(); return false; }
            admin.approveProfile(profile, status);
            tx.commit(); return true;
        } catch (RuntimeException e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally { em.close(); }
    }

    public boolean updateAccountStatus(Long adminId, Long targetId, boolean lock) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Account admin = em.find(Account.class, adminId);
            Account target = em.find(Account.class, targetId, LockModeType.PESSIMISTIC_WRITE);
            if (admin == null || admin.getRole() != Role.ADMIN || admin.getStatus() != AccountStatus.ACTIVE
                    || target == null || target.getRole() == Role.ADMIN) { tx.rollback(); return false; }
            if (lock && target.getStatus() == AccountStatus.ACTIVE) target.setStatus(AccountStatus.LOCKED);
            else if (!lock && target.getStatus() == AccountStatus.LOCKED) target.setStatus(AccountStatus.ACTIVE);
            else { tx.rollback(); return false; }
            tx.commit(); return true;
        } catch (RuntimeException e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally { em.close(); }
    }
}
