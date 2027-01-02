package com.fixgo.service;

import com.fixgo.model.dao.InvoiceDAO;
import com.fixgo.model.dao.QuotationDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.dao.ServiceOrderProcessingDAO;
import com.fixgo.model.dto.CustomerOrderDetailDTO;
import com.fixgo.model.dto.CustomerOrderDetailDTO.ServiceLine;
import com.fixgo.model.dto.CustomerOrderRowDTO;
import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.util.SearchText;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class CustomerOrderListService {
    private static final DateTimeFormatter DATE_VIEW = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private final ServiceOrderDAO orderDAO = new ServiceOrderDAO();
    private final QuotationDAO quotationDAO = new QuotationDAO();
    private final InvoiceDAO invoiceDAO = new InvoiceDAO();
    private final ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
    private final PaymentService paymentService = new PaymentService();

    public List<CustomerOrderRowDTO> list(long customerId, String search, String period, String fromValue, String toValue) {
        LocalDate from = null;
        LocalDate to = null;
        switch (period) {
            case "7", "30" -> {
                to = LocalDate.now(VIETNAM);
                from = to.minusDays(Integer.parseInt(period) - 1L);
            }
            case "custom" -> {
                from = parseDate(fromValue);
                to = parseDate(toValue);
                if (from != null && to != null && from.isAfter(to)) {
                    throw new IllegalArgumentException("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
                }
            }
            case "all" -> { }
            default -> throw new IllegalArgumentException("Khoảng thời gian không hợp lệ.");
        }

        String keyword = SearchText.normalize(search.strip());
        // Mốc trên là đầu ngày kế tiếp để ngày kết thúc được tính trọn.
        List<ServiceOrder> orders = orderDAO.findOrders(customerId, from == null ? null : from.atStartOfDay(),
                to == null ? null : to.plusDays(1).atStartOfDay());
        List<CustomerOrderRowDTO> rows = new ArrayList<>();
        for (ServiceOrder order : orders) {
            CustomerOrderRowDTO row = toRow(order);
            String text = row.getCode() + " " + row.getServices();
            if (SearchText.normalize(text).contains(keyword)) rows.add(row);
        }
        return rows;
    }

    public static String formatOrderCode(long orderId) {
        return String.format(Locale.ROOT, "HF-%04d", orderId);
    }

    private LocalDate parseDate(String value) {
        if (value.isBlank()) {
            return null;
        }
        try {
            if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
                throw new IllegalArgumentException("Ngày lọc không hợp lệ.");
            }
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Ngày lọc không hợp lệ.");
        }
    }

    public static String statusLabel(OrderProcessingStatus status) {
        if (status == null) {
            return "Đang cập nhật";
        }
        return switch (status) {
            case PENDING_ACCEPTANCE -> "Chờ thợ nhận";
            case ACCEPTED -> "Đã có thợ nhận";
            case ON_THE_WAY -> "Thợ đang đến";
            case IN_PROGRESS -> "Đang sửa chữa";
            case COMPLETED -> "Hoàn thành";
            case CANCELLED -> "Đã hủy";
        };
    }

    private CustomerOrderRowDTO toRow(ServiceOrder order) {
        List<ServiceOrderDetail> details = new ArrayList<>(order.getServiceDetails());
        details.sort(Comparator.comparing(ServiceOrderDetail::getDetailId));
        List<String> names = new ArrayList<>();
        for (ServiceOrderDetail detail : details) {
            names.add(detail.getService().getServiceName());
        }
        String status = statusLabel(order.getProcessing() == null ? null : order.getProcessing().getProcessingStatus());
        LocalDate date = order.getBookingTime().toLocalDate();
        return new CustomerOrderRowDTO(order.getServiceOrderId(), formatOrderCode(order.getServiceOrderId()),
                String.join(", ", names), date.format(DATE_VIEW), date.toString(), status);
    }

    public CustomerOrderDetailDTO loadOrder(long customerId, long orderId, boolean justCreated, DateTimeFormatter timeFormatter) {
        ServiceOrder order = orderDAO.findByIdWithDetails(orderId);
        if (order == null || !order.belongsToCustomer(customerId)) {
            return null;
        }
        OrderProcessingStatus status = order.getProcessing() == null ? null
                : order.getProcessing().getProcessingStatus();
        Technician tech = order.getProcessing() == null ? null
                : order.getProcessing().getTechnician();

        List<ServiceOrderDetail> details = new ArrayList<>(order.getServiceDetails());
        details.sort(Comparator.comparing(ServiceOrderDetail::getDetailId));

        List<ServiceLine> lines = new ArrayList<>();
        for (ServiceOrderDetail detail : details) {
            lines.add(new ServiceLine(
                    detail.getService().getServiceName(),
                    detail.getQuantity(),
                    detail.getUnitPriceAtBooking()
            ));
        }

        String orderCode = formatOrderCode(orderId);
        String appointment = order.getAppointmentTime().format(timeFormatter);
        BigDecimal laborCost = order.calculateLaborCost();
        Quotation quotation = justCreated ? null : quotationDAO.findByOrderId(orderId);
        Invoice invoice = justCreated ? null : invoiceDAO.findByOrderId(orderId);
        BigDecimal materialCost = quotation == null ? BigDecimal.ZERO : quotation.calculateTotalMaterialCost();
        BigDecimal totalAmount = laborCost.add(materialCost);
        boolean codWaiting = invoice != null && paymentService.isCodWaiting(invoice.getInvoiceId());

        return new CustomerOrderDetailDTO(
                order.getServiceOrderId(),
                orderCode,
                order.getServiceLocation().getAddress(),
                order.getBookingTime().format(timeFormatter),
                appointment,
                statusLabel(status),
                status == OrderProcessingStatus.PENDING_ACCEPTANCE,
                status == OrderProcessingStatus.PENDING_ACCEPTANCE || status == OrderProcessingStatus.ACCEPTED,
                tech == null ? null : tech.getFullName(),
                tech == null ? null : tech.getPhoneNumber(),
                lines,
                laborCost,
                order,
                quotation,
                invoice,
                materialCost,
                totalAmount,
                codWaiting
        );
    }

    public Boolean cancelOrder(long customerId, long orderId) {
        ServiceOrder order = orderDAO.findByIdWithDetails(orderId);
        if (order == null || !order.belongsToCustomer(customerId)) {
            return null;
        }
        boolean cancelled = processingDAO.cancelByCustomer(orderId);
        if (cancelled) {
            DispatchService.removeQueue(orderId);
        }
        return cancelled;
    }
}
