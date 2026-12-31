package com.fixgo.model.dao;

import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.identity.User;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.TypedQuery;

import java.util.List;

public class AccountDAO {

    public void save(Account account) {
        JpaUtil.insert(account);
    }

    public void update(Account account) {
        JpaUtil.update(account);
    }

    public void updateProfile(Long userId, String name, String phone, String nationalId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                User user = em.find(User.class, userId);
                user.updateInfo(name, phone);
                user.setNationalId(nationalId);
                tx.commit();
            } finally {
                if (tx.isActive()) tx.rollback();
            }
        }
    }

    public Account findById(Long accountId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.find(Account.class, accountId);
        }
    }

    public List<Account> findAll() {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT a FROM Account a LEFT JOIN FETCH a.user";
            return em.createQuery(jpql, Account.class).getResultList();
        }
    }

    public List<Account> search(String email, Role role) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT a FROM Account a LEFT JOIN FETCH a.user WHERE 1 = 1";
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
        try (EntityManager em = JpaUtil.getEntityManager()) {
            // Chỉ Technician có ví. LEFT JOIN vẫn lấy được khách, admin và thợ chưa có ví.
            String jpql = "SELECT a FROM Account a LEFT JOIN FETCH a.user u "
                    + "LEFT JOIN FETCH TREAT(u AS Technician).wallet WHERE a.email = :email";
            TypedQuery<Account> q = em.createQuery(jpql, Account.class);
            q.setParameter("email", email);
            List<Account> list = q.getResultList();
            return list.isEmpty() ? null : list.get(0);
        }
    }

    public boolean existsByEmail(String email) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.createQuery("SELECT COUNT(a) FROM Account a WHERE a.email = :email", Long.class)
                    .setParameter("email", email)
                    .getSingleResult() > 0;
        }
    }

    // WebSocket kiểm tra lại tài khoản khi thợ mở trang nhận đơn mà không tải hồ sơ và ví.
    public boolean isActiveTechnician(Account account) {
        String jpql = """
                SELECT COUNT(a) FROM Account a
                WHERE a.accountId = :id AND a.email = :email AND a.user.userId = :userId
                AND a.status = :active AND a.role = :technician
                """;
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.createQuery(jpql, Long.class)
                    .setParameter("id", account.getAccountId())
                    .setParameter("email", account.getEmail())
                    .setParameter("userId", account.getUser().getUserId())
                    .setParameter("active", AccountStatus.ACTIVE)
                    .setParameter("technician", Role.TECHNICIAN)
                    .getSingleResult() == 1;
        }
    }

    // kiểm tra số CCCD đã được người dùng khác đăng ký chưa
    public boolean existsByNationalId(String nationalId, Long excludeUserId) {
        if (nationalId == null || nationalId.isBlank()) {
            return false;
        }
        try (EntityManager em = JpaUtil.getEntityManager()) {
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
        }
    }

    // chuyển tài khoản từ PENDING_VERIFICATION sang ACTIVE, chỉ thành công nếu đúng trạng thái chờ xác minh
    public boolean activatePendingAccount(Long accountId) {
        return changeStatus(accountId, AccountStatus.PENDING_VERIFICATION, AccountStatus.ACTIVE);
    }

    public boolean setLocked(Long id, boolean lock) {
        return lock ? changeStatus(id, AccountStatus.ACTIVE, AccountStatus.LOCKED)
                : changeStatus(id, AccountStatus.LOCKED, AccountStatus.ACTIVE);
    }

    private boolean changeStatus(Long id, AccountStatus previous, AccountStatus next) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                String jpql = "UPDATE Account a SET a.status = :next WHERE a.accountId = :id "
                        + "AND a.status = :previous AND (:activating = true OR a.role <> :admin)";
                int changed = em.createQuery(jpql)
                        .setParameter("id", id)
                        .setParameter("activating", previous == AccountStatus.PENDING_VERIFICATION)
                        .setParameter("admin", Role.ADMIN)
                        .setParameter("previous", previous)
                        .setParameter("next", next)
                        .executeUpdate();
                tx.commit();
                return changed == 1;
            } finally {
                if (tx.isActive()) tx.rollback();
            }
        }
    }
}
