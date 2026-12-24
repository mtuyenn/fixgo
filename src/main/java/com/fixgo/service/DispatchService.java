package com.fixgo.service;

import com.fixgo.model.dao.ReviewDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.dao.ServiceOrderProcessingDAO;
import com.fixgo.model.dao.TechnicianDAO;
import com.fixgo.model.dto.CandidateDTO;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.BookingType;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.concurrent.ConcurrentHashMap;

public class DispatchService {
    public static final double MAX_RADIUS_KM = 12;

    public static final int OFFER_SECONDS = 60;
    public static final int INSTANT_LIMIT = 10;
    public static final int SCHEDULED_LIMIT = 30;

    public static final int BAYES_C = 5;

    // Mỗi đơn có một hàng đợi trong RAM.
    private static final Map<Long, OrderQueue> orderQueues = new ConcurrentHashMap<>();

    // 1. Lọc thợ đủ điều kiện.

    // Các dịch vụ trong một đơn cùng nhóm.
    private static Long categoryId(ServiceOrder order) {
        return order.getServiceDetails().get(0)
                .getService()
                .getServiceCategory()
                .getCategoryId();
    }

    // Lọc thợ theo nhóm dịch vụ và khoảng cách.
    private static List<CandidateDTO> prefilterCandidates(ServiceOrder order) {
        TechnicianDAO technicianDAO = new TechnicianDAO();

        Long categoryId = categoryId(order);

        List<CandidateDTO> prefiltered = new ArrayList<>();
        for (Technician technician : technicianDAO.findAvailableByCategory(categoryId)) {
            Location base = technician.getBaseLocation();
            if (base == null) {
                continue;
            }

            double distance = base.distanceTo(order.getServiceLocation());
            if (distance > MAX_RADIUS_KM) {
                continue;
            }

            CandidateDTO candidate = new CandidateDTO();
            candidate.setTechnicianId(technician.getUserId());
            candidate.setDistance(distance);
            prefiltered.add(candidate);
        }
        return prefiltered;
    }

    // Xét trùng lịch cho những thợ đã qua vòng lọc đầu.
    private static List<CandidateDTO> filterCandidatesBySchedule(ServiceOrder order, List<CandidateDTO> prefiltered) {
        if (prefiltered.isEmpty()) {
            return prefiltered;
        }

        List<Long> technicianIds = new ArrayList<>();
        for (CandidateDTO candidate : prefiltered) {
            technicianIds.add(candidate.getTechnicianId());
        }

        // Lấy các đơn đã nhận và còn phải làm của những thợ vừa qua vòng lọc đầu.
        ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
        List<ServiceOrderProcessing> activeOrders = processingDAO.findActiveOrdersByTechnicians(technicianIds);

        // Gom đơn theo mã thợ để kiểm tra trùng lịch riêng cho từng người.
        Map<Long, List<ServiceOrderProcessing>> ordersByTechnician = new HashMap<>();
        for (ServiceOrderProcessing activeOrder : activeOrders) {
            Long technicianId = activeOrder.getTechnician().getUserId();
            List<ServiceOrderProcessing> technicianOrders = ordersByTechnician.get(technicianId);
            if (technicianOrders == null) { // Mã thợ này chưa có danh sách đơn trong Map.
                technicianOrders = new ArrayList<>();
                ordersByTechnician.put(technicianId, technicianOrders); // thêm vào map với dạng (ID, [list các đơn thợ đã nhận])
            }
            technicianOrders.add(activeOrder); // thêm đơn vào [] -> map cũng cập nhật theo
        }

        List<CandidateDTO> candidates = new ArrayList<>();
        for (CandidateDTO candidate : prefiltered) {
            Long id = candidate.getTechnicianId();
            if (ScheduleService.isFree(ordersByTechnician.getOrDefault(id, List.of()), order)) { // kiểm tra trùng lịch
                candidates.add(candidate); // thêm các thợ không trùng lịch
            }
        }
        return candidates;
    }

    // 2. Chấm điểm và xếp thứ tự mời.

