package com.fixgo.service;

import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.util.SearchText;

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

    public record OrderRow(long orderId, String code, String services, String date, String dateIso, String status) {}

    public List<OrderRow> list(long customerId, String search, String period, String fromValue, String toValue) {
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
        List<OrderRow> rows = new ArrayList<>();
        for (ServiceOrder order : orders) {
            OrderRow row = toRow(order);
            String text = row.code() + " " + row.services();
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

    private OrderRow toRow(ServiceOrder order) {
        List<ServiceOrderDetail> details = new ArrayList<>(order.getServiceDetails());
        details.sort(Comparator.comparing(ServiceOrderDetail::getDetailId));
        List<String> names = new ArrayList<>();
        for (ServiceOrderDetail detail : details) {
            names.add(detail.getService().getServiceName());
        }
        String status = statusLabel(order.getProcessing() == null ? null : order.getProcessing().getProcessingStatus());
        LocalDate date = order.getBookingTime().toLocalDate();
        return new OrderRow(order.getServiceOrderId(), formatOrderCode(order.getServiceOrderId()),
                String.join(", ", names), date.format(DATE_VIEW), date.toString(), status);
    }
}
