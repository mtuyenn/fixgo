package com.fixgo.model;

import com.fixgo.model.dao.AccountDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.dao.ServiceOrderProcessingDAO;
import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.identity.Admin;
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
import com.fixgo.websocket.TechnicianOfferSocket;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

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

import static org.junit.jupiter.api.Assertions.*;

class DispatchFlowTest extends DatabaseTest {
    private final ServiceOrderDAO orders = new ServiceOrderDAO();
    private static final Location BASE = new Location("Quận 1", 10.776, 106.70);

    private static final List<Long> testTechnicians = new ArrayList<>();

    // Đếm thông báo đúng thợ mà không cần khởi động Tomcat.
    private static class TestSocket extends TechnicianOfferSocket {
        int messages;

        TestSocket(Long id) {
            subscribe(id);
        }

        @Override
        protected void sendOffers() {
            messages++;
        }
    }

    @AfterAll
    static void clearLocations() {
        for (Long technicianId : testTechnicians) {
            DispatchService.setCurrentLocation(technicianId, null);
        }
    }

    @Test
    void usesCurrentGpsForDistanceAndRequiresGpsWhenAccepting() {
        Scenario scenario = seed("gps");
        Location distantGps = new Location("Vị trí hiện tại ở xa", 11.05, 106.70);
        DispatchService.setCurrentLocation(scenario.firstId(), distantGps);
        LocalDateTime start = DispatchService.now().minusSeconds(5);
        ServiceOrder order = saveOrder(scenario, start, start.plusHours(1), OrderProcessingStatus.PENDING_ACCEPTANCE);
        long orderId = order.getServiceOrderId();
        try {
            assertTrue(DispatchService.findOffers(scenario.secondId(), start).isEmpty());
            LocalDateTime firstScan = start.plusSeconds(5);
            DispatchService.processPendingOrders(firstScan);
            assertTrue(DispatchService.findOffers(scenario.firstId(), firstScan).isEmpty());
            List<DispatchService.Offer> offers = DispatchService.findOffers(scenario.secondId(), firstScan);
            assertEquals(1, offers.size());
            assertEquals(60, offers.getFirst().remainingSeconds());

            DispatchService.setCurrentLocation(scenario.secondId(), null);
            assertTrue(DispatchService.findOffers(scenario.secondId(), firstScan).isEmpty());
            assertFalse(DispatchService.acceptOrder(orderId, scenario.secondId(), firstScan));
        } finally {
            DispatchService.removeQueue(orderId);
        }
    }

    @Test
    void offersIncludeOnlyCurrentInvitationsStillPendingInDatabase() {
        Scenario scenario = seed("batch");
        LocalDateTime now = DispatchService.now().withNano(0);
        ServiceOrder older = saveOrder(scenario, now.minusMinutes(2), now.plusHours(1),
                OrderProcessingStatus.PENDING_ACCEPTANCE);
        ServiceOrder newer = saveOrder(scenario, now.minusMinutes(1), now.plusHours(2),
                OrderProcessingStatus.PENDING_ACCEPTANCE);
        try {
            DispatchService.processPendingOrders(now);
            List<DispatchService.Offer> offers = DispatchService.findOffers(scenario.firstId(), now);
            assertEquals(List.of(newer.getServiceOrderId(), older.getServiceOrderId()),
                    offers.stream().map(offer -> offer.order().getServiceOrderId()).toList());
            assertEquals(90, offers.getFirst().getRepairMinutes());
            assertEquals("Khách thử nghiệm", offers.getFirst().order().getCustomer().getFullName());
            assertTrue(DispatchService.findOffers(scenario.secondId(), now).isEmpty());

            // Đơn mới đã bị hủy nhưng hàng đợi trong RAM chưa được dọn.
            assertTrue(new ServiceOrderProcessingDAO().cancelIfPending(newer.getServiceOrderId()));
            offers = DispatchService.findOffers(scenario.firstId(), now.plusSeconds(59));
            assertEquals(1, offers.size());
            assertEquals(older.getServiceOrderId(), offers.getFirst().order().getServiceOrderId());
            assertTrue(DispatchService.findOffers(scenario.firstId(), now.plusSeconds(60)).isEmpty());
        } finally {
            DispatchService.removeQueue(older.getServiceOrderId());
            DispatchService.removeQueue(newer.getServiceOrderId());
        }
    }

    @Test
    void loginStillLoadsAccountsWithoutWallets() {
        AccountDAO accounts = new AccountDAO();
        accounts.save(new Account("customer@fixgo.test", "hash", Role.CUSTOMER,
                new Customer(null, "Khách", "0909000003")));
        accounts.save(new Account("admin@fixgo.test", "hash", Role.ADMIN,
                new Admin(null, "Quản trị", "0909000004")));
        accounts.save(new Account("no-wallet@fixgo.test", "hash", Role.TECHNICIAN,
                new Technician(null, "Thợ", "0909000005", BASE)));

        assertInstanceOf(Customer.class, accounts.findByEmail("customer@fixgo.test").getUser());
        assertInstanceOf(Admin.class, accounts.findByEmail("admin@fixgo.test").getUser());
        Technician technician = (Technician) accounts.findByEmail("no-wallet@fixgo.test").getUser();
        assertNull(technician.getWallet());
        assertTrue(accounts.existsByEmail("no-wallet@fixgo.test"));
        assertFalse(accounts.existsByEmail("unknown@fixgo.test"));
    }

