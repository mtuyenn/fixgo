package com.fixgo.util;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.Map;

public class JpaUtil {
    private static EntityManagerFactory emf;

    private JpaUtil() {
    }

    // Tomcat dùng cấu hình trong persistence.xml. Khi chạy test, JUnit truyền cấu hình H2.
    public static void init(Map<String, String> properties) {
        emf = Persistence.createEntityManagerFactory("fixgoPU", properties);
    }

    public static EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    public static void shutdown() {
        if (emf != null) emf.close();
    }

    // Chỉ dùng cho thao tác ghi một đối tượng. Nghiệp vụ nhiều bước dùng giao dịch riêng.
    public static void insert(Object entity) {
        write(entity, true);
    }

    public static void update(Object entity) {
        write(entity, false);
    }

    private static void write(Object entity, boolean insert) {
        try (EntityManager em = getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                if (insert) {
                    em.persist(entity);
                } else {
                    em.merge(entity);
                }
                tx.commit();
            } finally {
                if (tx.isActive()) tx.rollback();
            }
        }
    }
}
