package com.fixgo.model.dao;

import com.fixgo.model.entity.order.Material;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.model.enumeration.QuotationStatus;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

import java.util.List;

public class QuotationDAO {

    public Quotation findByOrderId(Long serviceOrderId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT DISTINCT q FROM ServiceOrderProcessing p "
                    + "JOIN p.quotation q "
                    + "LEFT JOIN FETCH q.materials "
                    + "WHERE p.serviceOrderId = :orderId";
            List<Quotation> list = em.createQuery(jpql, Quotation.class)
                    .setParameter("orderId", serviceOrderId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        }
    }

    // lưu báo giá kèm vật tư và chuyển trạng thái đơn trong một transaction (chỉ cho phép chốt một lần)
    public Quotation saveForOrder(Long serviceOrderId, Long technicianId, Quotation quotation,
                                  OrderProcessingStatus nextOrderStatus) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            ServiceOrderProcessing processing = em.find(
                    ServiceOrderProcessing.class, serviceOrderId, LockModeType.PESSIMISTIC_WRITE);
            if (processing == null) {
                throw new IllegalArgumentException("Không tìm thấy đơn dịch vụ #" + serviceOrderId);
            }
            if (processing.getTechnician() == null
                    || !processing.getTechnician().getUserId().equals(technicianId)) {
                throw new IllegalStateException("Thợ không phụ trách đơn dịch vụ này");
            }
            if (processing.getProcessingStatus() != OrderProcessingStatus.ON_THE_WAY) {
                throw new IllegalStateException("Chỉ được chốt báo giá khi đơn đang ở bước khảo sát tại nhà");
            }

            Quotation target = processing.getQuotation();
            if (target != null && target.getStatus() != QuotationStatus.PENDING_APPROVAL) {
                throw new IllegalStateException("Báo giá của đơn này đã được chốt, không thể thay đổi");
            }

            if (target == null) {
                target = quotation;
                em.persist(target);
                processing.setQuotation(target);
            } else {
                target.setInspectionDescription(quotation.getInspectionDescription());
                target.setCreatedAt(quotation.getCreatedAt());
                target.setStatus(quotation.getStatus());
                target.getMaterials().clear();
                for (Material item : quotation.getMaterials()) {
                    new Material(target, item.getMaterialName(), item.getUnit(),
                            item.getUnitPrice(), item.getQuantity());
                }
            }

            processing.setProcessingStatus(nextOrderStatus);
            tx.commit();
            return target;
        } catch (RuntimeException e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }
}
