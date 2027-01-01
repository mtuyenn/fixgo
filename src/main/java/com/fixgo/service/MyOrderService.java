package com.fixgo.service;

import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.dao.ServiceOrderProcessingDAO;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// xử lý nghiệp vụ trang Đơn của tôi cho kỹ thuật viên (UC13: Bắt đầu đi, Hoàn thành & lập hóa đơn)
public class MyOrderService {

    private final ServiceOrderDAO orderDAO = new ServiceOrderDAO();
    private final ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();

    // lấy chi tiết đơn kèm dịch vụ; trả về null nếu đơn không tồn tại hoặc không thuộc thợ này
    public ServiceOrder getOwnedOrderWithDetails(Long orderId, Long technicianId) {
        ServiceOrder order = orderDAO.findByIdWithDetails(orderId);
        return order != null && order.assignedTo(technicianId) ? order : null;
    }

    // ghép tóm tắt danh sách dịch vụ của đơn (ví dụ "Vệ sinh máy lạnh x2, Nạp gas x1")
    public String buildServiceSummary(ServiceOrder order) {
        List<String> names = new ArrayList<>();
        for (ServiceOrderDetail detail : order.getServiceDetails()) {
            names.add(detail.getService().getServiceName() + " x" + detail.getQuantity());
        }
        return String.join(", ", names);
    }

    // định dạng khoảng cách giữa vị trí của thợ và nhà khách (ví dụ "2,1 km")
    public String formatDistanceKm(Location techLocation, Location customerLocation) {
        if (techLocation == null || customerLocation == null
                || techLocation.getLatitude() == null || techLocation.getLongitude() == null
                || customerLocation.getLatitude() == null || customerLocation.getLongitude() == null) {
            return null;
        }
        double km = techLocation.distanceTo(customerLocation);
        return String.format(Locale.forLanguageTag("vi-VN"), "%.1f km", km);
    }

    public String startMoving(Long orderId, Long technicianId) {
        if (!processingDAO.startMoving(orderId, technicianId)) {
            if (getOwnedOrderWithDetails(orderId, technicianId) == null) {
                return "Không tìm thấy đơn hàng hoặc bạn không phụ trách đơn này.";
            }
            return "Không thể bắt đầu đi. Đơn có thể vừa bị hủy hoặc đã chuyển sang trạng thái khác.";
        }
        return null;
    }

    public String completeOrder(Long orderId, Long technicianId) {
        try {
            new PaymentService().createInvoiceForOrder(orderId, technicianId);
            return null;
        } catch (IllegalArgumentException | IllegalStateException e) {
            return e.getMessage();
        }
    }
}
