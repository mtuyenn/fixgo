package com.fixgo.model;

import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.billing.Payment;
import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.*;
import com.fixgo.model.entity.order.*;
import com.fixgo.model.enumeration.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ModelBusinessLogicTest {

    @Test
    void calculatesLaborCostUsingPricesAtBooking() {
        ServiceOrder order = new ServiceOrder();
        assertEquals(BigDecimal.ZERO, order.calculateLaborCost());

        ServiceCategory category = new ServiceCategory("Dien lanh", "Sua chua");
        Service cleaning = new Service("Ve sinh", new BigDecimal("150000"), 45, category);
        Service maintenance = new Service("Bao duong", new BigDecimal("90000"), 30, category);
        new ServiceOrderDetail(order, cleaning, cleaning.getUnitPrice(), 2);
        new ServiceOrderDetail(order, maintenance, maintenance.getUnitPrice(), 1);

        cleaning.setUnitPrice(new BigDecimal("200000"));

        assertEquals(new BigDecimal("390000"), order.calculateLaborCost());
    }

    @Test
    void testWalletAddAndDeductFunds() {
        Technician technician = new Technician("001200000003", "Tran Van Tho", "0900000003", new Location("Quan 3", 10.78, 106.69));
        Wallet wallet = new Wallet(technician);
        wallet.addFunds(new BigDecimal("100000"));
        wallet.addFunds(new BigDecimal("50000"));
        assertEquals(0, new BigDecimal("150000").compareTo(wallet.getBalance()));

        wallet.deductFunds(new BigDecimal("30000"));
        assertEquals(0, new BigDecimal("120000").compareTo(wallet.getBalance()));

        assertThrows(IllegalArgumentException.class, () -> wallet.addFunds(BigDecimal.ZERO));
        assertThrows(IllegalStateException.class, () -> wallet.deductFunds(new BigDecimal("200000")));
        assertThrows(IllegalArgumentException.class, () -> wallet.setBalance(new BigDecimal("-1")));
        assertThrows(IllegalArgumentException.class, () -> wallet.setBalance(null));
        assertSame(wallet, technician.getWallet());
    }

    @Test
    void testQuotationCalculateTotalMaterialCost() {
        Quotation quotation = new Quotation(
                "Thieu gas va hong tu", LocalDateTime.now()
        );
        Material gas = new Material(quotation, "Gas R32", "kg", new BigDecimal("150000"), 2);
        Material capacitor = new Material(quotation, "Tu dien", "cai", new BigDecimal("85000"), 1);

        assertEquals(0, new BigDecimal("385000").compareTo(quotation.calculateTotalMaterialCost()));
        quotation.addMaterial(gas);
        assertEquals(2, quotation.getMaterials().size());

        Quotation other = new Quotation("Khao sat khac", LocalDateTime.now());
        assertThrows(IllegalStateException.class, () -> other.addMaterial(gas));
        assertSame(quotation, gas.getQuotation());
        assertTrue(other.getMaterials().isEmpty());

        quotation.removeMaterial(capacitor);
        assertNull(capacitor.getQuotation());
        assertEquals(0, new BigDecimal("300000").compareTo(quotation.calculateTotalMaterialCost()));
    }

    @Test
    void testAdminApproveProfile() {
        Admin admin = new Admin("001200000001", "Admin FixGo", "0900000001");
        Technician technician = new Technician("001200000003", "Tran Van Tho", "0900000003", new Location("Quan 3", 10.78, 106.69));
        ServiceCategory category = new ServiceCategory("Dien lanh", "Sua chua dien lanh");
        QualificationProfile profile = new QualificationProfile(technician, category, "Chung chi dien lanh", 3);

        admin.approveProfile(profile, ApprovalStatus.APPROVED);
        assertEquals(ApprovalStatus.APPROVED, profile.getApprovalStatus());
        assertSame(admin, profile.getApprovedBy());
    }

    @Test
    void testLocationValidation() {
        Location location = new Location("Quan 1", 10.77, 106.70);
        assertEquals("Quan 1", location.getAddress());
        assertThrows(IllegalArgumentException.class, () -> new Location(" ", 10.77, 106.70));
        assertThrows(IllegalArgumentException.class, () -> new Location("Quan 1", 91.0, 106.70));
        assertThrows(IllegalArgumentException.class, () -> new Location("Quan 1", 10.77, -181.0));
        assertThrows(IllegalArgumentException.class, () -> new Location("Quan 1", null, 106.70));
        assertThrows(IllegalArgumentException.class,
                () -> new ServiceOrder(new Customer("001", "Khach", "0901"), null,
                        BookingType.INSTANT_BOOKING, null, "Khong co vi tri"));
    }

    @Test
    void testAccountCustomerAndTechnician() {
        List<Location> addresses = List.of(new Location("Quan 1", 10.77, 106.70));
        Customer customer = new Customer("001200000002", "Nguyen Van A", "0900000002", addresses);
        customer.getAddresses().add(new Location("Quan 2", 10.78, 106.75));
        customer.updateInfo("Nguyen Van An", "0909999999");

        Account account = new Account("a@fixgo.vn", "oldHash", Role.CUSTOMER, customer);
        account.changePassword("newHash");

        assertEquals("newHash", account.getPasswordHash());
        assertEquals("Nguyen Van An", customer.getFullName());
        assertEquals(AccountStatus.PENDING_VERIFICATION, account.getStatus());
        assertEquals(1, addresses.size());
        assertEquals(2, customer.getAddresses().size());

        Technician tech = new Technician("001200000003", "Tran Van Tho", "0900000003",
                new Location("Quan 3", 10.78, 106.69));
        assertEquals("Quan 3", tech.getBaseLocation().getAddress());
        assertEquals(AvailabilityStatus.UNAVAILABLE, tech.getAvailabilityStatus());
        assertTrue(tech.getQualificationProfiles().isEmpty());
        assertNull(tech.getWallet());
        tech.updateStatus(AvailabilityStatus.AVAILABLE);
        assertEquals(AvailabilityStatus.AVAILABLE, tech.getAvailabilityStatus());
    }

    @Test
    void testReviewRatingRange() {
        ServiceOrder order = createOrder();
        Review review = new Review(order, 5, "Rat tot");
        assertEquals(5, review.getRating());
        assertThrows(IllegalArgumentException.class, () -> review.setRating(0));
        assertThrows(IllegalArgumentException.class, () -> review.setRating(6));
    }

    @Test
    void testProcessingAndWalletCannotBeShared() {
        ServiceOrder order = createOrder();
        ServiceOrderProcessing processing = new ServiceOrderProcessing(order);
        assertSame(processing, order.getProcessing());
        assertSame(order, processing.getServiceOrder());
        assertEquals(OrderProcessingStatus.PENDING_ACCEPTANCE, processing.getProcessingStatus());

        ServiceOrder otherOrder = createOrder();
        assertThrows(IllegalStateException.class, () -> otherOrder.setProcessing(processing));
        assertNull(otherOrder.getProcessing());
        assertSame(order, processing.getServiceOrder());
        ServiceOrderProcessing otherProcessing = new ServiceOrderProcessing();
        otherOrder.setProcessing(otherProcessing);
        assertSame(otherOrder, otherProcessing.getServiceOrder());
        assertThrows(IllegalStateException.class, () -> new ServiceOrderProcessing(order));
        assertSame(processing, order.getProcessing());

        Technician first = new Technician("001", "Tho A", "0901", new Location("Quan 1", 10.78, 106.69));
        Technician second = new Technician("002", "Tho B", "0902", new Location("Quan 2", 10.78, 106.69));
        Wallet wallet = new Wallet();
        first.setWallet(wallet);
        assertSame(first, wallet.getTechnician());
        assertThrows(IllegalStateException.class, () -> second.setWallet(wallet));
        assertNull(second.getWallet());
        assertSame(first, wallet.getTechnician());
    }

    @Test
    void testInvoiceTotalAndInvalidCosts() {
        Invoice invoice = new Invoice(createOrder(), new BigDecimal("200000"), new BigDecimal("85000"));
        assertEquals(0, new BigDecimal("285000").compareTo(invoice.getTotalAmount()));
        assertNull(invoice.getPayment());

        invoice.updateCosts(new BigDecimal("300000"), BigDecimal.ZERO);
        assertEquals(0, new BigDecimal("300000").compareTo(invoice.getTotalAmount()));
        assertThrows(IllegalArgumentException.class,
                () -> invoice.updateCosts(new BigDecimal("-1"), BigDecimal.ZERO));
        assertEquals(0, new BigDecimal("300000").compareTo(invoice.getTotalAmount()));
    }

    @Test
    void testInvalidMaterialAndServiceData() {
        Quotation quotation = new Quotation("Khao sat", LocalDateTime.now());
        assertThrows(IllegalArgumentException.class,
                () -> new Material(quotation, "Gas", "kg", new BigDecimal("100"), -1));
        assertThrows(IllegalArgumentException.class,
                () -> new Material(quotation, "Gas", "kg", BigDecimal.ZERO, 1));
        assertTrue(quotation.getMaterials().isEmpty());

        ServiceCategory category = new ServiceCategory("Dien lanh", "Sua chua");
        assertThrows(IllegalArgumentException.class,
                () -> new Service("Ve sinh", new BigDecimal("100"), 0, category));
        assertTrue(category.getServices().isEmpty());
    }

    @Test
    void testPaymentAndRequiredArguments() {
        Payment payment = new Payment("TX-1", new BigDecimal("100"),
                PaymentMethod.VNPAY, LocalDateTime.now());
        assertEquals(PaymentMethod.VNPAY, payment.getPaymentMethod());

        assertThrows(IllegalArgumentException.class,
                () -> new Payment("TX-1", BigDecimal.ZERO, PaymentMethod.VNPAY, LocalDateTime.now()));
        assertThrows(IllegalArgumentException.class,
                () -> new Payment(" ", new BigDecimal("100"), PaymentMethod.COD, LocalDateTime.now()));
        assertThrows(IllegalArgumentException.class,
                () -> new Payment("TX-1", new BigDecimal("100"), null, LocalDateTime.now()));

        Customer customer = new Customer("001", "Khach", "0901");
        Account account = new Account("khach@fixgo.vn", "hash", Role.CUSTOMER, customer);
        assertThrows(IllegalArgumentException.class, () -> account.changePassword(" "));
        assertEquals("hash", account.getPasswordHash());
    }

    private ServiceOrder createOrder() {
        Customer customer = new Customer("001200000002", "Nguyen Van A", "0900000002");
        return new ServiceOrder(customer, new Location("Quan 1", 10.77, 106.70),
                BookingType.INSTANT_BOOKING, null, "Can sua may lanh");
    }
}
