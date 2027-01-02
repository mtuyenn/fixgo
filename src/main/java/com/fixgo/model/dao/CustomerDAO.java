package com.fixgo.model.dao;

import com.fixgo.model.entity.identity.Customer;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;

import java.util.List;

public class CustomerDAO {

    public void update(Customer customer) {
        JpaUtil.update(customer);
    }

    public Customer findById(EntityManager em, Long userId) {
        return em.find(Customer.class, userId);
    }

    public Customer findByIdWithAddresses(Long userId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT c FROM Customer c LEFT JOIN FETCH c.addresses WHERE c.userId = :userId";
            List<Customer> list = em.createQuery(jpql, Customer.class)
                    .setParameter("userId", userId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        }
    }
}