    // Lấy đánh giá và số đơn cho nhóm thợ đã qua bước lọc.
    private static void loadScoringData(List<CandidateDTO> candidates, LocalDateTime now) {
        List<Long> candidateIds = new ArrayList<>();
        for (CandidateDTO candidate : candidates) {
            candidateIds.add(candidate.getTechnicianId());
        }

        LocalDateTime startOfDay = now.toLocalDate().atStartOfDay();
        LocalDateTime sevenDaysAgo = now.minusDays(7);
        ReviewDAO reviewDAO = new ReviewDAO();
        ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();

        Map<Long, ReviewDAO.RatingStats> ratings = reviewDAO.findRatingStatsByTechnicians(candidateIds);

        Map<Long, ServiceOrderProcessingDAO.OrderCounts> counts =
                processingDAO.countRecentOrdersByTechnicians(candidateIds, startOfDay, sevenDaysAgo);

        for (CandidateDTO candidate : candidates) {
            Long id = candidate.getTechnicianId();
            ReviewDAO.RatingStats rating = ratings.get(id);
            if (rating != null) {
                candidate.setTotalStars(rating.totalStars());
                candidate.setReviewCount(rating.reviewCount());
            }
            ServiceOrderProcessingDAO.OrderCounts count = counts.get(id);
            if (count != null) {
                candidate.setOrdersToday(count.today());
                candidate.setOrdersLast7Days(count.last7Days());
            }
        }
    }

    public static double distanceScore(double distance) {
        return 1 - distance / MAX_RADIUS_KM;
    }

    // Thợ chưa có đánh giá bắt đầu với mức trung bình của hệ thống.
    public static double ratingScore(int totalStars, int reviewCount, double systemRating) {
        double bayesRating = (BAYES_C * systemRating + totalStars) / (BAYES_C + reviewCount);
        return bayesRating / 5;
    }

    public static double loadScore(int ordersToday, int minOrders) {
        return (1.0 + minOrders) / (1.0 + ordersToday);
    }

    public static double totalScore(double distanceScore, double ratingScore, double loadScore) {
        return 0.35 * distanceScore + 0.35 * ratingScore + 0.30 * loadScore;
    }

    // Điểm cao đứng trước. Nếu bằng điểm, xét số đơn 7 ngày rồi đến mã thợ.
    public static int compareCandidates(CandidateDTO a, CandidateDTO b) {
        if (a.getScore() != b.getScore()) {
            return Double.compare(b.getScore(), a.getScore());
        }
        if (a.getOrdersLast7Days() != b.getOrdersLast7Days()) {
            return Integer.compare(a.getOrdersLast7Days(), b.getOrdersLast7Days());
        }
        return a.getTechnicianId().compareTo(b.getTechnicianId());
    }

    // Tìm số đơn ít nhất trong nhóm hợp lệ để mọi thợ được chấm trên cùng một mốc.
    private static PriorityQueue<CandidateDTO> buildQueue(List<CandidateDTO> candidates, double systemRating) {
        int minOrders = Integer.MAX_VALUE;
        for (CandidateDTO candidate : candidates) {
            if (candidate.getOrdersToday() < minOrders) {
                minOrders = candidate.getOrdersToday();
            }
        }

        // Giới hạn 10 hoặc 30 lượt chỉ dùng để tính hạn. Mọi thợ hợp lệ đều vào hàng đợi.
        PriorityQueue<CandidateDTO> queue = new PriorityQueue<>(DispatchService::compareCandidates);
        for (CandidateDTO candidate : candidates) {
            double distance = distanceScore(candidate.getDistance());
            double rating = ratingScore(candidate.getTotalStars(), candidate.getReviewCount(), systemRating);
            double load = loadScore(candidate.getOrdersToday(), minOrders);
            candidate.setScore(totalScore(distance, rating, load));
            queue.offer(candidate);
        }
        return queue;
    }

    // 3. Tính hạn nhận và tạo hàng đợi cho đơn.

