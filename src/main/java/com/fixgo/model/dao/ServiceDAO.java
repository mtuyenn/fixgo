package com.fixgo.model.dao;

import com.fixgo.model.entity.catalog.Service;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.util.List;

public class ServiceDAO {

    public void save(Service service) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(service);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void update(Service service) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(service);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void delete(Long serviceId) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Service service = em.find(Service.class, serviceId);
            if (service != null) {
                em.remove(service);
            }
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public Service findById(Long serviceId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            List<Service> services = em.createQuery("SELECT s FROM Service s JOIN FETCH s.serviceCategory WHERE s.serviceId = :id", Service.class)
                    .setParameter("id", serviceId).getResultList();
            return services.isEmpty() ? null : services.get(0);
        } finally {
            em.close();
        }
    }

    public List<Service> findAll() {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT s FROM Service s LEFT JOIN FETCH s.serviceCategory";
            return em.createQuery(jpql, Service.class).getResultList();
        } finally {
            em.close();
        }
    }

    public List<Service> findByCategoryId(Long categoryId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT s FROM Service s LEFT JOIN FETCH s.serviceCategory "
                    + "WHERE s.serviceCategory.categoryId = :catId";
            return em.createQuery(jpql, Service.class)
                    .setParameter("catId", categoryId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<Service> searchByName(String keyword) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT s FROM Service s LEFT JOIN FETCH s.serviceCategory "
                    + "WHERE LOWER(s.serviceName) LIKE LOWER(:keyword)";
            return em.createQuery(jpql, Service.class)
                    .setParameter("keyword", "%" + keyword + "%")
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public boolean isUsedInOrder(Long serviceId) {
        EntityManager em = JpaUtil.getEntityManager();

        try {
            return isUsedInOrder(em, serviceId);
        } finally {
            em.close();
        }
    }

    public boolean isUsedInOrder(EntityManager em, Long serviceId) {
        String jpql = "SELECT COUNT(d) FROM ServiceOrderDetail d "
                + "WHERE d.service.serviceId = :serviceId";

        Long count = em.createQuery(jpql, Long.class)
                .setParameter("serviceId", serviceId)
                .getSingleResult();

        return count > 0;
    }
}
