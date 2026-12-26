package com.fixgo.model;

import com.fixgo.controller.QuotationServlet;
import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Customer;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.BookingType;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.model.enumeration.QuotationStatus;
import com.fixgo.service.QuotationService;
import com.fixgo.service.QuotationService.MaterialInput;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Persistence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

// kiểm thử chức năng lập, chốt duyệt và từ chối báo giá vật tư tại nhà
class QuotationServiceTest {

    private static EntityManagerFactory testEmf;

    private final QuotationService quotationService = new QuotationService();

    @BeforeAll
    static void initH2() throws Exception {
        Map<String, Object> props = new HashMap<>();
        props.put("jakarta.persistence.jdbc.driver", "org.h2.Driver");
        props.put("jakarta.persistence.jdbc.url",
                "jdbc:h2:mem:fixgo_quotation_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=5000");
        props.put("jakarta.persistence.jdbc.user", "sa");
        props.put("jakarta.persistence.jdbc.password", "");
        props.put("hibernate.hbm2ddl.auto", "create-drop");
        props.put("hibernate.show_sql", "false");
        testEmf = Persistence.createEntityManagerFactory("fixgoPU", props);

        Field emfField = JpaUtil.class.getDeclaredField("emf");
        emfField.setAccessible(true);
        emfField.set(null, testEmf);
    }

    @AfterAll
    static void closeH2() throws Exception {
        Field emfField = JpaUtil.class.getDeclaredField("emf");
        emfField.setAccessible(true);
        emfField.set(null, null);
        if (testEmf != null && testEmf.isOpen()) {
            testEmf.close();
        }
    }

    private record Seed(Long orderId, Long customerId, Long techId) {
    }