    // Tính hạn trước khi lưu đơn. Cả hai loại đơn đều tính từ giờ đặt.
    public static LocalDateTime acceptanceDeadline(ServiceOrder order) {
        int turns;
        if (order.getBookingType() == BookingType.INSTANT_BOOKING) {
            turns = INSTANT_LIMIT;
        } else {
            turns = SCHEDULED_LIMIT;
        }
        return order.getBookingTime().plusSeconds((long) turns * OFFER_SECONDS);
    }

    private static boolean isPending(ServiceOrderProcessing processing) {
        return processing != null
                && processing.getProcessingStatus() == OrderProcessingStatus.PENDING_ACCEPTANCE
                && processing.getAcceptanceDeadline() != null;
    }

    private static class OrderQueue {
        private LocalDateTime turnStart;
        private PriorityQueue<CandidateDTO> queue; // null trong lúc đang quét thợ

        private OrderQueue(LocalDateTime turnStart) {
            this.turnStart = turnStart;
        }

        // Gọi khi đã giữ khóa của hàng đợi. Ví dụ qua 125 giây thì bỏ đúng hai lượt.
        private void advanceExpiredTurns(LocalDateTime now) {
            while (!queue.isEmpty() && !now.isBefore(turnStart.plusSeconds(OFFER_SECONDS))) {
                queue.poll();
                turnStart = turnStart.plusSeconds(OFFER_SECONDS);
            }
        }
    }

    // Khách hủy đơn thành công cũng gọi hàm này để dừng mời.
    public static void removeQueue(Long orderId) {
        orderQueues.remove(orderId);
    }

    // Chỉ hủy trong database nếu đơn vẫn đang chờ nhận.
    private static void cancelPendingOrder(Long orderId) {
        new ServiceOrderProcessingDAO().cancelIfPending(orderId);
        removeQueue(orderId);
    }

    // Sau khi lưu đơn thành công, ráp bước lọc thợ và bước xếp hàng.
    public static void createQueue(ServiceOrder order) {
        if (order == null || order.getServiceOrderId() == null || order.getBookingTime() == null
                || order.getServiceDetails() == null || order.getServiceDetails().isEmpty()) {
            return;
        }

        ServiceOrderProcessing processing = order.getProcessing();
        if (!isPending(processing)) {
            return;
        }

        Long orderId = order.getServiceOrderId();
        LocalDateTime now = LocalDateTime.now();
        if (!now.isBefore(processing.getAcceptanceDeadline())) {
            cancelPendingOrder(orderId);
            return;
        }

        // Giữ chỗ để hai request cho cùng một đơn chỉ quét thợ một lần.
        OrderQueue state = new OrderQueue(order.getBookingTime());
        if (orderQueues.putIfAbsent(orderId, state) != null) {
            return;
        }

        try {
            List<CandidateDTO> prefiltered = prefilterCandidates(order);
            List<CandidateDTO> candidates = filterCandidatesBySchedule(order, prefiltered);
            if (candidates.isEmpty()) {
                cancelPendingOrder(orderId);
                return;
            }

            loadScoringData(candidates, now);
            double systemRating = new ReviewDAO().getSystemRating();
            PriorityQueue<CandidateDTO> queue = buildQueue(candidates, systemRating);
            synchronized (state) {
                state.queue = queue;
            }
        } catch (RuntimeException e) {
            orderQueues.remove(orderId, state);
            throw e;
        }
    }

    // 4. Chuyển lượt hoặc hủy đơn khi hết hạn.

    // Listener rà các đơn đang chờ. Đơn hết thợ được hủy ngay cả khi còn hạn.
    public static void processPendingOrders(LocalDateTime now) {
        ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
        for (ServiceOrderProcessing processing : processingDAO.findByStatus(OrderProcessingStatus.PENDING_ACCEPTANCE)) {
            LocalDateTime deadline = processing.getAcceptanceDeadline();
            if (deadline == null) {
                continue;
            }

            Long orderId = processing.getServiceOrderId();
            if (!now.isBefore(deadline)) {
                cancelPendingOrder(orderId);
                continue;
            }

            OrderQueue state = orderQueues.get(orderId);
            if (state == null) {
                continue;
            }

            boolean exhausted;
            synchronized (state) {
                if (orderQueues.get(orderId) != state || state.queue == null) {
                    continue;
                }
                state.advanceExpiredTurns(now);
                exhausted = state.queue.isEmpty();
            }
            if (exhausted) {
                cancelPendingOrder(orderId);
            }
        }
    }

