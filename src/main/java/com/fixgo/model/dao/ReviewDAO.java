package com.fixgo.model.dao;

import com.fixgo.model.entity.order.Review;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReviewDAO {

    public record RatingStats(int totalStars, int reviewCount) {
    }

    public void save(Review review) {
        JpaUtil.insert(review);
    }

    public Review findByOrderId(Long serviceOrderId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT r FROM Review r WHERE r.serviceOrder.serviceOrderId = :orderId";
            List<Review> list = em.createQuery(jpql, Review.class)
                    .setParameter("orderId", serviceOrderId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        }
    }

    public Map<Long, RatingStats> findRatingStatsByTechnicians(Collection<Long> technicianIds) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT p.technician.userId, SUM(r.rating), COUNT(r) "
                    + "FROM Review r JOIN r.serviceOrder.processing p "
                    + "WHERE p.technician.userId IN :technicianIds "
                    + "GROUP BY p.technician.userId";
            List<Object[]> ratingRows = em.createQuery(jpql, Object[].class)
                    .setParameter("technicianIds", technicianIds)
                    .getResultList();

            Map<Long, RatingStats> ratings = new HashMap<>();
            for (Object[] row : ratingRows) {
                Long technicianId = (Long) row[0];
                int totalStars = ((Number) row[1]).intValue();
                int reviewCount = ((Number) row[2]).intValue();
                ratings.put(technicianId, new RatingStats(totalStars, reviewCount));
            }
            return ratings;
        }
    }

    // điểm trung bình của mọi đánh giá, chưa có đánh giá nào thì lấy 4.5
    public double getSystemRating() {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT AVG(r.rating) FROM Review r";
            Double average = em.createQuery(jpql, Double.class).getSingleResult();
            if (average == null) {
                return 4.5;
            }
            return average;
        }
    }
}