    private Seed seedOrderOnTheWay() {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        String uid = String.valueOf(System.nanoTime());
        try {
            tx.begin();
            Customer customer = new Customer("C" + uid.substring(uid.length() - 10), "Khách thử nghiệm", "0909123456");
            em.persist(customer);

            Technician tech = new Technician("T" + uid.substring(uid.length() - 10), "Thợ thử nghiệm",
                    "0912888333", new Location("Quận 3", 10.78, 106.69));
            new Wallet(tech);
            em.persist(tech);

            ServiceCategory category = new ServiceCategory("Điện lạnh " + uid, "Sửa máy lạnh");
            Service service = new Service("Vệ sinh máy lạnh", new BigDecimal("150000"), 60, category);
            em.persist(category);

            ServiceOrder order = new ServiceOrder(customer, new Location("Quận 1", 10.77, 106.70),
                    BookingType.INSTANT_BOOKING, null, "Vệ sinh 2 máy");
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

    // thợ phụ trách chốt duyệt báo giá -> lưu vật tư APPROVED, chuyển sang IN_PROGRESS và chặn thợ lạ
    @Test
    void testApproveQuotationMovesOrderInProgressAndChecksOwnership() {
        Seed s = seedOrderOnTheWay();
        List<MaterialInput> materials = List.of(
                new MaterialInput("Tụ quạt", "cái", new BigDecimal("120000"), 1),
                new MaterialInput("Ống thoát nước", "mét", new BigDecimal("15000"), 2)
        );

        assertThrows(IllegalStateException.class,
                () -> quotationService.approveQuotation(s.orderId(), s.techId() + 999, "Khảo sát", materials));

        Quotation saved = quotationService.approveQuotation(s.orderId(), s.techId(), "Dàn lạnh bám bụi", materials);
        assertEquals(QuotationStatus.APPROVED, saved.getStatus());

        Quotation loaded = quotationService.findByOrderId(s.orderId());
        assertEquals(2, loaded.getMaterials().size());
        assertEquals(0, new BigDecimal("150000").compareTo(loaded.calculateTotalMaterialCost()));

        EntityManager em = JpaUtil.getEntityManager();
        ServiceOrderProcessing processing = em.find(ServiceOrderProcessing.class, s.orderId());
        assertEquals(OrderProcessingStatus.IN_PROGRESS, processing.getProcessingStatus());
        em.close();
    }

    // đã chốt báo giá rồi thì không được sửa lại giá hoặc bấm từ chối hủy đơn
    @Test
    void testCannotModifyOrRejectAfterQuotationFinalized() {
        Seed s = seedOrderOnTheWay();
        quotationService.approveQuotation(s.orderId(), s.techId(), "Khảo sát ban đầu",
                List.of(new MaterialInput("Tụ quạt", "cái", new BigDecimal("150000"), 1)));

        List<MaterialInput> modified = List.of(
                new MaterialInput("Bo mạch", "cái", new BigDecimal("300000"), 1)
        );
        assertThrows(IllegalStateException.class,
                () -> quotationService.approveQuotation(s.orderId(), s.techId(), "Đổi giá", modified));
        assertThrows(IllegalStateException.class,
                () -> quotationService.rejectQuotation(s.orderId(), s.techId(), "Từ chối sau khi đã duyệt"));

        Quotation loaded = quotationService.findByOrderId(s.orderId());
        assertEquals(QuotationStatus.APPROVED, loaded.getStatus());
        assertEquals(0, new BigDecimal("150000").compareTo(loaded.calculateTotalMaterialCost()));
    }

    // khách không đồng ý báo giá -> chốt REJECTED, chuyển đơn sang CANCELLED và chặn duyệt lại
    @Test
    void testRejectQuotationCancelsOrder() {
        Seed s = seedOrderOnTheWay();
        Quotation rejected = quotationService.rejectQuotation(s.orderId(), s.techId(), "Khách không đồng ý thay linh kiện");
        assertEquals(QuotationStatus.REJECTED, rejected.getStatus());

        assertThrows(IllegalStateException.class,
                () -> quotationService.approveQuotation(s.orderId(), s.techId(), "Duyệt lại", List.of()));

        EntityManager em = JpaUtil.getEntityManager();
        ServiceOrderProcessing processing = em.find(ServiceOrderProcessing.class, s.orderId());
        assertEquals(OrderProcessingStatus.CANCELLED, processing.getProcessingStatus());
        em.close();
    }

    // trường hợp không phát sinh vật tư thay thế (0 đ) vẫn chốt duyệt bình thường
    @Test
    void testApproveQuotationWithoutMaterials() {
        Seed s = seedOrderOnTheWay();
        Quotation saved = quotationService.approveQuotation(s.orderId(), s.techId(), "Chỉ vệ sinh, không thay linh kiện", List.of());
        assertEquals(QuotationStatus.APPROVED, saved.getStatus());

        Quotation loaded = quotationService.findByOrderId(s.orderId());
        assertTrue(loaded.getMaterials().isEmpty());
        assertEquals(0, BigDecimal.ZERO.compareTo(loaded.calculateTotalMaterialCost()));
    }

    // hai yêu cầu chốt báo giá gửi đồng thời trên cùng một đơn thì chỉ đúng một yêu cầu thành công
    @Test
    void testConcurrentQuotationSubmissionAllowsOnlyOneDecision() throws InterruptedException {
        Seed s = seedOrderOnTheWay();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);

        pool.submit(() -> {
            ready.countDown();
            try {
                start.await();
                quotationService.approveQuotation(s.orderId(), s.techId(), "Duyệt", List.of());
                successCount.incrementAndGet();
            } catch (Exception e) {
                failCount.incrementAndGet();
            }
        });
        pool.submit(() -> {
            ready.countDown();
            try {
                start.await();
                quotationService.rejectQuotation(s.orderId(), s.techId(), "Từ chối");
                successCount.incrementAndGet();
            } catch (Exception e) {
                failCount.incrementAndGet();
            }
        });

        ready.await();
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));

        assertEquals(1, successCount.get());
        assertEquals(1, failCount.get());
    }

    // kiểm tra dữ liệu đầu vào: chặn mô tả quá 1000 ký tự, đơn giá/số lượng <= 0 và xác nhận ServiceOrder.calculateLaborCost
    @Test
    void testValidationBoundsAndLaborCost() {
        Seed s = seedOrderOnTheWay();

        EntityManager em = JpaUtil.getEntityManager();
        ServiceOrder order = em.find(ServiceOrder.class, s.orderId());
        assertEquals(0, new BigDecimal("300000").compareTo(order.calculateLaborCost()));
        em.close();

        String longDesc = "a".repeat(1001);
        assertThrows(IllegalArgumentException.class,
                () -> quotationService.approveQuotation(s.orderId(), s.techId(), longDesc, List.of()));

        assertThrows(IllegalArgumentException.class,
                () -> quotationService.approveQuotation(s.orderId(), s.techId(), "Khảo sát",
                        List.of(new MaterialInput("Tụ quạt", "cái", BigDecimal.ZERO, 1))));
    }

    // kiểm tra đọc đơn giá vật tư có phần thập phân 150000.00 không bị nhân 100
    @Test
    void testParseDecimalPreservesScale() {
        BigDecimal parsed = QuotationServlet.parseDecimal("150000.00");
        assertNotNull(parsed);
        assertEquals(0, new BigDecimal("150000").compareTo(parsed));
        assertNull(QuotationServlet.parseDecimal("abc"));
        assertNull(QuotationServlet.parseDecimal("   "));
    }
}