    // 5. Hiển thị lời mời và xác nhận nhận đơn.

    // Đọc đầu hàng đợi và kiểm tra hạn của lượt lẫn hạn chung của đơn.
    private static Long invitedTechnicianId(ServiceOrderProcessing processing, LocalDateTime now) {
        if (!isPending(processing) || !now.isBefore(processing.getAcceptanceDeadline())) {
            return null;
        }

        Long orderId = processing.getServiceOrderId();
        OrderQueue state = orderQueues.get(orderId);
        if (state == null) {
            return null;
        }
        synchronized (state) {
            if (orderQueues.get(orderId) != state || state.queue == null
                    || now.isBefore(state.turnStart)) {
                return null;
            }

            LocalDateTime turnDeadline = state.turnStart.plusSeconds(OFFER_SECONDS);
            if (!now.isBefore(turnDeadline)) {
                return null;
            }

            CandidateDTO candidate = state.queue.peek();
            return candidate == null ? null : candidate.getTechnicianId();
        }
    }

    // Chỉ tải chi tiết các đơn đang mời đúng thợ này.
    public static List<ServiceOrder> findOffers(Long technicianId, LocalDateTime now) {
        ServiceOrderDAO orderDAO = new ServiceOrderDAO();
        ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
        List<ServiceOrder> offers = new ArrayList<>();
        if (technicianId == null) {
            return offers;
        }

        for (ServiceOrderProcessing processing : processingDAO.findByStatus(OrderProcessingStatus.PENDING_ACCEPTANCE)) {
            if (!technicianId.equals(invitedTechnicianId(processing, now))) {
                continue;
            }
            ServiceOrder order = orderDAO.findByIdWithDetails(processing.getServiceOrderId());
            if (order != null && isPending(order.getProcessing())) {
                offers.add(order);
            }
        }
        return offers;
    }

    // Kiểm tra lượt, rồi khóa dữ liệu và kiểm tra lại trước khi ghi nhận thợ.
    public static boolean acceptOrder(Long orderId, Long technicianId, LocalDateTime now) {
        if (orderId == null || technicianId == null) {
            return false;
        }
        ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
        ServiceOrderProcessing pending = processingDAO.findByOrderId(orderId);
        if (!technicianId.equals(invitedTechnicianId(pending, now))) {
            return false;
        }

        TechnicianDAO technicianDAO = new TechnicianDAO();
        try (EntityManager em = JpaUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();

                // Hai đơn của cùng một thợ phải kiểm tra lịch lần lượt.
                Technician technician = technicianDAO.lockTechnician(em, technicianId);
                if (technician == null || technician.getBaseLocation() == null) {
                    return false;
                }
                ServiceOrderProcessing processing = processingDAO.lockProcessing(em, orderId);
                if (!isPending(processing)) {
                    return false;
                }

                ServiceOrder order = processing.getServiceOrder();
                if (order.getServiceDetails().isEmpty()
                        || technician.getBaseLocation().distanceTo(order.getServiceLocation()) > MAX_RADIUS_KM
                        || !technicianDAO.isEligibleForCategory(em, technicianId, categoryId(order))) {
                    return false;
                }

                List<ServiceOrderProcessing> activeOrders =
                        processingDAO.queryActiveOrdersForTechnicians(em, List.of(technicianId));
                if (!ScheduleService.isFree(activeOrders, order)) {
                    return false;
                }

                // Lượt có thể đã hết trong lúc chờ khóa database.
                if (!technicianId.equals(invitedTechnicianId(processing, LocalDateTime.now()))) {
                    return false;
                }
                processing.setTechnician(technician);
                processing.setProcessingStatus(OrderProcessingStatus.ACCEPTED);
                tx.commit();
            } finally {
                if (tx.isActive()) {
                    tx.rollback();
                }
            }
        }
        removeQueue(orderId);
        return true;
    }
}
