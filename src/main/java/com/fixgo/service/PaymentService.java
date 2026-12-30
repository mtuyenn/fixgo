package com.fixgo.service;

import com.fixgo.model.dao.InvoiceDAO;
import com.fixgo.model.dao.QuotationDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.model.enumeration.PaymentMethod;
import com.fixgo.model.enumeration.QuotationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// nghiệp vụ lập hóa đơn và thanh toán (VNPay cộng 100% vào ví thợ, COD thợ xác nhận thu tiền mặt)
public class PaymentService {

    // lưu tạm trong bộ nhớ các hóa đơn khách đã chọn COD và đang chờ thợ bấm xác nhận đã thu
    private static final Map<Long, LocalDateTime> waitingCodInvoices = new ConcurrentHashMap<>();

    private final InvoiceDAO invoiceDAO = new InvoiceDAO();
    private final ServiceOrderDAO serviceOrderDAO = new ServiceOrderDAO();
    private final QuotationDAO quotationDAO = new QuotationDAO();

    // hóa đơn đã gắn bản ghi Payment nghĩa là đã thanh toán xong
    public static boolean isPaid(Invoice invoice) {
        return invoice != null && invoice.getPayment() != null;
    }

    public boolean isCodWaiting(Long invoiceId) {
        return invoiceId != null && waitingCodInvoices.containsKey(invoiceId);
    }

    public static void clearWaitingCod() {
        waitingCodInvoices.clear();
    }

    // lập hóa đơn sau khi thợ hoàn thành sửa chữa và đơn đã có báo giá được duyệt
    public Invoice createInvoiceForOrder(Long orderId) {
        Invoice existing = invoiceDAO.findByOrderIdWithDetails(orderId);
        if (existing != null) {
            return existing;
        }

        ServiceOrder order = serviceOrderDAO.findByIdWithDetails(orderId);
        if (order == null || order.getProcessing() == null) {
            throw new IllegalArgumentException("Không tìm thấy đơn dịch vụ #" + orderId);
        }

        ServiceOrderProcessing processing = order.getProcessing();
        if (processing.getProcessingStatus() != OrderProcessingStatus.COMPLETED) {
            throw new IllegalStateException("Chỉ lập hóa đơn cho đơn dịch vụ đã hoàn thành");
        }

        Quotation quotation = processing.getQuotation();
        if (quotation == null || quotation.getStatus() != QuotationStatus.APPROVED) {
            throw new IllegalStateException("Đơn dịch vụ chưa có báo giá được duyệt");
        }

        Quotation fullQuotation = quotationDAO.findByIdWithMaterials(quotation.getQuotationId());
        BigDecimal laborCost = order.calculateLaborCost();
        BigDecimal materialCost = (fullQuotation != null)
                ? fullQuotation.calculateTotalMaterialCost()
                : BigDecimal.ZERO;
        if (laborCost.add(materialCost).signum() <= 0) {
            throw new IllegalStateException("Tổng tiền hóa đơn phải lớn hơn 0");
        }

        Invoice invoice = new Invoice(order, laborCost, materialCost);
        invoiceDAO.save(invoice);
        return invoiceDAO.findByIdWithDetails(invoice.getInvoiceId());
    }

    // bước 1 COD: khách bấm chọn thanh toán tiền mặt, chờ thợ xác nhận đã thu
    public void requestCodByCustomer(Long invoiceId, Long customerId) {
        Invoice invoice = invoiceDAO.findByIdWithDetails(invoiceId);
        if (invoice == null) {
            throw new IllegalArgumentException("Không tìm thấy hóa đơn #" + invoiceId);
        }
        if (!invoice.getServiceOrder().getCustomer().getUserId().equals(customerId)) {
            throw new IllegalStateException("Bạn không có quyền thanh toán hóa đơn này");
        }
        if (isPaid(invoice)) {
            throw new IllegalStateException("Hóa đơn này đã được thanh toán");
        }
        ServiceOrderProcessing processing = invoice.getServiceOrder().getProcessing();
        if (processing == null || processing.getProcessingStatus() != OrderProcessingStatus.COMPLETED) {
            throw new IllegalStateException("Đơn dịch vụ chưa ở trạng thái hoàn thành để thanh toán");
        }
        waitingCodInvoices.put(invoiceId, LocalDateTime.now());
    }

    // khách hủy trạng thái chờ COD để đổi sang phương thức thanh toán khác
    public void cancelCodRequest(Long invoiceId, Long customerId) {
        Invoice invoice = invoiceDAO.findByIdWithDetails(invoiceId);
        if (invoice == null) {
            throw new IllegalArgumentException("Không tìm thấy hóa đơn #" + invoiceId);
        }
        if (!invoice.getServiceOrder().getCustomer().getUserId().equals(customerId)) {
            throw new IllegalStateException("Bạn không có quyền thao tác trên hóa đơn này");
        }
        if (!isPaid(invoice)) {
            waitingCodInvoices.remove(invoiceId);
        }
    }

    // bước 2 COD: thợ xác nhận đã nhận đủ tiền mặt từ khách (không cộng hay trừ ví điện tử)
    public boolean confirmCodByTechnician(Long invoiceId, Long technicianId) {
        Invoice invoice = invoiceDAO.findByIdWithDetails(invoiceId);
        if (invoice == null) {
            throw new IllegalArgumentException("Không tìm thấy hóa đơn #" + invoiceId);
        }

        ServiceOrderProcessing processing = invoice.getServiceOrder().getProcessing();
        if (processing == null
                || processing.getTechnician() == null
                || !processing.getTechnician().getUserId().equals(technicianId)) {
            throw new IllegalStateException("Thợ không phụ trách đơn dịch vụ của hóa đơn này");
        }
        if (processing.getProcessingStatus() != OrderProcessingStatus.COMPLETED) {
            throw new IllegalStateException("Đơn dịch vụ chưa hoàn thành hoặc đã bị hủy");
        }
        if (isPaid(invoice)) {
            waitingCodInvoices.remove(invoiceId);
            return false;
        }
        if (!isCodWaiting(invoiceId)) {
            throw new IllegalStateException("Khách hàng chưa chọn thanh toán tiền mặt cho hóa đơn này");
        }

        boolean completed = invoiceDAO.completePayment(
                invoiceId, "COD-" + invoiceId, invoice.getTotalAmount(), PaymentMethod.COD);
        waitingCodInvoices.remove(invoiceId);
        return completed;
    }

    // xác nhận giao dịch VNPay thành công và cộng 100% tiền hóa đơn vào ví thợ trong một transaction
    public boolean completeVnPayPayment(Long invoiceId, String transactionId, BigDecimal paidAmount) {
        Invoice invoice = invoiceDAO.findByIdWithDetails(invoiceId);
        if (invoice == null) {
            throw new IllegalArgumentException("Không tìm thấy hóa đơn #" + invoiceId);
        }
        boolean completed = invoiceDAO.completePayment(
                invoiceId, transactionId, paidAmount, PaymentMethod.VNPAY);
        waitingCodInvoices.remove(invoiceId);
        return completed;
    }

    public Invoice findById(Long invoiceId) {
        return invoiceDAO.findByIdWithDetails(invoiceId);
    }

    public Invoice findByOrderId(Long orderId) {
        return invoiceDAO.findByOrderIdWithDetails(orderId);
    }
}
