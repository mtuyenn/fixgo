package com.fixgo.model.dao;

import com.fixgo.model.entity.order.Review;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.util.List;

public class ReviewDAO {

    public void save(Review review) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(review);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void update(Review review) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(review);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void delete(Long reviewId) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Review review = em.find(Review.class, reviewId);
            if (review != null) {
                em.remove(review);
            }
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public Review findById(Long reviewId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            return em.find(Review.class, reviewId);
        } finally {
            em.close();
        }
    }

    public Review findByOrderId(Long serviceOrderId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT r FROM Review r WHERE r.serviceOrder.serviceOrderId = :orderId";
            List<Review> list = em.createQuery(jpql, Review.class)
                    .setParameter("orderId", serviceOrderId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }

    public List<Review> findByTechnicianId(Long technicianId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT r FROM Review r "
                    + "WHERE r.serviceOrder.processing.technician.userId = :techId "
                    + "ORDER BY r.reviewedAt DESC";
            return em.createQuery(jpql, Review.class)
                    .setParameter("techId", technicianId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public Double getAverageRatingByTechnician(Long technicianId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT AVG(r.rating) FROM Review r "
                    + "WHERE r.serviceOrder.processing.technician.userId = :techId";
            return em.createQuery(jpql, Double.class)
                    .setParameter("techId", technicianId)
                    .getSingleResult();
        } finally {
            em.close();
        }
    }

    public long countByTechnicianId(Long technicianId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT COUNT(r) FROM Review r "
                    + "WHERE r.serviceOrder.processing.technician.userId = :techId";
            Long count = em.createQuery(jpql, Long.class)
                    .setParameter("techId", technicianId)
                    .getSingleResult();
            return count != null ? count : 0L;
        } finally {
            em.close();
        }
    }

    // điểm trung bình của mọi đánh giá, chưa có đánh giá nào thì lấy 4.5
    public double getSystemRating() {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT AVG(r.rating) FROM Review r";
            Double average = em.createQuery(jpql, Double.class).getSingleResult();
            if (average == null) {
                return 4.5;
            }
            return average;
        } finally {
            em.close();
        }
    }
}
