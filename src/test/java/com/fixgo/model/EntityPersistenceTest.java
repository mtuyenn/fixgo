package com.fixgo.model;

import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.billing.Payment;
import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.*;
import com.fixgo.model.entity.order.*;
import com.fixgo.model.enumeration.ApprovalStatus;
import com.fixgo.model.enumeration.BookingType;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.model.enumeration.PaymentMethod;
import com.fixgo.model.enumeration.QuotationStatus;
import com.fixgo.model.enumeration.Role;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EntityPersistenceTest {
    private static SessionFactory sessionFactory;
    private Session session;

    @BeforeAll
    static void openDatabase() {
        Configuration configuration = new Configuration();
        Class<?>[] entities = {
                User.class, Account.class, Customer.class, Technician.class, Admin.class,
                QualificationProfile.class, ServiceCategory.class, Service.class,
                ServiceOrder.class, ServiceOrderDetail.class, ServiceOrderProcessing.class,
                Quotation.class, Material.class, Review.class,
                Invoice.class, Payment.class, Wallet.class
        };
        for (Class<?> entity : entities) {
            configuration.addAnnotatedClass(entity);
        }
        configuration.setProperty("hibernate.connection.driver_class", "org.h2.Driver");
        configuration.setProperty("hibernate.connection.url",
                "jdbc:h2:mem:entity_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        configuration.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        sessionFactory = configuration.buildSessionFactory();
    }

    @BeforeEach
    void beginTransaction() {
        session = sessionFactory.openSession();
        session.beginTransaction();
    }

    @AfterEach
    void rollbackTransaction() {
        if (session.getTransaction().isActive()) {
            session.getTransaction().rollback();
        }
        session.close();
    }

    @AfterAll
    static void closeDatabase() {
        sessionFactory.close();
    }

    @Test
    void testSaveOrderAndPayment() {
        ServiceOrder order = persistOrder();
        order.getProcessing().setProcessingStatus(OrderProcessingStatus.COMPLETED);
        Quotation quotation = order.getProcessing().getQuotation();
        quotation.setStatus(QuotationStatus.APPROVED);

        Invoice invoice = new Invoice(order, new BigDecimal("200000"),
                quotation.calculateTotalMaterialCost());
        Payment payment = new Payment("TX-1", invoice.getTotalAmount(),
                PaymentMethod.VNPAY, LocalDateTime.now());
        invoice.setPayment(payment);
        session.persist(invoice);

        Review review = new Review(order, 5, "Rat tot");
        session.persist(review);
        session.flush();

        Long orderId = order.getServiceOrderId();
        Long invoiceId = invoice.getInvoiceId();
        session.clear();

        ServiceOrder savedOrder = session.find(ServiceOrder.class, orderId);
        assertEquals(1, savedOrder.getServiceDetails().size());
        assertSame(savedOrder, savedOrder.getServiceDetails().get(0).getServiceOrder());
        assertSame(savedOrder, savedOrder.getProcessing().getServiceOrder());
        assertEquals(orderId, savedOrder.getProcessing().getServiceOrderId());
        assertEquals(1, savedOrder.getProcessing().getQuotation().getMaterials().size());

        Invoice savedInvoice = session.find(Invoice.class, invoiceId);
        assertEquals(0, new BigDecimal("300000").compareTo(savedInvoice.getTotalAmount()));
        assertEquals("TX-1", savedInvoice.getPayment().getTransactionId());
        assertEquals(PaymentMethod.VNPAY, savedInvoice.getPayment().getPaymentMethod());
        assertEquals(orderId, session.find(Review.class, review.getReviewId()).getServiceOrder().getServiceOrderId());
        assertEquals("Quan 1", savedOrder.getServiceLocation().getAddress());
        assertEquals(10.77, savedOrder.getServiceLocation().getLatitude());
        assertEquals(106.70, savedOrder.getServiceLocation().getLongitude());
        assertNotNull(savedOrder.getProcessing().getAcceptanceDeadline());
    }

    @Test
    void testRemoveMaterialAndOrderDetail() {
        ServiceOrder order = persistOrder();
        Quotation quotation = order.getProcessing().getQuotation();
        Material material = quotation.getMaterials().get(0);
        ServiceOrderDetail firstDetail = order.getServiceDetails().get(0);
        Service extraService = new Service("Sua quat", new BigDecimal("200000"), 90,
                firstDetail.getService().getServiceCategory());
        session.persist(extraService);
        ServiceOrderDetail extraDetail = new ServiceOrderDetail(order, extraService, extraService.getUnitPrice(), 1);
        session.persist(extraDetail);
        session.flush();

        Long materialId = material.getMaterialId();
        Long detailId = firstDetail.getDetailId();
        Long orderId = order.getServiceOrderId();
        Long quotationId = quotation.getQuotationId();
        quotation.removeMaterial(material);
        order.removeServiceDetail(firstDetail);
        session.flush();
        session.clear();

        assertNull(session.find(Material.class, materialId));
        assertNull(session.find(ServiceOrderDetail.class, detailId));
        assertTrue(session.find(Quotation.class, quotationId).getMaterials().isEmpty());
        assertEquals(1, session.find(ServiceOrder.class, orderId).getServiceDetails().size());
    }

    @Test
    void testSaveTechnicianWalletAndRemoveProfile() {
        Technician technician = persistTechnician();
        Long technicianId = technician.getUserId();
        Long walletId = technician.getWallet().getWalletId();
        Long profileId = technician.getQualificationProfiles().get(0).getProfileId();
        session.clear();

        Technician saved = session.find(Technician.class, technicianId);
        assertEquals(walletId, saved.getWallet().getWalletId());
        assertEquals("Quan 3", saved.getBaseLocation().getAddress());
        assertEquals(10.78, saved.getBaseLocation().getLatitude());
        assertEquals(technicianId, saved.getWallet().getTechnician().getUserId());
        assertEquals(1, saved.getQualificationProfiles().size());
        saved.removeQualificationProfile(saved.getQualificationProfiles().get(0));
        session.flush();
        session.clear();

        assertNull(session.find(QualificationProfile.class, profileId));
        assertNotNull(session.find(Wallet.class, walletId));
    }

    @Test
    void testMultipleDetailsForSameServiceCanBeSaved() {
        ServiceOrder order = persistOrder();
        ServiceOrderDetail first = order.getServiceDetails().get(0);
        ServiceOrderDetail second = new ServiceOrderDetail(order, first.getService(),
                new BigDecimal("120000"), 1);
        session.persist(second);
        session.flush();
        Long orderId = order.getServiceOrderId();
        Long firstId = first.getDetailId();
        Long secondId = second.getDetailId();
        session.clear();

        assertNotEquals(firstId, secondId);
        assertEquals(2, session.find(ServiceOrder.class, orderId).getServiceDetails().size());
        assertEquals(0, new BigDecimal("100000").compareTo(
                session.find(ServiceOrderDetail.class, firstId).getUnitPriceAtBooking()));
        assertEquals(0, new BigDecimal("120000").compareTo(
                session.find(ServiceOrderDetail.class, secondId).getUnitPriceAtBooking()));
    }

    @Test
    void testOneProfilePerTechnicianAndCategory() {
        Technician technician = persistTechnician();
        ServiceCategory category = technician.getQualificationProfiles().get(0).getServiceCategory();
        Technician other = new Technician("001200000004", "Tho khac", "0900000004", new Location("Quan 4", 10.78, 106.69));
        new QualificationProfile(other, category, "Chung chi cua tho khac", 5);
        session.persist(other);
        session.flush();
        Long technicianId = technician.getUserId();
        Long otherId = other.getUserId();
        session.clear();

        Technician saved = session.find(Technician.class, technicianId);
        assertEquals(1, saved.getQualificationProfiles().size());
        assertEquals(1, session.find(Technician.class, otherId).getQualificationProfiles().size());
        QualificationProfile duplicate = new QualificationProfile(saved,
                saved.getQualificationProfiles().get(0).getServiceCategory(), "Chung chi khac", 5);
        assertThrows(ConstraintViolationException.class, () -> {
            session.persist(duplicate);
            session.flush();
        });
    }

    @Test
    void testReviewWithoutRatingCannotBeSaved() {
        Review review = new Review();
        review.setServiceOrder(persistOrder());
        review.setReviewedAt(LocalDateTime.now());

        assertThrows(IllegalArgumentException.class, () -> session.persist(review));
    }

    @Test
    void testMaterialWithoutQuantityCannotBeSaved() {
        ServiceOrder order = persistOrder();
        Material material = new Material();
        material.setMaterialName("Gas");
        material.setUnitPrice(new BigDecimal("100000"));
        order.getProcessing().getQuotation().addMaterial(material);

        assertThrows(IllegalArgumentException.class, () -> session.persist(material));
    }

    @Test
    void testMoveServiceToAnotherCategory() {
        ServiceOrder order = persistOrder();
        Service service = order.getServiceDetails().get(0).getService();
        Long serviceId = service.getServiceId();
        Long oldCategoryId = service.getServiceCategory().getCategoryId();
        ServiceCategory newCategory = new ServiceCategory("Gia dung", "Sua thiet bi gia dung");
        session.persist(newCategory);
        service.setServiceCategory(newCategory);
        session.flush();
        Long newCategoryId = newCategory.getCategoryId();
        session.clear();

        assertEquals(newCategoryId, session.find(Service.class, serviceId).getServiceCategory().getCategoryId());
        assertTrue(session.find(ServiceCategory.class, oldCategoryId).getServices().isEmpty());
        assertEquals(1, session.find(ServiceCategory.class, newCategoryId).getServices().size());
    }

    @Test
    void testUpdateCustomerAddresses() {
        Customer customer = new Customer("001200000002", "Nguyen Van A", "0900000002",
                List.of(new Location("Quan 1", 10.77, 106.70)));
        session.persist(customer);
        session.flush();
        Long customerId = customer.getUserId();
        session.clear();

        session.find(Customer.class, customerId).setAddresses(List.of(new Location("Quan 3", 10.78, 106.69)));
        session.flush();
        session.clear();

        List<Location> saved = session.find(Customer.class, customerId).getAddresses();
        assertEquals(1, saved.size());
        assertEquals("Quan 3", saved.get(0).getAddress());
        assertEquals(10.78, saved.get(0).getLatitude());
        assertEquals(106.69, saved.get(0).getLongitude());
    }

    @Test
    void testSaveAccountAlsoSavesUser() {
        Customer customer = new Customer("001200000005", "Nguyen Van C", "0900000005");
        Account account = new Account("c@fixgo.vn", "hash", Role.CUSTOMER, customer);
        session.persist(account);
        session.flush();
        Long accountId = account.getAccountId();
        session.clear();

        assertEquals("Nguyen Van C", session.find(Account.class, accountId).getUser().getFullName());
    }

    @Test
    void testInstantOrderWithLongDescription() {
        ServiceOrder order = persistOrder();
        order.setDescription("a".repeat(1000));
        session.flush();
        Long orderId = order.getServiceOrderId();
        session.clear();

        ServiceOrder saved = session.find(ServiceOrder.class, orderId);
        assertEquals(1000, saved.getDescription().length());
        assertEquals(saved.getBookingTime(), saved.getAppointmentTime());
    }

    private ServiceOrder persistOrder() {
        Customer customer = new Customer("001200000002", "Nguyen Van A", "0900000002");
        session.persist(customer);
        ServiceCategory category = new ServiceCategory("Dien lanh", "Sua chua dien lanh");
        Service service = new Service("Ve sinh", new BigDecimal("100000"), 60, category);
        session.persist(category);

        ServiceOrder order = new ServiceOrder(customer, new Location("Quan 1", 10.77, 106.70),
                BookingType.INSTANT_BOOKING, null, "May lanh hong");
        new ServiceOrderDetail(order, service, service.getUnitPrice(), 2);
        ServiceOrderProcessing processing = new ServiceOrderProcessing(order);
        processing.setAcceptanceDeadline(order.getBookingTime().plusMinutes(3));
        Quotation quotation = new Quotation("Thieu gas", LocalDateTime.now());
        new Material(quotation, "Gas", "kg", new BigDecimal("50000"), 2);
        processing.setQuotation(quotation);
        session.persist(order);
        session.flush();
        return order;
    }

    @Test
    void testSaveProfileApprovedByAdmin() {
        Technician technician = persistTechnician();
        Admin admin = new Admin("001200000009", "Admin Duyet", "0900000009");
        session.persist(admin);
        QualificationProfile profile = technician.getQualificationProfiles().get(0);
        admin.approveProfile(profile, ApprovalStatus.APPROVED);
        session.flush();
        Long profileId = profile.getProfileId();
        Long adminId = admin.getUserId();
        session.clear();

        QualificationProfile saved = session.find(QualificationProfile.class, profileId);
        assertEquals(ApprovalStatus.APPROVED, saved.getApprovalStatus());
        assertEquals(adminId, saved.getApprovedBy().getUserId());
    }

    private Technician persistTechnician() {
        ServiceCategory category = new ServiceCategory("Dien lanh", "Sua chua dien lanh");
        session.persist(category);
        Technician technician = new Technician("001200000003", "Tran Van Tho", "0900000003", new Location("Quan 3", 10.78, 106.69));
        new Wallet(technician);
        new QualificationProfile(technician, category, "Chung chi dien lanh", 3);
        session.persist(technician);
        session.flush();
        return technician;
    }
}
