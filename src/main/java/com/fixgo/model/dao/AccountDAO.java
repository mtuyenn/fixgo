package com.fixgo.model.dao;

import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.TypedQuery;

import java.util.List;

public class AccountDAO {

    public void save(Account account) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(account);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void update(Account account) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(account);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void delete(Long accountId) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Account account = em.find(Account.class, accountId);
            if (account != null) {
                em.remove(account);
            }
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public Account findById(Long accountId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            return em.find(Account.class, accountId);
        } finally {
            em.close();
        }
    }

    public List<Account> findAll() {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT a FROM Account a";
            return em.createQuery(jpql, Account.class).getResultList();
        } finally {
            em.close();
        }
    }

    public List<Account> search(String email, Role role) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT a FROM Account a WHERE 1 = 1";
            String keyword = email == null || email.isBlank() ? null
                    : "%" + email.trim().toLowerCase(java.util.Locale.ROOT)
                    .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            if (keyword != null) jpql += " AND LOWER(a.email) LIKE :email ESCAPE '!'";
            if (role != null) jpql += " AND a.role = :role";
            TypedQuery<Account> query = em.createQuery(jpql + " ORDER BY a.accountId", Account.class);
            if (keyword != null) query.setParameter("email", keyword);
            if (role != null) query.setParameter("role", role);
            return query.getResultList();
        } finally {
            em.close();
        }
    }

    public Account findByEmail(String email) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT a FROM Account a LEFT JOIN FETCH a.user WHERE a.email = :email";
            TypedQuery<Account> q = em.createQuery(jpql, Account.class);
            q.setParameter("email", email);
            List<Account> list = q.getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }

    public boolean existsByEmail(String email) {
        return findByEmail(email) != null;
    }

    public Account findByUserId(Long userId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT a FROM Account a LEFT JOIN FETCH a.user WHERE a.user.userId = :userId";
            TypedQuery<Account> q = em.createQuery(jpql, Account.class);
            q.setParameter("userId", userId);
            List<Account> list = q.getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }

    public List<Account> findByRole(Role role) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT a FROM Account a LEFT JOIN FETCH a.user WHERE a.role = :role";
            return em.createQuery(jpql, Account.class)
                    .setParameter("role", role)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<Account> findByStatus(AccountStatus status) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT a FROM Account a LEFT JOIN FETCH a.user WHERE a.status = :status";
            return em.createQuery(jpql, Account.class)
                    .setParameter("status", status)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    // kiểm tra số CCCD đã được người dùng khác đăng ký chưa
    public boolean existsByNationalId(String nationalId, Long excludeUserId) {
        if (nationalId == null || nationalId.isBlank()) {
            return false;
        }
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT COUNT(u) FROM User u WHERE u.nationalId = :nid";
            if (excludeUserId != null) {
                jpql += " AND u.userId <> :excludeId";
            }
            TypedQuery<Long> q = em.createQuery(jpql, Long.class);
            q.setParameter("nid", nationalId);
            if (excludeUserId != null) {
                q.setParameter("excludeId", excludeUserId);
            }
            return q.getSingleResult() > 0;
        } finally {
            em.close();
        }
    }

    // chuyển tài khoản từ PENDING_VERIFICATION sang ACTIVE, chỉ thành công nếu đúng trạng thái chờ xác minh
    public boolean activatePendingAccount(Long accountId) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            int rows = em.createQuery("UPDATE Account a SET a.status = :active "
                            + "WHERE a.accountId = :id AND a.status = :pending")
                    .setParameter("active", AccountStatus.ACTIVE)
                    .setParameter("id", accountId)
                    .setParameter("pending", AccountStatus.PENDING_VERIFICATION)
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
