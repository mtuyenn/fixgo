package com.fixgo.model.service;

import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;

import java.time.LocalDateTime;

// các hàm tính toán dùng cho thuật toán điều phối
public class DispatchService {
    // bán kính Trái Đất (km)
    public static final double EARTH_RADIUS_KM = 6371;
    // đường phố thực tế dài hơn đường chim bay khoảng 30%
    public static final double ROAD_FACTOR = 1.3;
    // tốc độ trung bình trong thành phố (km/h)
    public static final double CITY_SPEED_KMH = 25;
    // thời gian chuẩn bị đồ nghề trước khi đi (phút)
    public static final int PREPARE_MINUTES = 10;

    // khoảng cách đường chim bay giữa 2 vị trí (km), công thức Haversine
    public static double distanceKm(Location a, Location b) {
        double dLat = Math.toRadians(b.getLatitude() - a.getLatitude());
        double dLng = Math.toRadians(b.getLongitude() - a.getLongitude());
        double h = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(a.getLatitude()))
                * Math.cos(Math.toRadians(b.getLatitude()))
                * Math.pow(Math.sin(dLng / 2), 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(h));
    }

    // thời gian đi từ a tới b (phút): ETA = d x 1.3 / 25 x 60 + 10, làm tròn lên
    public static int travelMinutes(Location a, Location b) {
        double d = distanceKm(a, b);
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
}
