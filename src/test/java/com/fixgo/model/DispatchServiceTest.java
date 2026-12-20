package com.fixgo.model;

import com.fixgo.model.entity.common.Location;
import com.fixgo.service.DispatchService;
import org.junit.jupiter.api.Test;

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
}
