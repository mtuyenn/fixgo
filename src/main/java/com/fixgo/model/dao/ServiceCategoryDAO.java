package com.fixgo.model.dao;

import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

import java.util.List;

public class ServiceCategoryDAO {

    public void save(ServiceCategory category) {
        JpaUtil.insert(category);
    }

    public ServiceCategory findById(Long categoryId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.find(ServiceCategory.class, categoryId);
        }
    }

    public List<ServiceCategory> findAll() {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT c FROM ServiceCategory c ORDER BY c.categoryId";
            return em.createQuery(jpql, ServiceCategory.class).getResultList();
        }
    }

    public List<ServiceCategory> findAllWithServices() {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT DISTINCT c FROM ServiceCategory c LEFT JOIN FETCH c.services ORDER BY c.categoryId";
            return em.createQuery(jpql, ServiceCategory.class).getResultList();
        }
    }

    public ServiceCategory findByIdWithServices(Long categoryId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT c FROM ServiceCategory c LEFT JOIN FETCH c.services WHERE c.categoryId = :id";
            List<ServiceCategory> list = em.createQuery(jpql, ServiceCategory.class)
                    .setParameter("id", categoryId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        }
    }

    public boolean deleteIfUnused(Long id) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                ServiceCategory category = em.find(ServiceCategory.class, id, LockModeType.PESSIMISTIC_WRITE);
                if (category == null) throw new EntityNotFoundException();
                Long services = em.createQuery("SELECT COUNT(s) FROM Service s WHERE s.serviceCategory.categoryId = :id",
                        Long.class).setParameter("id", id).getSingleResult();
                Long profiles = em.createQuery("SELECT COUNT(p) FROM QualificationProfile p WHERE p.serviceCategory.categoryId = :id",
                        Long.class).setParameter("id", id).getSingleResult();
                if (services > 0 || profiles > 0) return false;
                em.remove(category);
                tx.commit();
                return true;
            } finally {
                if (tx.isActive()) tx.rollback();
            }
        }
    }

    public void rename(Long id, String name) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                ServiceCategory category = em.find(ServiceCategory.class, id, LockModeType.PESSIMISTIC_WRITE);
                if (category == null) throw new EntityNotFoundException();
                category.setCategoryName(name);
                tx.commit();
            } finally {
                if (tx.isActive()) tx.rollback();
            }
        }
    }
}
