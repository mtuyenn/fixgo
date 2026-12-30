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

    public void save(Invoice invoice) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(invoice);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public void update(Invoice invoice) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(invoice);
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public Invoice findById(Long invoiceId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            return em.find(Invoice.class, invoiceId);
        } finally {
            em.close();
        }
    }

    public List<Invoice> findAll() {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i ORDER BY i.invoiceId DESC";
            return em.createQuery(jpql, Invoice.class).getResultList();
        } finally {
            em.close();
        }
    }

    public Invoice findByOrderId(Long serviceOrderId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i "
                    + "LEFT JOIN FETCH i.serviceOrder "
                    + "LEFT JOIN FETCH i.payment "
                    + "WHERE i.serviceOrder.serviceOrderId = :orderId";
            List<Invoice> list = em.createQuery(jpql, Invoice.class)
                    .setParameter("orderId", serviceOrderId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }

    public Invoice findByTransactionId(String transactionId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i "
                    + "LEFT JOIN FETCH i.serviceOrder "
                    + "LEFT JOIN FETCH i.payment "
                    + "WHERE i.payment.transactionId = :txnId";
            List<Invoice> list = em.createQuery(jpql, Invoice.class)
                    .setParameter("txnId", transactionId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }

    public List<Invoice> findByCustomerId(Long customerId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i "
                    + "LEFT JOIN FETCH i.serviceOrder "
                    + "LEFT JOIN FETCH i.payment "
                    + "WHERE i.serviceOrder.customer.userId = :customerId "
                    + "ORDER BY i.invoiceId DESC";
            return em.createQuery(jpql, Invoice.class)
                    .setParameter("customerId", customerId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<Invoice> findUnpaidInvoices() {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i "
                    + "LEFT JOIN FETCH i.serviceOrder "
                    + "WHERE i.payment IS NULL "
                    + "ORDER BY i.invoiceId DESC";
            return em.createQuery(jpql, Invoice.class).getResultList();
        } finally {
            em.close();
        }
    }

    // lấy hóa đơn kèm khách hàng, trạng thái xử lý và giao dịch thanh toán để kiểm tra quyền và hiển thị
    public Invoice findByIdWithDetails(Long invoiceId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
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
        } finally {
            em.close();
        }
    }

    public Invoice findByOrderIdWithDetails(Long serviceOrderId) {
        EntityManager em = JpaUtil.getEntityManager();
        try {
            String jpql = "SELECT i FROM Invoice i "
                    + "JOIN FETCH i.serviceOrder o "
                    + "JOIN FETCH o.customer "
                    + "LEFT JOIN FETCH o.processing p "
                    + "LEFT JOIN FETCH p.technician "
                    + "LEFT JOIN FETCH i.payment "
                    + "WHERE o.serviceOrderId = :orderId";
            List<Invoice> list = em.createQuery(jpql, Invoice.class)
                    .setParameter("orderId", serviceOrderId)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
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
