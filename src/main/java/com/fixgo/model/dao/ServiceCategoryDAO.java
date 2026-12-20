package com.fixgo.model.dao;

import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.util.List;

public class ServiceCategoryDAO {

    public void save(ServiceCategory category) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(category);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void update(ServiceCategory category) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(category);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void delete(Long categoryId) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            ServiceCategory category = em.find(ServiceCategory.class, categoryId);
            if (category != null) {
                em.remove(category);
            }
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public ServiceCategory findById(Long categoryId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            return em.find(ServiceCategory.class, categoryId);
        } finally {
            em.close();
        }
    }

    public List<ServiceCategory> findAll() {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT c FROM ServiceCategory c ORDER BY c.categoryId";
            return em.createQuery(jpql, ServiceCategory.class).getResultList();
        } finally {
            em.close();
        }
    }

    public List<ServiceCategory> findAllWithServices() {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT DISTINCT c FROM ServiceCategory c LEFT JOIN FETCH c.services ORDER BY c.categoryId";
            return em.createQuery(jpql, ServiceCategory.class).getResultList();
        } finally {
            em.close();
        }
    }

    public ServiceCategory findByIdWithServices(Long categoryId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT c FROM ServiceCategory c LEFT JOIN FETCH c.services WHERE c.categoryId = :id";
            List<ServiceCategory> list = em.createQuery(jpql, ServiceCategory.class)
                    .setParameter("id", categoryId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }
}
