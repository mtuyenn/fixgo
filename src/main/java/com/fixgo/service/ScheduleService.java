package com.fixgo.service;

import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.BookingType;
import com.fixgo.model.enumeration.OrderProcessingStatus;

import java.time.LocalDateTime;
import java.util.List;

// các hàm tính thời gian đi đường và kiểm tra trùng lịch của thợ
public class ScheduleService {
    // đường phố thực tế dài hơn đường chim bay khoảng 30%
    public static final double ROAD_FACTOR = 1.3;
    // tốc độ trung bình trong thành phố (km/h)
    public static final double CITY_SPEED_KMH = 25;
    // thời gian chuẩn bị đồ nghề trước khi đi (phút)
    public static final int PREPARE_MINUTES = 10;

    // thời gian đi từ a tới b (phút): ETA = d x 1.3 / 25 x 60 + 10, làm tròn lên
    public static int travelMinutes(Location a, Location b) {
        double d = DispatchService.distanceKm(a, b);
        double minutes = d * ROAD_FACTOR / CITY_SPEED_KMH * 60;
        return (int) Math.ceil(minutes) + PREPARE_MINUTES;
    }

    // thời gian sửa của đơn (phút) = tổng (số lượng x thời lượng dự kiến của dịch vụ)
    public static int repairMinutes(ServiceOrder order) {
        int total = 0;
        for (ServiceOrderDetail detail : order.getServiceDetails()) {
            total += detail.getQuantity() * detail.getService().getEstimatedDuration();
        }
        return total;
    }

    // giờ bắt đầu: đặt lịch thì lấy giờ hẹn, đặt ngay thì lấy giờ đặt đơn
    public static LocalDateTime startTime(ServiceOrder order) {
        if (order.getAppointmentTime() != null) {
            return order.getAppointmentTime();
        }
        return order.getBookingTime();
    }

    // giờ sửa xong
    public static LocalDateTime endTime(ServiceOrder order) {
        return startTime(order).plusMinutes(repairMinutes(order));
    }

    // hai khoảng [s1, e1] và [s2, e2] trùng nhau khi s1 < e2 và s2 < e1
    public static boolean overlaps(LocalDateTime s1, LocalDateTime e1,
                                   LocalDateTime s2, LocalDateTime e2) {
        return s1.isBefore(e2) && s2.isBefore(e1);
    }

    // đơn mới có trùng lịch với đơn thợ đã nhận không
    // cộng thời gian đi đường giữa 2 nhà vào cuối mỗi đơn rồi kiểm tra trùng
    public static boolean isConflict(ServiceOrder oldOrder, ServiceOrder newOrder) {
        int eta = travelMinutes(oldOrder.getServiceLocation(), newOrder.getServiceLocation());
        LocalDateTime oldEnd = endTime(oldOrder).plusMinutes(eta);
        LocalDateTime newEnd = endTime(newOrder).plusMinutes(eta);
        return overlaps(startTime(oldOrder), oldEnd, startTime(newOrder), newEnd);
    }

    // thợ có rảnh để nhận đơn mới không
    // activeOrders: các đơn thợ đang giữ (ACCEPTED, ON_THE_WAY, IN_PROGRESS)
    public static boolean isFree(List<ServiceOrderProcessing> activeOrders, ServiceOrder newOrder) {
        for (ServiceOrderProcessing processing : activeOrders) {
            OrderProcessingStatus status = processing.getProcessingStatus();

            // TODO (TV 2): đơn mới là Đặt ngay mà thợ đang ON_THE_WAY hoặc IN_PROGRESS thì trả về false
            if (newOrder.getBookingType() == BookingType.INSTANT_BOOKING
                    && (status == OrderProcessingStatus.ON_THE_WAY
                        || status == OrderProcessingStatus.IN_PROGRESS)) {
                return false;
            }
            // TODO (TV 2): đơn cũ trùng lịch với đơn mới (isConflict) thì trả về false
            if (isConflict(processing.getServiceOrder(), newOrder)) {
                return false;
            }
        }
        return true;
    }
}
