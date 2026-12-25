package com.fixgo.service;

import com.fixgo.model.dao.CustomerDAO;
import com.fixgo.model.dao.InvoiceDAO;
import com.fixgo.model.dao.QuotationDAO;
import com.fixgo.model.dao.ServiceCategoryDAO;
import com.fixgo.model.dao.ServiceDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.dao.ServiceOrderProcessingDAO;
import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.identity.Customer;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.util.JpaUtil;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class OrderPageService {
    private static final DateTimeFormatter APPOINTMENT_FORMAT = DateTimeFormatter.ofPattern("HH:mm · dd/MM/uuuu");
    private final ServiceDAO serviceDAO = new ServiceDAO();
    private final ServiceCategoryDAO categoryDAO = new ServiceCategoryDAO();
    private final CustomerDAO customerDAO = new CustomerDAO();
    private final ServiceOrderDAO orderDAO = new ServiceOrderDAO();
    private final ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
    private final QuotationDAO quotationDAO = new QuotationDAO();
    private final InvoiceDAO invoiceDAO = new InvoiceDAO();
    private final CustomerOrderListService orderListService = new CustomerOrderListService();

    public Map<String, Object> bookingForm(long customerId, long serviceId) {
        Service selected = serviceDAO.findById(serviceId);
        if (selected == null) {
            return null;
        }
        Customer customer = customerDAO.findByIdWithAddresses(customerId);
        Long categoryId = (Long) JpaUtil.getEmFactory().getPersistenceUnitUtil()
                .getIdentifier(selected.getServiceCategory());
        ServiceCategory category = categoryDAO.findByIdWithServices(categoryId);

        var attributes = new HashMap<String, Object>();
        attributes.put("selectedService", selected);
        attributes.put("savedAddresses", customer == null ? List.of() : customer.getAddresses());
        attributes.put("groupServices", groupServices(selected, category));
        if (category != null) {
            attributes.put("selectedCategoryName", CatalogService.categoryLabel(category));
        }
        return attributes;
    }

    public Map<String, Object> createdOrder(long customerId, long orderId) {
        ServiceOrder order = orderDAO.findByIdWithDetails(orderId);
        if (order == null || !order.getCustomer().getUserId().equals(customerId)) {
            return null;
        }
        return Map.of(
                "createdOrder", order,
                "orderCode", CustomerOrderListService.formatOrderCode(order.getServiceOrderId()),
                "appointment", order.getAppointmentTime().format(APPOINTMENT_FORMAT),
                "laborCost", order.calculateLaborCost()
        );
    }

    public Map<String, Object> orderList(long customerId, String keyword, String selectedPeriod,
                                         String fromValue, String toValue) {
        String query = Objects.toString(keyword, "").strip();
        String from = Objects.toString(fromValue, "");
        String to = Objects.toString(toValue, "");
        String period = Objects.toString(selectedPeriod, from.isBlank() && to.isBlank() ? "all" : "custom");
        var attributes = new HashMap<String, Object>(Map.of(
                "listQuery", query, "listFrom", from, "listTo", to, "listPeriod", period, "orderListPage", true
        ));
        try {
            attributes.put("orderRows", orderListService.list(customerId, query, period, from, to));
        } catch (IllegalArgumentException e) {
            attributes.put("listError", e.getMessage());
        }
        return attributes;
    }

    public Map<String, Object> orderDetail(long customerId, long orderId) {
        ServiceOrder order = orderDAO.findByIdWithDetails(orderId);
        if (order == null || !order.getCustomer().getUserId().equals(customerId)) {
            return null;
        }
        Quotation quotation = quotationDAO.findByOrderId(orderId);
        Invoice invoice = invoiceDAO.findByOrderId(orderId);
        BigDecimal laborCost = order.calculateLaborCost();
        BigDecimal materialCost = quotation != null ? quotation.calculateTotalMaterialCost() : BigDecimal.ZERO;
        BigDecimal totalAmount = laborCost.add(materialCost);
        OrderProcessingStatus status = order.getProcessing() == null ? null : order.getProcessing().getProcessingStatus();
        boolean canCancel = status == OrderProcessingStatus.PENDING_ACCEPTANCE
                || status == OrderProcessingStatus.ACCEPTED;

        var attributes = new HashMap<String, Object>();
        attributes.put("order", order);
        attributes.put("orderCode", CustomerOrderListService.formatOrderCode(order.getServiceOrderId()));
        attributes.put("appointment", order.getAppointmentTime().format(APPOINTMENT_FORMAT));
        attributes.put("bookingTime", order.getBookingTime().format(APPOINTMENT_FORMAT));
        attributes.put("statusLabel", CustomerOrderListService.statusLabel(status));
        attributes.put("canCancel", canCancel);
        attributes.put("laborCost", laborCost);
        attributes.put("materialCost", materialCost);
        attributes.put("totalAmount", totalAmount);
        if (quotation != null) {
            attributes.put("quotation", quotation);
        }
        if (invoice != null) {
            attributes.put("invoice", invoice);
        }
        return attributes;
    }

    public Boolean cancelOrder(long customerId, long orderId) {
        ServiceOrder order = orderDAO.findByIdWithDetails(orderId);
        if (order == null || !order.getCustomer().getUserId().equals(customerId)) {
            return null;
        }
        boolean cancelled = processingDAO.cancelByCustomer(orderId);
        if (cancelled) {
            DispatchService.removeQueue(orderId);
        }
        return cancelled;
    }

    // Đặt dịch vụ đã chọn ở đầu form.
    private List<Service> groupServices(Service selected, ServiceCategory category) {
        var services = new ArrayList<Service>();
        services.add(selected);
        if (category != null) {
            for (Service service : category.getServices()) {
                if (!service.getServiceId().equals(selected.getServiceId())) {
                    services.add(service);
                }
            }
        }
        return services;
    }
}
