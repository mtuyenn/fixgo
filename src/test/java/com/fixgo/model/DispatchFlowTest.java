package com.fixgo.model;

import com.fixgo.model.dao.ServiceOrderProcessingDAO;
import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.identity.Customer;
import com.fixgo.model.entity.identity.QualificationProfile;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.ApprovalStatus;
import com.fixgo.model.enumeration.AvailabilityStatus;
import com.fixgo.model.enumeration.BookingType;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.service.DispatchService;
import com.fixgo.util.JpaUtil;
import com.fixgo.util.OfferEvents;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class DispatchFlowTest {
    private static final Location BASE = new Location("Quận 1", 10.776, 106.70);

    private static EntityManagerFactory factory;
    private static Field factoryField;
    private static Object originalFactory;
    private static final List<Long> testTechnicians = new ArrayList<>();

    @BeforeAll
    static void openTestDatabase() throws Exception {
        factory = Persistence.createEntityManagerFactory("fixgoPU", Map.of(
                "jakarta.persistence.jdbc.driver", "org.h2.Driver",
                "jakarta.persistence.jdbc.url", "jdbc:h2:mem:dispatch_flow;MODE=PostgreSQL",
                "jakarta.persistence.jdbc.user", "sa",
                "jakarta.persistence.jdbc.password", "",
                "hibernate.hbm2ddl.auto", "create-drop",
                "hibernate.show_sql", "false"
        ));
        factoryField = JpaUtil.class.getDeclaredField("emf");
        factoryField.setAccessible(true);
        originalFactory = factoryField.get(null);
        factoryField.set(null, factory);
    }

    @AfterAll
    static void closeTestDatabase() throws Exception {
        for (Long technicianId : testTechnicians) {
            DispatchService.setCurrentLocation(technicianId, null);
        }
        factoryField.set(null, originalFactory);
        factory.close();
    }

    @Test
    void usesCurrentGpsForDistanceAndRequiresGpsWhenAccepting() {
        Scenario scenario = seed("gps");
        Location distantGps = new Location("Vị trí hiện tại ở xa", 11.05, 106.70);
        DispatchService.setCurrentLocation(scenario.firstId(), distantGps);
        LocalDateTime start = DispatchService.now();
        ServiceOrder order = saveOrder(scenario, start, start.plusHours(1), OrderProcessingStatus.PENDING_ACCEPTANCE);
        long orderId = order.getServiceOrderId();
        try {
            DispatchService.createQueue(order);
            LocalDateTime afterQueueCreated = DispatchService.now();
            assertTrue(DispatchService.findOffers(scenario.firstId(), afterQueueCreated).isEmpty());
            assertEquals(1, DispatchService.findOffers(scenario.secondId(), afterQueueCreated).size());

            DispatchService.setCurrentLocation(scenario.secondId(), null);
            assertTrue(DispatchService.findOffers(scenario.secondId(), afterQueueCreated).isEmpty());
            assertFalse(DispatchService.acceptOrder(orderId, scenario.secondId(), DispatchService.now()));
        } finally {
            DispatchService.removeQueue(orderId);
        }
    }

    @Test
    void retriesNewPendingOrderWhenATechnicianBecomesAvailable() {
        Scenario scenario = seed("database-order");
        DispatchService.setCurrentLocation(scenario.firstId(), null);
        DispatchService.setCurrentLocation(scenario.secondId(), null);
        LocalDateTime now = DispatchService.now().withNano(0);
        ServiceOrder order = saveOrder(scenario, now.minusSeconds(1750), now.plusHours(1),
                OrderProcessingStatus.PENDING_ACCEPTANCE);
        long orderId = order.getServiceOrderId();
        AtomicInteger notifications = new AtomicInteger();
        Runnable listener = () -> {
            notifications.incrementAndGet();
        };
        OfferEvents.subscribe(scenario.firstId(), listener);
        try {
            ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
            DispatchService.createQueue(order);
            assertEquals(OrderProcessingStatus.PENDING_ACCEPTANCE, processingDAO.findByOrderId(orderId).getProcessingStatus());
            DispatchService.processPendingOrders(now);
            assertEquals(OrderProcessingStatus.PENDING_ACCEPTANCE, processingDAO.findByOrderId(orderId).getProcessingStatus());

            DispatchService.setCurrentLocation(scenario.firstId(), BASE);
            notifications.set(0);
            DispatchService.processPendingOrders(now);
            DispatchService.Offer offer = DispatchService.findOffers(scenario.firstId(), now).getFirst();
            assertEquals(orderId, offer.order().getServiceOrderId());
            assertEquals(50, offer.remainingSeconds());
            assertEquals(1, notifications.get());

            DispatchService.processPendingOrders(now.plusSeconds(5));
            assertEquals(1, notifications.get());
            DispatchService.processPendingOrders(now.plusSeconds(50));
            assertTrue(DispatchService.findOffers(scenario.firstId(), now.plusSeconds(50)).isEmpty());
            assertEquals(OrderProcessingStatus.CANCELLED, processingDAO.findByOrderId(orderId).getProcessingStatus());
        } finally {
            OfferEvents.unsubscribe(scenario.firstId(), listener);
            DispatchService.removeQueue(orderId);
        }
    }

    @Test
    void cancelsOrderWithoutTechniciansAtItsDeadline() {
        Scenario scenario = seed("no-technician");
        DispatchService.setCurrentLocation(scenario.firstId(), null);
        DispatchService.setCurrentLocation(scenario.secondId(), null);
        LocalDateTime now = DispatchService.now().withNano(0);
        ServiceOrder order = saveOrder(scenario, now, now.plusHours(1), OrderProcessingStatus.PENDING_ACCEPTANCE);
        Long orderId = order.getServiceOrderId();
        LocalDateTime deadline = order.getProcessing().getAcceptanceDeadline();
        ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();

        DispatchService.createQueue(order);
        DispatchService.processPendingOrders(deadline.minusSeconds(1));
        assertEquals(OrderProcessingStatus.PENDING_ACCEPTANCE, processingDAO.findByOrderId(orderId).getProcessingStatus());

        DispatchService.processPendingOrders(deadline);
        assertEquals(OrderProcessingStatus.CANCELLED, processingDAO.findByOrderId(orderId).getProcessingStatus());
    }

    @Test
    void givesNextTechnicianSixtySecondsEvenWhenListenerIsLate() {
        LocalDateTime start = DispatchService.now().withNano(0);
        Scenario scenario = seed("turn");
        ServiceOrder order = saveOrder(scenario, start.minusSeconds(30), start.plusHours(2),
                OrderProcessingStatus.PENDING_ACCEPTANCE);
        long orderId = order.getServiceOrderId();
        try {
            DispatchService.processPendingOrders(start);

            List<DispatchService.Offer> firstTechnicianOffers =
                    DispatchService.findOffers(scenario.firstId(), start.plusSeconds(59));
            assertEquals(1, firstTechnicianOffers.size());
            DispatchService.Offer firstOffer = firstTechnicianOffers.getFirst();
            assertEquals(1, firstOffer.remainingSeconds());
            assertEquals(0, new BigDecimal("300000").compareTo(firstOffer.laborCost()));
            assertTrue(DispatchService.findOffers(scenario.secondId(), start.plusSeconds(59)).isEmpty());

            LocalDateTime secondTurn = start.plusSeconds(121);
            assertFalse(DispatchService.acceptOrder(orderId, scenario.firstId(), secondTurn));
            DispatchService.processPendingOrders(secondTurn);
            assertTrue(DispatchService.findOffers(scenario.firstId(), secondTurn).isEmpty());
            assertEquals(60, DispatchService.findOffers(scenario.secondId(), secondTurn)
                    .getFirst().remainingSeconds());
        } finally {
            DispatchService.removeQueue(orderId);
        }
    }

    @Test
    void invitesTechnicianWhoMovedOutsideTheRadiusAfterJoiningQueue() {
        LocalDateTime start = DispatchService.now().withNano(0).minusSeconds(70);
        Scenario scenario = seed("turn-gps");
        ServiceOrder order = saveOrder(scenario, start, start.plusHours(1), OrderProcessingStatus.PENDING_ACCEPTANCE);
        long orderId = order.getServiceOrderId();
        AtomicInteger notifications = new AtomicInteger();
        Runnable listener = () -> {
            notifications.incrementAndGet();
        };
        OfferEvents.subscribe(scenario.secondId(), listener);
        try {
            DispatchService.processPendingOrders(start);
            assertEquals(1, DispatchService.findOffers(scenario.firstId(), start).size());
            DispatchService.setCurrentLocation(scenario.secondId(), new Location("Ngoài bán kính", 11.05, 106.70));
            notifications.set(0);

            LocalDateTime nextTurn = start.plusSeconds(60);
            DispatchService.processPendingOrders(nextTurn);
            assertEquals(1, notifications.get());

            LocalDateTime afterNextCheck = nextTurn.plusSeconds(5);
            DispatchService.processPendingOrders(afterNextCheck);
            assertEquals(orderId, DispatchService.findOffers(scenario.secondId(), afterNextCheck)
                    .getFirst().order().getServiceOrderId());
            assertTrue(DispatchService.acceptOrder(orderId, scenario.secondId(), afterNextCheck));
            ServiceOrderProcessing processing = new ServiceOrderProcessingDAO().findByOrderId(orderId);
            assertEquals(OrderProcessingStatus.ACCEPTED, processing.getProcessingStatus());
        } finally {
            OfferEvents.unsubscribe(scenario.secondId(), listener);
            DispatchService.removeQueue(orderId);
        }
    }

    @Test
    void onlyOneRequestCanAcceptAnOrderEvenWithZeroBalance() throws Exception {
        Scenario scenario = seed("accept");
        LocalDateTime start = DispatchService.now();
        ServiceOrder order = saveOrder(scenario, start, start.plusHours(1), OrderProcessingStatus.PENDING_ACCEPTANCE);
        long orderId = order.getServiceOrderId();
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            DispatchService.createQueue(order);
            CountDownLatch startRequests = new CountDownLatch(1);
            Future<Boolean> firstRequest = workers.submit(() -> {
                startRequests.await();
                return DispatchService.acceptOrder(orderId, scenario.firstId(), DispatchService.now());
            });
            Future<Boolean> secondRequest = workers.submit(() -> {
                startRequests.await();
                return DispatchService.acceptOrder(orderId, scenario.firstId(), DispatchService.now());
            });
            startRequests.countDown();

            boolean firstAccepted = firstRequest.get(10, TimeUnit.SECONDS);
            boolean secondAccepted = secondRequest.get(10, TimeUnit.SECONDS);
            assertNotEquals(firstAccepted, secondAccepted);
            ServiceOrderProcessing saved = new ServiceOrderProcessingDAO().findByOrderId(orderId);
            assertEquals(OrderProcessingStatus.ACCEPTED, saved.getProcessingStatus());
            assertEquals(scenario.firstId(), saved.getTechnician().getUserId());
        } finally {
            workers.shutdownNow();
            DispatchService.removeQueue(orderId);
        }
    }

    @Test
    void cancelsOnlyAcceptedOrdersMoreThanThirtyMinutesPastTheAppointment() {
        Scenario scenario = seed("late");
        LocalDateTime now = DispatchService.now().withNano(0);
        long late = saveOrder(scenario, now.minusHours(2), now.minusMinutes(31),
                OrderProcessingStatus.ACCEPTED).getServiceOrderId();
        long boundary = saveOrder(scenario, now.minusHours(2), now.minusMinutes(30),
                OrderProcessingStatus.ACCEPTED).getServiceOrderId();
        long travelling = saveOrder(scenario, now.minusHours(2), now.minusMinutes(31),
                OrderProcessingStatus.ON_THE_WAY).getServiceOrderId();

        DispatchService.cancelLateAcceptedOrders(now);

        ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
        assertEquals(OrderProcessingStatus.CANCELLED, processingDAO.findByOrderId(late).getProcessingStatus());
        assertEquals(OrderProcessingStatus.ACCEPTED, processingDAO.findByOrderId(boundary).getProcessingStatus());
        assertEquals(OrderProcessingStatus.ON_THE_WAY, processingDAO.findByOrderId(travelling).getProcessingStatus());
    }

    @Test
    void countsOnlyTodaysOrdersThatWereNotCancelled() {
        Scenario scenario = seed("today-count");
        LocalDateTime startOfDay = LocalDateTime.of(2026, 12, 20, 0, 0);
        LocalDateTime appointment = startOfDay.plusHours(10);
        saveOrder(scenario, startOfDay.minusMinutes(1), appointment, OrderProcessingStatus.ACCEPTED);
        saveOrder(scenario, startOfDay, appointment, OrderProcessingStatus.ACCEPTED);
        saveOrder(scenario, startOfDay.plusHours(1), appointment, OrderProcessingStatus.CANCELLED);

        ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
        assertEquals(Map.of(scenario.firstId(), 1),
                processingDAO.countOrdersTodayByTechnicians(List.of(scenario.firstId(), scenario.secondId()), startOfDay));
    }

    private Scenario seed(String name) {
        try (EntityManager entityManager = factory.createEntityManager()) {
            entityManager.getTransaction().begin();
            ServiceCategory category = new ServiceCategory("Điện lạnh " + name, "Sửa máy lạnh");
            Service service = new Service("Vệ sinh", new BigDecimal("150000"), 45, category);
            entityManager.persist(category);
            Customer customer = new Customer(null, "Khách thử nghiệm", "0909000001");
            entityManager.persist(customer);
            Technician first = saveTechnician(entityManager, name + "-first", category);
            Technician second = saveTechnician(entityManager, name + "-second", category);
            entityManager.getTransaction().commit();
            for (Technician technician : List.of(first, second)) {
                testTechnicians.add(technician.getUserId());
                DispatchService.setCurrentLocation(technician.getUserId(), BASE);
            }
            return new Scenario(customer.getUserId(), service.getServiceId(), first.getUserId(), second.getUserId());
        }
    }

    private Technician saveTechnician(EntityManager entityManager, String name, ServiceCategory category) {
        Technician technician = new Technician(null, "Thợ thử nghiệm", "0909000002", BASE);
        technician.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
        new Wallet(technician);
        Account account = new Account(name + "@fixgo.test", "test-hash", Role.TECHNICIAN, technician);
        account.setStatus(AccountStatus.ACTIVE);
        entityManager.persist(account);
        QualificationProfile qualification = new QualificationProfile(technician, category, "test.pdf", 2);
        qualification.setApprovalStatus(ApprovalStatus.APPROVED);
        entityManager.persist(qualification);
        return technician;
    }

    private ServiceOrder saveOrder(Scenario scenario, LocalDateTime booking, LocalDateTime appointment,
                                   OrderProcessingStatus status) {
        try (EntityManager entityManager = factory.createEntityManager()) {
            entityManager.getTransaction().begin();
            Customer customer = entityManager.find(Customer.class, scenario.customerId());
            Service service = entityManager.find(Service.class, scenario.serviceId());
            ServiceOrder order = new ServiceOrder(customer, BASE, BookingType.SCHEDULED_BOOKING, appointment, "Thử điều phối");
            order.setBookingTime(booking);
            new ServiceOrderDetail(order, service, service.getUnitPrice(), 2);
            ServiceOrderProcessing processing = new ServiceOrderProcessing(order);
            processing.setProcessingStatus(status);
            if (status == OrderProcessingStatus.PENDING_ACCEPTANCE) {
                processing.setAcceptanceDeadline(DispatchService.acceptanceDeadline(order));
            } else {
                processing.setTechnician(entityManager.find(Technician.class, scenario.firstId()));
            }
            entityManager.persist(order);
            entityManager.getTransaction().commit();
            return order;
        }
    }

    private record Scenario(long customerId, long serviceId, long firstId, long secondId) {
    }
}