    @Test
    void gpsAccountCheckDetectsLockAfterSignIn() {
        Scenario scenario = seed("socket");
        AccountDAO accounts = new AccountDAO();
        Account signedIn = accounts.findByEmail("socket-first@fixgo.test");
        assertTrue(accounts.isActiveTechnician(signedIn));
        Technician technician = (Technician) signedIn.getUser();
        assertEquals(0, BigDecimal.ZERO.compareTo(technician.getWallet().getBalance()));
        assertTrue(DispatchService.isReady(technician));
        DispatchService.setCurrentLocation(scenario.firstId(), null);
        assertFalse(DispatchService.isReady(technician));

        Account saved = accounts.findById(signedIn.getAccountId());
        saved.setStatus(AccountStatus.LOCKED);
        accounts.update(saved);
        assertFalse(accounts.isActiveTechnician(signedIn));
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
        TestSocket socket = new TestSocket(scenario.firstId());
        try {
            DispatchService.processPendingOrders(now);
            assertEquals(OrderProcessingStatus.PENDING_ACCEPTANCE, statusOf(orderId));

            DispatchService.setCurrentLocation(scenario.firstId(), BASE);
            socket.messages = 0;
            DispatchService.processPendingOrders(now);
            DispatchService.Offer offer = DispatchService.findOffers(scenario.firstId(), now).getFirst();
            assertEquals(orderId, offer.order().getServiceOrderId());
            assertEquals(50, offer.remainingSeconds());
            assertEquals(1, socket.messages);

            DispatchService.processPendingOrders(now.plusSeconds(5));
            assertEquals(1, socket.messages);
            DispatchService.processPendingOrders(now.plusSeconds(50));
            assertTrue(DispatchService.findOffers(scenario.firstId(), now.plusSeconds(50)).isEmpty());
            assertEquals(OrderProcessingStatus.CANCELLED, statusOf(orderId));
        } finally {
            socket.removeSubscription();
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

        DispatchService.processPendingOrders(deadline.minusSeconds(1));
        assertEquals(OrderProcessingStatus.PENDING_ACCEPTANCE, statusOf(orderId));

        DispatchService.processPendingOrders(deadline);
        assertEquals(OrderProcessingStatus.CANCELLED, statusOf(orderId));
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
        TestSocket socket = new TestSocket(scenario.secondId());
        try {
            DispatchService.processPendingOrders(start);
            assertEquals(1, DispatchService.findOffers(scenario.firstId(), start).size());
            DispatchService.setCurrentLocation(scenario.secondId(), new Location("Ngoài bán kính", 11.05, 106.70));
            socket.messages = 0;

            LocalDateTime nextTurn = start.plusSeconds(60);
            DispatchService.processPendingOrders(nextTurn);
            assertEquals(1, socket.messages);

            LocalDateTime afterNextCheck = nextTurn.plusSeconds(5);
            DispatchService.processPendingOrders(afterNextCheck);
            assertEquals(orderId, DispatchService.findOffers(scenario.secondId(), afterNextCheck)
                    .getFirst().order().getServiceOrderId());
            assertTrue(DispatchService.acceptOrder(orderId, scenario.secondId(), afterNextCheck));
            assertEquals(OrderProcessingStatus.ACCEPTED, statusOf(orderId));
        } finally {
            socket.removeSubscription();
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
            DispatchService.processPendingOrders(start);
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
            ServiceOrderProcessing saved = orders.findByIdWithDetails(orderId).getProcessing();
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

        assertEquals(OrderProcessingStatus.CANCELLED, statusOf(late));
        assertEquals(OrderProcessingStatus.ACCEPTED, statusOf(boundary));
        assertEquals(OrderProcessingStatus.ON_THE_WAY, statusOf(travelling));
    }

    @Test
    void countsOnlyTodaysOrdersThatWereNotCancelled() {
        Scenario scenario = seed("today-count");
        LocalDateTime startOfDay = LocalDateTime.of(2026, 12, 20, 0, 0);
        LocalDateTime appointment = startOfDay.plusHours(10);
        saveOrder(scenario, startOfDay.minusMinutes(1), appointment, OrderProcessingStatus.ACCEPTED);
        saveOrder(scenario, startOfDay, appointment, OrderProcessingStatus.ACCEPTED);
        saveOrder(scenario, startOfDay.plusHours(1), appointment, OrderProcessingStatus.CANCELLED);
        saveOrder(scenario, startOfDay.plusDays(1), appointment.plusDays(1), OrderProcessingStatus.ACCEPTED);

        ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
        assertEquals(Map.of(scenario.firstId(), 1),
                processingDAO.countOrdersTodayByTechnicians(List.of(scenario.firstId(), scenario.secondId()), startOfDay));
    }

    private Scenario seed(String name) {
        try (EntityManager entityManager = JpaUtil.getEntityManager()) {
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

    private OrderProcessingStatus statusOf(long orderId) {
        return orders.findByIdWithDetails(orderId).getProcessing().getProcessingStatus();
    }

    private ServiceOrder saveOrder(Scenario scenario, LocalDateTime booking, LocalDateTime appointment,
                                   OrderProcessingStatus status) {
        try (EntityManager entityManager = JpaUtil.getEntityManager()) {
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
