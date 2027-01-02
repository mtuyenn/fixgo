package com.fixgo.model;

import com.fixgo.model.dao.InvoiceDAO;
import com.fixgo.model.dao.WalletDAO;
import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Customer;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.BookingType;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.model.enumeration.PaymentMethod;
import com.fixgo.service.MyOrderService;
import com.fixgo.service.PaymentService;
import com.fixgo.service.QuotationService;
import com.fixgo.service.QuotationService.MaterialInput;
import com.fixgo.util.JpaUtil;
import com.fixgo.util.VnPayUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

// kiểm thử chức năng lập hóa đơn, thanh toán VNPay (cộng 100% vào ví) và xác nhận thu tiền mặt COD
class PaymentServiceTest extends DatabaseTest {

    private final QuotationService quotationService = new QuotationService();
    private final PaymentService paymentService = new PaymentService();
    private final InvoiceDAO invoiceDAO = new InvoiceDAO();
    private final WalletDAO walletDAO = new WalletDAO();

    @AfterAll
    static void clearCod() {
        PaymentService.clearWaitingCod();
    }

    @BeforeEach
    void resetWaitingCod() {
        PaymentService.clearWaitingCod();
    }

    private record Seed(Long orderId, Long customerId, Long techId) {
    }

    private Seed seedOrderOnTheWay(BigDecimal initialWalletBalance) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        String uid = String.valueOf(System.nanoTime());
        try {
            tx.begin();
            Customer customer = new Customer(
                    "C" + uid.substring(uid.length() - 10),
                    "Khách thử nghiệm",
                    "0909123456"
            );
            em.persist(customer);

            Technician tech = new Technician(
                    "T" + uid.substring(uid.length() - 10),
                    "Thợ thử nghiệm",
                    "0912888333",
                    new Location("Quận 3", 10.78, 106.69)
            );
            Wallet wallet = new Wallet(tech);
            wallet.setBalance(initialWalletBalance);
            em.persist(tech);

            ServiceCategory category = new ServiceCategory("Điện lạnh " + uid, "Sửa máy lạnh");
            Service service = new Service("Vệ sinh máy lạnh", new BigDecimal("150000"), 60, category);
            em.persist(category);

            ServiceOrder order = new ServiceOrder(
                    customer,
                    new Location("Quận 1", 10.77, 106.70),
                    BookingType.INSTANT_BOOKING,
                    null,
                    "Vệ sinh 2 máy"
            );
            new ServiceOrderDetail(order, service, new BigDecimal("150000"), 2);
            ServiceOrderProcessing processing = new ServiceOrderProcessing(order);
            processing.setTechnician(tech);
            processing.setProcessingStatus(OrderProcessingStatus.ON_THE_WAY);
            em.persist(order);
            tx.commit();
            return new Seed(order.getServiceOrderId(), customer.getUserId(), tech.getUserId());
        } finally {
            em.close();
        }
    }

    private void updateOrderStatus(Long orderId, OrderProcessingStatus status) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            ServiceOrderProcessing processing = em.find(ServiceOrderProcessing.class, orderId);
            processing.setProcessingStatus(status);
            tx.commit();
        } finally {
            em.close();
        }
    }

    private Invoice seedCompletedOrderWithInvoice(Seed s) {
        quotationService.approveQuotation(
                s.orderId(),
                s.techId(),
                "Thay tụ quạt",
                List.of(new MaterialInput("Tụ quạt", "cái", new BigDecimal("150000"), 1))
        );
        assertNull(new MyOrderService().completeOrder(s.orderId(), s.techId()));
        return invoiceDAO.findByOrderId(s.orderId());
    }

    // Đi qua đúng luồng hoàn thành của thợ: 300.000 công + 150.000 vật tư = 450.000.
    @Test
    void testCreateInvoiceRequiresCompletedOrderAndApprovedQuotation() {
        Seed s = seedOrderOnTheWay(BigDecimal.ZERO);
        MyOrderService orders = new MyOrderService();
        assertNotNull(orders.completeOrder(s.orderId(), s.techId()));
        assertNull(invoiceDAO.findByOrderId(s.orderId()));

        Invoice created = seedCompletedOrderWithInvoice(s);
        assertNotNull(created.getInvoiceId());
        assertEquals(0, new BigDecimal("300000").compareTo(created.getLaborCost()));
        assertEquals(0, new BigDecimal("150000").compareTo(created.getMaterialCost()));
        assertEquals(0, new BigDecimal("450000").compareTo(created.getTotalAmount()));
        assertNull(created.getPayment());

        assertNotNull(orders.completeOrder(s.orderId(), s.techId()));
        assertEquals(created.getInvoiceId(), invoiceDAO.findByOrderId(s.orderId()).getInvoiceId());
    }

    @Test
    void completeOrderChecksOwnerAndSavesInvoiceOnce() {
        Seed s = seedOrderOnTheWay(BigDecimal.ZERO);
        quotationService.approveQuotation(s.orderId(), s.techId(), "Không thay vật tư", List.of());
        MyOrderService orders = new MyOrderService();
        assertNotNull(orders.completeOrder(s.orderId(), s.customerId()));
        assertNull(invoiceDAO.findByOrderId(s.orderId()));
        assertNull(orders.completeOrder(s.orderId(), s.techId()));
        Invoice invoice = invoiceDAO.findByOrderId(s.orderId());
        assertEquals(0, new BigDecimal("300000").compareTo(invoice.getTotalAmount()));
        assertNotNull(orders.completeOrder(s.orderId(), s.techId()));
        assertEquals(invoice.getInvoiceId(), invoiceDAO.findByOrderId(s.orderId()).getInvoiceId());
    }

    @Test
    void failedInvoiceLeavesOrderInProgress() {
        Seed s = seedOrderOnTheWay(BigDecimal.ZERO);
        // Giả lập đơn đang sửa nhưng thiếu báo giá. Không được lưu riêng trạng thái hoàn thành.
        updateOrderStatus(s.orderId(), OrderProcessingStatus.IN_PROGRESS);
        assertNotNull(new MyOrderService().completeOrder(s.orderId(), s.techId()));
        assertNull(invoiceDAO.findByOrderId(s.orderId()));
        try (EntityManager em = JpaUtil.getEntityManager()) {
            ServiceOrderProcessing processing = em.find(ServiceOrderProcessing.class, s.orderId());
            assertEquals(OrderProcessingStatus.IN_PROGRESS, processing.getProcessingStatus());
        }
    }

    // thanh toán VNPay cộng trọn 100% tiền hóa đơn vào ví thợ đúng một lần (TC15 chống cộng trùng)
    @Test
    void testVnPayPaymentCreditsFullInvoiceToWalletOnce() {
        Seed s = seedOrderOnTheWay(new BigDecimal("100000"));
        Invoice invoice = seedCompletedOrderWithInvoice(s);

        assertThrows(IllegalArgumentException.class,
                () -> paymentService.completeVnPayPayment(
                        invoice.getInvoiceId(), "VNP-WRONG", new BigDecimal("400000")));

        boolean first = paymentService.completeVnPayPayment(
                invoice.getInvoiceId(), "VNP-9901", new BigDecimal("450000"));
        assertTrue(first);

        boolean duplicateSameTxn = paymentService.completeVnPayPayment(
                invoice.getInvoiceId(), "VNP-9901", new BigDecimal("450000"));
        boolean duplicateOtherTxn = paymentService.completeVnPayPayment(
                invoice.getInvoiceId(), "VNP-9902", new BigDecimal("450000"));
        assertFalse(duplicateSameTxn);
        assertFalse(duplicateOtherTxn);

        Invoice paidInvoice = invoiceDAO.findByIdWithDetails(invoice.getInvoiceId());
        assertTrue(PaymentService.isPaid(paidInvoice));
        assertEquals(PaymentMethod.VNPAY, paidInvoice.getPayment().getPaymentMethod());
        assertEquals("VNP-9901", paidInvoice.getPayment().getTransactionId());

        Wallet wallet = walletDAO.findByTechnicianId(s.techId());
        assertEquals(0, new BigDecimal("550000").compareTo(wallet.getBalance()));
    }

    // luồng COD 2 bước: chặn thợ xác nhận khi khách chưa chọn COD, giữ hóa đơn trong danh sách chưa thanh toán khi chờ, và không đổi số dư ví
    @Test
    void testCodTwoStepFlowPreservesUnpaidListAndDoesNotModifyWallet() {
        Seed s = seedOrderOnTheWay(new BigDecimal("200000"));
        Invoice invoice = seedCompletedOrderWithInvoice(s);
        Long invoiceId = invoice.getInvoiceId();

        assertThrows(IllegalStateException.class,
                () -> paymentService.confirmCodByTechnician(invoiceDAO.findByIdWithDetails(invoiceId), s.techId()));
        assertThrows(IllegalStateException.class,
                () -> paymentService.requestCodByCustomer(invoiceDAO.findByIdWithDetails(invoiceId), s.customerId() + 999));

        paymentService.requestCodByCustomer(invoiceDAO.findByIdWithDetails(invoiceId), s.customerId());
        assertTrue(paymentService.isCodWaiting(invoiceId));
        assertNull(invoiceDAO.findByIdWithDetails(invoiceId).getPayment());

        paymentService.cancelCodRequest(invoiceDAO.findByIdWithDetails(invoiceId), s.customerId());
        assertFalse(paymentService.isCodWaiting(invoiceId));

        paymentService.requestCodByCustomer(invoiceDAO.findByIdWithDetails(invoiceId), s.customerId());
        assertThrows(IllegalStateException.class,
                () -> paymentService.confirmCodByTechnician(invoiceDAO.findByIdWithDetails(invoiceId), s.techId() + 999));

        boolean confirmed = paymentService.confirmCodByTechnician(invoiceDAO.findByIdWithDetails(invoiceId), s.techId());
        assertTrue(confirmed);
        assertFalse(paymentService.isCodWaiting(invoiceId));
        assertFalse(paymentService.confirmCodByTechnician(invoiceDAO.findByIdWithDetails(invoiceId), s.techId()));

        Invoice paidInvoice = invoiceDAO.findByIdWithDetails(invoiceId);
        assertTrue(PaymentService.isPaid(paidInvoice));
        assertEquals(PaymentMethod.COD, paidInvoice.getPayment().getPaymentMethod());
        assertEquals("COD-" + invoiceId, paidInvoice.getPayment().getTransactionId());
        assertNotNull(invoiceDAO.findByIdWithDetails(invoiceId).getPayment());

        Wallet wallet = walletDAO.findByTechnicianId(s.techId());
        assertEquals(0, new BigDecimal("200000").compareTo(wallet.getBalance()));
    }

    // đơn đã hủy không được phép hoàn tất thanh toán hóa đơn
    @Test
    void testCancelledOrderCannotCompletePayment() {
        Seed s = seedOrderOnTheWay(BigDecimal.ZERO);
        Invoice invoice = seedCompletedOrderWithInvoice(s);

        updateOrderStatus(s.orderId(), OrderProcessingStatus.CANCELLED);
        assertThrows(IllegalStateException.class,
                () -> paymentService.completeVnPayPayment(
                        invoice.getInvoiceId(), "VNP-CANCEL", new BigDecimal("450000")));

        Wallet wallet = walletDAO.findByTechnicianId(s.techId());
        assertEquals(0, BigDecimal.ZERO.compareTo(wallet.getBalance()));
    }

    // kiểm tra tạo URL, ký HMAC-SHA512 của VNPay và bắt buộc đủ cả vnp_ResponseCode lẫn vnp_TransactionStatus = "00"
    @Test
    void testVnPaySignatureAndStrictTransactionStatus() {
        String payUrl = VnPayUtil.buildPaymentUrl(
                55L, new BigDecimal("450000"), "http://localhost:8080/fixgo/payment/return", "127.0.0.1");
        assertTrue(payUrl.contains("vnp_SecureHash="));

        String txnRef = "INV55T1700000000";
        assertEquals(55L, VnPayUtil.parseInvoiceId(txnRef));
        assertNull(VnPayUtil.parseInvoiceId("WRONG55T123"));

        Map<String, String> callback = new TreeMap<>();
        callback.put("vnp_Amount", "45000000");
        callback.put("vnp_ResponseCode", "00");
        callback.put("vnp_TransactionStatus", "00");
        callback.put("vnp_TxnRef", txnRef);
        callback.put("vnp_SecureHash", signForTest(callback));

        assertTrue(VnPayUtil.isSuccessResponse(callback));
        assertEquals(0, new BigDecimal("450000").compareTo(VnPayUtil.parseVnpAmount(callback.get("vnp_Amount"))));

        // thiếu vnp_TransactionStatus dù chữ ký hợp lệ vẫn phải từ chối
        Map<String, String> missingStatus = new TreeMap<>();
        missingStatus.put("vnp_Amount", "45000000");
        missingStatus.put("vnp_ResponseCode", "00");
        missingStatus.put("vnp_TxnRef", txnRef);
        missingStatus.put("vnp_SecureHash", signForTest(missingStatus));
        assertFalse(VnPayUtil.isSuccessResponse(missingStatus));

        // sửa số tiền làm sai chữ ký
        callback.put("vnp_Amount", "10000000");
        assertFalse(VnPayUtil.isSuccessResponse(callback));
    }

    // ví có 500.000 đ, vừa rút 400.000 đ vừa nhận thanh toán VNPay 450.000 đ đồng thời -> số dư chuẩn 550.000 đ
    @Test
    void testConcurrentVnPayCreditAndWithdrawPreservesExactBalance() throws InterruptedException {
        Seed s = seedOrderOnTheWay(new BigDecimal("500000"));
        Invoice invoice = seedCompletedOrderWithInvoice(s);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        pool.submit(() -> {
            ready.countDown();
            try {
                start.await();
                walletDAO.withdraw(s.techId(), new BigDecimal("400000"));
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        });

        pool.submit(() -> {
            ready.countDown();
            try {
                start.await();
                paymentService.completeVnPayPayment(
                        invoice.getInvoiceId(), "VNP-CONC-1", new BigDecimal("450000"));
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        });

        ready.await();
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));

        Wallet reloaded = walletDAO.findByTechnicianId(s.techId());
        assertEquals(0, new BigDecimal("550000").compareTo(reloaded.getBalance()));
    }

    // hai callback thanh toán đồng thời cho cùng một hóa đơn chỉ được ghi nhận và cộng ví đúng một lần
    @Test
    void testConcurrentPaymentCallbacksOnlyCreditWalletOnce() throws InterruptedException {
        Seed s = seedOrderOnTheWay(new BigDecimal("100000"));
        Invoice invoice = seedCompletedOrderWithInvoice(s);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        for (int i = 1; i <= 2; i++) {
            String txnId = "VNP-RACE-" + i;
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    paymentService.completeVnPayPayment(
                            invoice.getInvoiceId(), txnId, new BigDecimal("450000"));
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        ready.await();
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));

        Wallet reloaded = walletDAO.findByTechnicianId(s.techId());
        assertEquals(0, new BigDecimal("550000").compareTo(reloaded.getBalance()));
    }

    private static String signForTest(Map<String, String> sorted) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : sorted.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(URLEncoder.encode(entry.getKey(), StandardCharsets.US_ASCII));
            sb.append('=');
            sb.append(URLEncoder.encode(entry.getValue(), StandardCharsets.US_ASCII));
        }
        return VnPayUtil.hmacSha512(VnPayUtil.getHashSecret(), sb.toString());
    }
}
