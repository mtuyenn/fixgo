package com.fixgo.model;

import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Customer;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.service.BookingService;
import com.fixgo.service.BookingService.BookingForm;
import com.fixgo.service.BookingService.BookingRequest;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class BookingServiceTest extends DatabaseTest {

    private record Seed(Long customerId, Long serviceId) {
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

            ServiceCategory category = new ServiceCategory("Dien dan dung", "Sua chua dien");
            em.persist(category);

            Service service = new Service("Sua o cam", new BigDecimal("150000"), 30, category);
            em.persist(service);

            tx.commit();
            return new Seed(customer.getUserId(), service.getServiceId());
        } finally {
            if (tx.isActive()) {
                tx.rollback();
            }
            em.close();
        }
    }

    @Test
    void resubmitKeepsOnePendingOrderForListener() {
        Seed seed = seedCustomerAndService();
        BookingService service = new BookingService();
        BookingForm form = new BookingForm(seed.customerId(), seed.serviceId());
        String token = form.getToken();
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

        // Khách khác không được gửi lại form của chủ đơn.
        assertThrows(BookingService.ExpiredForm.class,
                () -> service.submit(seed.customerId() + 1, form, token, request));

        long orderId = service.submit(seed.customerId(), form, token, request);
        assertEquals(orderId, service.submit(seed.customerId(), form, token, request));
        try (EntityManager em = JpaUtil.getEntityManager()) {
            ServiceOrder order = em.find(ServiceOrder.class, orderId);
            assertEquals(OrderProcessingStatus.PENDING_ACCEPTANCE, order.getProcessing().getProcessingStatus());
            assertEquals(order.getBookingTime().plusMinutes(10), order.getProcessing().getAcceptanceDeadline());
            assertEquals(seed.serviceId(), order.getServiceDetails().getFirst().getService().getServiceId());
            Long orderCount = em.createQuery("SELECT COUNT(o) FROM ServiceOrder o", Long.class)
                    .getSingleResult();
            assertEquals(1L, orderCount);
        }

        // Khi mở lại cùng dịch vụ, session thay form cũ bằng form mới.
        BookingForm latest = new BookingForm(seed.customerId(), seed.serviceId());
        assertThrows(BookingService.ExpiredForm.class,
                () -> service.submit(seed.customerId(), latest, token, request));
        assertNotEquals(orderId, service.submit(seed.customerId(), latest, latest.getToken(), request));
    }
}
