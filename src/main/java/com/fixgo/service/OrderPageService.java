package com.fixgo.service;

import com.fixgo.model.dao.InvoiceDAO;
import com.fixgo.model.dao.QuotationDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.dao.ServiceOrderProcessingDAO;
import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.enumeration.OrderProcessingStatus;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class OrderPageService {
    private static final DateTimeFormatter APPOINTMENT_FORMAT = DateTimeFormatter.ofPattern("HH:mm · dd/MM/uuuu");
    private final ServiceOrderDAO orderDAO = new ServiceOrderDAO();
    private final ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
    private final QuotationDAO quotationDAO = new QuotationDAO();
    private final InvoiceDAO invoiceDAO = new InvoiceDAO();
    private final CustomerOrderListService orderListService = new CustomerOrderListService();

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
}
