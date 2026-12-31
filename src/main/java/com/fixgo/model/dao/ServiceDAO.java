package com.fixgo.model.dao;

import com.fixgo.model.entity.catalog.Service;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

import java.util.List;

public class ServiceDAO {

    public boolean isUsedInOrder(EntityManager em, Long serviceId) {
        return em.createQuery("SELECT COUNT(d) FROM ServiceOrderDetail d WHERE d.service.serviceId = :id", Long.class)
                .setParameter("id", serviceId).getSingleResult() > 0;
    }

    public void save(Service service) {
        JpaUtil.insert(service);
    }

    public void update(Service service) {
        JpaUtil.update(service);
    }

    public Service findById(Long serviceId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT s FROM Service s JOIN FETCH s.serviceCategory c "
                    + "JOIN FETCH c.services WHERE s.serviceId = :id";
            List<Service> services = em.createQuery(jpql, Service.class).setParameter("id", serviceId).getResultList();
            return services.isEmpty() ? null : services.get(0);
        }
    }

    // Trang quản trị cần quay lại đúng nhóm cả khi dịch vụ không xóa được.
    public record DeleteResult(Long categoryId, boolean deleted) {}

    public DeleteResult deleteIfUnused(Long id) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                Service service = em.find(Service.class, id, LockModeType.PESSIMISTIC_WRITE);
                if (service == null) throw new EntityNotFoundException();
                Long used = em.createQuery("SELECT COUNT(d) FROM ServiceOrderDetail d WHERE d.service.serviceId = :id",
                        Long.class).setParameter("id", id).getSingleResult();
                Long categoryId = service.getServiceCategory().getCategoryId();
                if (used == 0) em.remove(service);
                tx.commit();
                return new DeleteResult(categoryId, used == 0);
            } finally {
                if (tx.isActive()) tx.rollback();
            }
        }
    }
}
