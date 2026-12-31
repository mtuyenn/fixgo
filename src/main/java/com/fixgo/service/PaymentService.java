package com.fixgo.service;

import com.fixgo.model.dao.InvoiceDAO;
import com.fixgo.model.dao.ServiceOrderProcessingDAO;
import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.model.enumeration.PaymentMethod;
import com.fixgo.model.enumeration.QuotationStatus;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.math.BigDecimal;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// nghiệp vụ lập hóa đơn và thanh toán (VNPay cộng 100% vào ví thợ, COD thợ xác nhận thu tiền mặt)
public class PaymentService {

    // lưu tạm trong bộ nhớ các hóa đơn khách đã chọn COD và đang chờ thợ bấm xác nhận đã thu
    private static final Set<Long> waitingCodInvoices = ConcurrentHashMap.newKeySet();

    private final InvoiceDAO invoiceDAO = new InvoiceDAO();
    private final ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();

    // hóa đơn đã gắn bản ghi Payment nghĩa là đã thanh toán xong
    public static boolean isPaid(Invoice invoice) {
        return invoice != null && invoice.getPayment() != null;
    }

    public boolean isCodWaiting(Long invoiceId) {
        return invoiceId != null && waitingCodInvoices.contains(invoiceId);
    }

    public static void clearWaitingCod() {
        waitingCodInvoices.clear();
    }

    // Khi thợ bấm Hoàn thành, đổi trạng thái và lập hóa đơn trong cùng giao dịch.
    void createInvoiceForOrder(Long orderId, Long technicianId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                ServiceOrderProcessing processing = processingDAO.lockProcessing(em, orderId);
                if (processing == null) {
                    throw new IllegalArgumentException("Không tìm thấy đơn dịch vụ #" + orderId);
                }
                if (technicianId == null || processing.getTechnician() == null
                        || !technicianId.equals(processing.getTechnician().getUserId())) {
                    throw new IllegalStateException("Bạn không phụ trách đơn này.");
                }
                if (processing.getProcessingStatus() != OrderProcessingStatus.IN_PROGRESS) {
                    throw new IllegalStateException("Chỉ có thể bấm Hoàn thành khi đơn đang ở trạng thái Đang sửa chữa.");
                }
                processing.setProcessingStatus(OrderProcessingStatus.COMPLETED);
                if (invoiceDAO.findByOrderId(em, orderId) == null) {
                    issueInvoice(em, processing);
                }
                tx.commit();
            } finally {
                if (tx.isActive()) tx.rollback();
            }
        }
    }

    private void issueInvoice(EntityManager em, ServiceOrderProcessing processing) {
        Quotation quotation = processing.getQuotation();
        if (quotation == null || quotation.getStatus() != QuotationStatus.APPROVED) {
            throw new IllegalStateException("Đơn dịch vụ chưa có báo giá được duyệt");
        }
        ServiceOrder order = processing.getServiceOrder();
        Invoice invoice = new Invoice(order, order.calculateLaborCost(), quotation.calculateTotalMaterialCost());
        if (invoice.getTotalAmount().signum() <= 0) {
            throw new IllegalStateException("Tổng tiền hóa đơn phải lớn hơn 0");
        }
        invoiceDAO.save(em, invoice);
    }

    public static void checkCompleted(Invoice invoice) {
        ServiceOrderProcessing job = invoice.getServiceOrder().getProcessing();
        if (job == null || job.getProcessingStatus() != OrderProcessingStatus.COMPLETED) {
            throw new IllegalStateException("Đơn dịch vụ chưa ở trạng thái hoàn thành để thanh toán.");
        }
    }

    public void requestCodByCustomer(Invoice invoice, Long customerId) {
        if (!invoice.getServiceOrder().belongsToCustomer(customerId)) {
            throw new IllegalStateException("Bạn không có quyền thanh toán hóa đơn này");
        }
        if (isPaid(invoice)) throw new IllegalStateException("Hóa đơn này đã được thanh toán");
        checkCompleted(invoice);
        waitingCodInvoices.add(invoice.getInvoiceId());
    }

    public void cancelCodRequest(Invoice invoice, Long customerId) {
        if (!invoice.getServiceOrder().belongsToCustomer(customerId)) {
            throw new IllegalStateException("Bạn không có quyền thao tác trên hóa đơn này");
        }
        waitingCodInvoices.remove(invoice.getInvoiceId());
    }

    public boolean confirmCodByTechnician(Invoice invoice, Long technicianId) {
        if (!invoice.getServiceOrder().assignedTo(technicianId)) {
            throw new IllegalStateException("Thợ không phụ trách đơn dịch vụ của hóa đơn này");
        }
        checkCompleted(invoice);
        Long id = invoice.getInvoiceId();
        if (isPaid(invoice)) {
            waitingCodInvoices.remove(id);
            return false;
        }
        if (!isCodWaiting(id)) {
            throw new IllegalStateException("Khách hàng chưa chọn thanh toán tiền mặt cho hóa đơn này");
        }
        boolean completed = invoiceDAO.completePayment(id, "COD-" + id, invoice.getTotalAmount(), PaymentMethod.COD);
        waitingCodInvoices.remove(id);
        return completed;
    }

    // xác nhận giao dịch VNPay thành công và cộng 100% tiền hóa đơn vào ví thợ trong một transaction
    public boolean completeVnPayPayment(Long invoiceId, String transactionId, BigDecimal paidAmount) {
        boolean completed = invoiceDAO.completePayment(
                invoiceId, transactionId, paidAmount, PaymentMethod.VNPAY);
        waitingCodInvoices.remove(invoiceId);
        return completed;
    }
}
