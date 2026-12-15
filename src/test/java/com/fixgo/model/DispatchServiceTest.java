package com.fixgo.model;

import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Customer;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;
import com.fixgo.model.enumeration.BookingType;
import com.fixgo.model.service.DispatchService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class DispatchServiceTest {

    // 2 điểm cùng kinh độ, cách nhau 0.054 độ vĩ, khoảng 6 km
    private final Location quan1 = new Location("Quan 1", 10.776, 106.700);
    private final Location quan7 = new Location("Quan 7", 10.722, 106.700);

    @Test
    void testDistance() {
        assertEquals(0, DispatchService.distanceKm(quan1, quan1), 0.001);
        assertEquals(6.0, DispatchService.distanceKm(quan1, quan7), 0.01);

        // lệch 1 độ vĩ khoảng 111.2 km
        Location a = new Location("A", 10.0, 106.0);
        Location b = new Location("B", 11.0, 106.0);
        assertEquals(111.2, DispatchService.distanceKm(a, b), 0.1);
    }

    @Test
    void testTravelMinutes() {
        // cùng chỗ: chỉ còn 10 phút chuẩn bị
        assertEquals(10, DispatchService.travelMinutes(quan1, quan1));
        // 6 km x 1.3 / 25 x 60 = 18.7 -> 19 phút, cộng 10 = 29 phút
        assertEquals(29, DispatchService.travelMinutes(quan1, quan7));
    }

    @Test
    void testOverlaps() {
        LocalDateTime s1 = time(9, 0);
        LocalDateTime e1 = time(10, 30);
        assertTrue(DispatchService.overlaps(s1, e1, time(10, 0), time(11, 15)));
        // chỉ chạm mép thì không trùng
        assertFalse(DispatchService.overlaps(s1, e1, time(10, 30), time(11, 30)));
    }

    @Test
    void testConflictWithTravelTime() {
        // đơn cũ ở Quận 1: 09:00 - 10:30 (90 phút)
        ServiceOrder oldOrder = createOrder(quan1, time(9, 0), 90);
        assertEquals(time(10, 30), DispatchService.endTime(oldOrder));

        // đơn mới ở Quận 7 (45 phút), cần 29 phút đi đường nên phải bắt đầu từ 10:59
        assertTrue(DispatchService.isConflict(oldOrder, createOrder(quan7, time(10, 45), 45)));
        assertFalse(DispatchService.isConflict(oldOrder, createOrder(quan7, time(11, 0), 45)));

        // đơn mới làm trước đơn cũ: 08:00 - 08:45, cộng 29 phút là 09:14, không kịp
        assertTrue(DispatchService.isConflict(oldOrder, createOrder(quan7, time(8, 0), 45)));
        // 07:45 - 08:30, cộng 29 phút là 08:59, kịp
        assertFalse(DispatchService.isConflict(oldOrder, createOrder(quan7, time(7, 45), 45)));
    }

    private LocalDateTime time(int hour, int minute) {
        return LocalDateTime.of(2026, 12, 20, hour, minute);
    }

    private ServiceOrder createOrder(Location location, LocalDateTime appointmentTime, int minutes) {
        ServiceCategory category = new ServiceCategory("Dien lanh", "Sua may lanh");
        Service service = new Service("Ve sinh may lanh", new BigDecimal("150000"), minutes, category);
        Customer customer = new Customer("001200000009", "Nguyen Van B", "0900000009");
        ServiceOrder order = new ServiceOrder(customer, location, BookingType.SCHEDULED_BOOKING,
                appointmentTime, "Ve sinh may lanh");
        new ServiceOrderDetail(order, service, service.getUnitPrice(), 1);
        return order;
    }
}
