package com.fixgo.model;

import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.identity.Customer;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.service.BookingService;
import com.fixgo.service.BookingService.BookingForms;
import com.fixgo.service.BookingService.BookingRequest;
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
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

// Kiểm thử gửi lại form đặt đơn khi bước tạo hàng chờ điều phối lỗi.
class BookingServiceTest {
    private static EntityManagerFactory testEmf;

    @BeforeAll
    static void initH2() throws Exception {
        Map<String, Object> props = new HashMap<>();
        props.put("jakarta.persistence.jdbc.driver", "org.h2.Driver");
        props.put("jakarta.persistence.jdbc.url",
                "jdbc:h2:mem:fixgo_booking_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=5000");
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

    private record Seed(Long accountId, Long serviceId) {
    }

    private Seed seedCustomerAndService() {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();

            Customer customer = new Customer();
            customer.setFullName("Khach Dat Don");
            customer.setPhoneNumber("0901234567");
            customer.setNationalId("079200001234");
            customer.getAddresses().add(new Location("123 Le Loi", 10.77, 106.70));
            em.persist(customer);

            Account account = new Account("booking-retry@fixgo.test", "hashed-pw", Role.CUSTOMER, customer);
            account.setStatus(AccountStatus.ACTIVE);
            em.persist(account);

            ServiceCategory category = new ServiceCategory("Dien dan dung", "Sua chua dien");
            em.persist(category);

            Service service = new Service("Sua o cam", new BigDecimal("150000"), 30, category);
            em.persist(service);

            tx.commit();
            return new Seed(account.getAccountId(), service.getServiceId());
        } finally {
            if (tx.isActive()) {
                tx.rollback();
            }
            em.close();
        }
    }

    @Test
    void resubmitAfterDispatchFailureReusesSavedOrderAndRetriesQueueOnly() {
        Seed seed = seedCustomerAndService();
        AtomicInteger queueAttempts = new AtomicInteger(0);

        BookingService service = new BookingService(order -> {
            assertNotNull(order.getServiceOrderId());
            assertFalse(order.getServiceDetails().isEmpty());
            assertNotNull(order.getServiceDetails().get(0).getService().getServiceCategory().getCategoryId());
            if (queueAttempts.incrementAndGet() == 1) {
                throw new IllegalStateException("Loi dieu phoi gia lap lan dau");
            }
        });

        BookingForms forms = new BookingForms();
        String token = forms.open(seed.accountId(), seed.serviceId());
        BookingRequest request = new BookingRequest(
                new String[]{String.valueOf(seed.serviceId())},
                new String[]{"1"},
                new String[]{"150000"},
                "pin",
                "123 Le Loi, Quan 1",
                "10.77",
                "106.70",
                "INSTANT_BOOKING",
                null,
                null
        );

        // Lần 1: lưu đơn thành công, nhưng bước tạo hàng chờ điều phối báo lỗi.
        assertThrows(IllegalStateException.class,
                () -> service.submit(seed.accountId(), forms, token, request));
        assertEquals(1, queueAttempts.get());

        // Lần 2: gửi lại cùng form -> dùng đúng mã đơn đã lưu và thử lại điều phối thành công.
        long orderId = service.submit(seed.accountId(), forms, token, request);
        assertEquals(2, queueAttempts.get());

        // Lần 3: gửi lại thêm lần nữa -> trả về cùng mã đơn, không tạo hàng chờ lại.
        long repeatedOrderId = service.submit(seed.accountId(), forms, token, request);
        assertEquals(orderId, repeatedOrderId);
        assertEquals(2, queueAttempts.get());

        // Xác nhận chỉ có đúng 1 đơn trong CSDL.
        try (EntityManager em = JpaUtil.getEntityManager()) {
            Long orderCount = em.createQuery("SELECT COUNT(o) FROM ServiceOrder o", Long.class)
                    .getSingleResult();
            assertEquals(1L, orderCount);
        }
    }
}
