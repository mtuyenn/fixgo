package com.fixgo.model.dao;

import com.fixgo.model.entity.identity.Customer;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.util.List;

public class CustomerDAO {

    public void save(Customer customer) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(customer);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void update(Customer customer) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(customer);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void delete(Long userId) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Customer customer = em.find(Customer.class, userId);
            if (customer != null) {
                em.remove(customer);
            }
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public Customer findById(Long userId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            return em.find(Customer.class, userId);
        } finally {
            em.close();
        }
    }

    public List<Customer> findAll() {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT c FROM Customer c";
            return em.createQuery(jpql, Customer.class).getResultList();
        } finally {
            em.close();
        }
    }

    public Customer findByIdWithAddresses(Long userId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT c FROM Customer c LEFT JOIN FETCH c.addresses WHERE c.userId = :userId";
            List<Customer> list = em.createQuery(jpql, Customer.class)
                    .setParameter("userId", userId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }

    public Customer findByPhoneNumber(String phoneNumber) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT c FROM Customer c WHERE c.phoneNumber = :phone";
            List<Customer> list = em.createQuery(jpql, Customer.class)
                    .setParameter("phone", phoneNumber)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }
}
