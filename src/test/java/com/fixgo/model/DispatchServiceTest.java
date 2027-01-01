package com.fixgo.model;

import com.fixgo.model.dto.CandidateDTO;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.enumeration.BookingType;
import com.fixgo.service.DispatchService;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.PriorityQueue;

import static org.junit.jupiter.api.Assertions.*;

class DispatchServiceTest {

    // 2 điểm cùng kinh độ, cách nhau 0.054 độ vĩ, khoảng 6 km
    private final Location quan1 = new Location("Quan 1", 10.776, 106.700);
    private final Location quan7 = new Location("Quan 7", 10.722, 106.700);

    @Test
    void testDistance() {
        assertEquals(0, quan1.distanceTo(quan1), 0.001);
        assertEquals(6.0, quan1.distanceTo(quan7), 0.01);

        // lệch 1 độ vĩ khoảng 111.2 km
        Location a = new Location("A", 10.0, 106.0);
        Location b = new Location("B", 11.0, 106.0);
        assertEquals(111.2, a.distanceTo(b), 0.1);
    }

    @Test
    void deadlineStartsAtBookingTime() {
        LocalDateTime booking = LocalDateTime.of(2026, 12, 20, 9, 0);
        ServiceOrder order = new ServiceOrder();
        order.setBookingTime(booking);
        order.setBookingType(BookingType.INSTANT_BOOKING);
        assertEquals(booking.plusMinutes(10), DispatchService.acceptanceDeadline(order));

        order.setBookingType(BookingType.SCHEDULED_BOOKING);
        order.setAppointmentTime(booking.plusHours(5));
        assertEquals(booking.plusMinutes(30), DispatchService.acceptanceDeadline(order));
    }

    @Test
    void loadScoreDependsOnlyOnOrdersToday() {
        assertEquals(1.0, DispatchService.loadScore(0), 0.00001);
        assertEquals(0.5, DispatchService.loadScore(1), 0.00001);
        assertEquals(1.0 / 3, DispatchService.loadScore(2), 0.00001);
        assertEquals(0.25, DispatchService.loadScore(3), 0.00001);
    }

    @Test
    void higherScoreWinsEvenWhenFartherAway() {
        // Bình cách 3,6 km, chưa có đơn. Cường cách 1,2 km, đã nhận một đơn.
        double binh = DispatchService.totalScore(DispatchService.distanceScore(3.6),
                DispatchService.ratingScore(98, 20, 4.5), DispatchService.loadScore(0));
        double cuong = DispatchService.totalScore(DispatchService.distanceScore(1.2),
                DispatchService.ratingScore(20, 5, 4.5), DispatchService.loadScore(1));
        assertEquals(0.8824, binh, 0.00001);
        assertEquals(0.7625, cuong, 0.00001);
        assertTrue(binh > cuong);
    }

    @Test
    void compareScoreThenTechnicianId() {
        PriorityQueue<CandidateDTO> candidates = new PriorityQueue<>();
        candidates.offer(candidate(2L, 0.8));
        candidates.offer(candidate(1L, 0.8));
        candidates.offer(candidate(3L, 0.8));
        candidates.offer(candidate(4L, 0.9));

        assertEquals(4L, candidates.poll().getTechnicianId());
        assertEquals(1L, candidates.poll().getTechnicianId());
        assertEquals(2L, candidates.poll().getTechnicianId());
        assertEquals(3L, candidates.poll().getTechnicianId());
    }

    private CandidateDTO candidate(long technicianId, double score) {
        CandidateDTO candidate = new CandidateDTO();
        candidate.setTechnicianId(technicianId);
        candidate.setScore(score);
        return candidate;
    }
}
