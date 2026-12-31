package com.fixgo.model.dao;

import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.billing.Payment;
import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.model.enumeration.PaymentMethod;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class InvoiceDAO {

    private final WalletDAO walletDAO = new WalletDAO();

    public void save(EntityManager em, Invoice invoice) {
        em.persist(invoice);
    }

    public Invoice findByOrderId(Long orderId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return findByOrderId(em, orderId);
        }
    }

    public Invoice findByOrderId(EntityManager em, Long orderId) {
        String jpql = "SELECT i FROM Invoice i JOIN FETCH i.serviceOrder o "
                + "LEFT JOIN FETCH i.payment WHERE o.serviceOrderId = :orderId";
        List<Invoice> list = em.createQuery(jpql, Invoice.class)
                .setParameter("orderId", orderId)
                .getResultList();
        return list.isEmpty() ? null : list.get(0);
    }

    // lấy hóa đơn kèm khách hàng, trạng thái xử lý và giao dịch thanh toán để kiểm tra quyền và hiển thị
    public Invoice findByIdWithDetails(Long invoiceId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            String jpql = "SELECT i FROM Invoice i "
                    + "JOIN FETCH i.serviceOrder o "
                    + "JOIN FETCH o.customer "
                    + "LEFT JOIN FETCH o.processing p "
                    + "LEFT JOIN FETCH p.technician "
                    + "LEFT JOIN FETCH i.payment "
                    + "WHERE i.invoiceId = :id";
            List<Invoice> list = em.createQuery(jpql, Invoice.class)
                    .setParameter("id", invoiceId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        }
    }

    // khóa hóa đơn để ghi nhận thanh toán đúng một lần; nếu là VNPay thì cộng 100% tiền hóa đơn vào ví thợ
    public boolean completePayment(Long invoiceId, String transactionId,
                                   BigDecimal paidAmount, PaymentMethod method) {
        if (transactionId == null || transactionId.isBlank() || method == null) {
            throw new IllegalArgumentException("Thông tin giao dịch thanh toán không hợp lệ");
        }
        String cleanTxnId = transactionId.trim();

        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Invoice invoice = em.find(Invoice.class, invoiceId, LockModeType.PESSIMISTIC_WRITE);
            if (invoice == null) {
                throw new IllegalArgumentException("Không tìm thấy hóa đơn #" + invoiceId);
            }
            em.refresh(invoice, LockModeType.PESSIMISTIC_WRITE);
            if (invoice.getPayment() != null || em.find(Payment.class, cleanTxnId) != null) {
                tx.commit();
                return false;
            }

            ServiceOrderProcessing processing = invoice.getServiceOrder().getProcessing();
            if (processing == null
                    || processing.getProcessingStatus() != OrderProcessingStatus.COMPLETED
                    || processing.getTechnician() == null) {
                throw new IllegalStateException("Đơn dịch vụ chưa hoàn thành hoặc đã bị hủy");
            }
            if (paidAmount == null || invoice.getTotalAmount().compareTo(paidAmount) != 0) {
                throw new IllegalArgumentException("Số tiền thanh toán không khớp hóa đơn");
            }

            Payment payment = new Payment(cleanTxnId, invoice.getTotalAmount(), method, LocalDateTime.now());
            em.persist(payment);
            invoice.setPayment(payment);

            if (method == PaymentMethod.VNPAY) {
                Wallet wallet = walletDAO.lockAndRefresh(em, processing.getTechnician().getUserId());
                wallet.addFunds(invoice.getTotalAmount());
            }

            tx.commit();
            return true;
        } catch (RuntimeException e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }
}
