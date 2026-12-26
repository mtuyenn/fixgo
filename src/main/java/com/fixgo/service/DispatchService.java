package com.fixgo.service;

import com.fixgo.model.dao.ReviewDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.dao.ServiceOrderProcessingDAO;
import com.fixgo.model.dao.TechnicianDAO;
import com.fixgo.model.dto.CandidateDTO;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.BookingType;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.util.JpaUtil;
import com.fixgo.util.OfferEvents;
import com.fixgo.websocket.OrderStatusWebSocket;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.concurrent.ConcurrentHashMap;

public class DispatchService {
    public static final double MAX_RADIUS_KM = 12;
    private static final double MIN_GPS_MOVEMENT_KM = 0.2;

    public static final int OFFER_SECONDS = 60;
    public static final int INSTANT_LIMIT = 10;
    public static final int SCHEDULED_LIMIT = 30;
    private static final ZoneId BOOKING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    public static final int BAYES_C = 5;

    // Mỗi đơn có một hàng đợi trong RAM.
    private static final Map<Long, OrderQueue> orderQueues = new ConcurrentHashMap<>();
    // Vị trí GPS gần nhất nhận được từ thợ.
    private static final Map<Long, Location> currentLocations = new ConcurrentHashMap<>();

    public static Location getCurrentLocation(Long technicianId) {
        return currentLocations.get(technicianId);
    }

    public static void setCurrentLocation(Long technicianId, Location location) {
        if (location == null) {
            currentLocations.remove(technicianId);
        } else {
            currentLocations.put(technicianId, location);
        }
        OfferEvents.offersChanged(technicianId);
    }

    public static void clearCurrentLocation(Long technicianId, Location location) {
        if (currentLocations.remove(technicianId, location)) {
            OfferEvents.offersChanged(technicianId);
        }
    }

    public static Location updateCurrentLocation(Long technicianId, Location previous, Location location) {
        double movementKm = previous.distanceTo(location);
        if (movementKm < MIN_GPS_MOVEMENT_KM) {
            Location currentLocation = getCurrentLocation(technicianId);
            // Cùng đối tượng nghĩa là vị trí vẫn thuộc phiên đã gửi yêu cầu này.
            if (currentLocation == previous) {
                return previous;
            }
            return null;
        }
        // Chỉ thay vị trí của phiên đang sẵn sàng. Phiên cũ không thể ghi đè hoặc bật lại GPS.
        if (currentLocations.replace(technicianId, previous, location)) {
            return location;
        }
        return null;
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(BOOKING_ZONE);
    }

    // 1. Lọc thợ đủ điều kiện.

    // Các dịch vụ trong một đơn cùng nhóm.
    private static Long categoryId(ServiceOrder order) {
        ServiceOrderDetail firstDetail = order.getServiceDetails().get(0);
        return firstDetail.getService().getServiceCategory().getCategoryId();
    }

    // Lọc thợ theo nhóm dịch vụ và khoảng cách.
    private static List<CandidateDTO> prefilterCandidates(ServiceOrder order) {
        TechnicianDAO technicianDAO = new TechnicianDAO();

        Long categoryId = categoryId(order);

        List<CandidateDTO> prefiltered = new ArrayList<>();
        for (Technician technician : technicianDAO.findAvailableByCategory(categoryId)) {
            Location currentLocation = getCurrentLocation(technician.getUserId());
            if (currentLocation == null) {
                continue;
            }

            double distanceKm = currentLocation.distanceTo(order.getServiceLocation());
            if (distanceKm > MAX_RADIUS_KM) {
                continue;
            }

            CandidateDTO candidate = new CandidateDTO();
            candidate.setTechnicianId(technician.getUserId());
            candidate.setDistance(distanceKm);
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
            technicianOrders.add(activeOrder);
        }

        List<CandidateDTO> candidates = new ArrayList<>();
        for (CandidateDTO candidate : prefiltered) {
            Long technicianId = candidate.getTechnicianId();
            List<ServiceOrderProcessing> technicianOrders = ordersByTechnician.getOrDefault(technicianId, List.of());
            if (ScheduleService.isFree(technicianOrders, order)) {
                candidates.add(candidate);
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
        ReviewDAO reviewDAO = new ReviewDAO();
        ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();

        Map<Long, ReviewDAO.RatingStats> ratings = reviewDAO.findRatingStatsByTechnicians(candidateIds);

        Map<Long, Integer> ordersToday = processingDAO.countOrdersTodayByTechnicians(candidateIds, startOfDay);

        for (CandidateDTO candidate : candidates) {
            Long technicianId = candidate.getTechnicianId();
            ReviewDAO.RatingStats rating = ratings.get(technicianId);
            if (rating != null) {
                candidate.setTotalStars(rating.totalStars());
                candidate.setReviewCount(rating.reviewCount());
            }
            candidate.setOrdersToday(ordersToday.getOrDefault(technicianId, 0));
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

    // Điểm cao đứng trước. Nếu bằng điểm, mã thợ nhỏ đứng trước.
    public static int compareCandidates(CandidateDTO firstCandidate, CandidateDTO secondCandidate) {
        int scoreOrder = Double.compare(secondCandidate.getScore(), firstCandidate.getScore());
        if (scoreOrder != 0) {
            return scoreOrder;
        }
        return firstCandidate.getTechnicianId().compareTo(secondCandidate.getTechnicianId());
    }

    // Tìm số đơn ít nhất trong nhóm hợp lệ để mọi thợ được chấm trên cùng một mốc.
    private static PriorityQueue<CandidateDTO> buildQueue(List<CandidateDTO> candidates, double systemRating) {
        // lọc ra số đơn nhỏ nhất của tất cả các thợ hợp lệ để tính S_tải
        int minOrders = Integer.MAX_VALUE;
        for (CandidateDTO candidate : candidates) {
            if (candidate.getOrdersToday() < minOrders) {
                minOrders = candidate.getOrdersToday();
            }
        }

        PriorityQueue<CandidateDTO> queue = new PriorityQueue<>((firstCandidate, secondCandidate) -> {
            return compareCandidates(firstCandidate, secondCandidate);
        });
        for (CandidateDTO candidate : candidates) {
            double scoreForDistance = distanceScore(candidate.getDistance());
            double scoreForRating = ratingScore(candidate.getTotalStars(), candidate.getReviewCount(), systemRating);
            double scoreForLoad = loadScore(candidate.getOrdersToday(), minOrders);
            double score = totalScore(scoreForDistance, scoreForRating, scoreForLoad);
            candidate.setScore(score);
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

    private static class OrderQueue {
        private LocalDateTime turnStart;
        private PriorityQueue<CandidateDTO> queue;

        private Long invitedTechnicianId() {
            if (queue == null || queue.isEmpty()) {
                return null;
            }
            return queue.peek().getTechnicianId(); // xem id thợ cao điểm nhất
        }

        private boolean firstTechnicianHasGps() {
            Long technicianId = queue.peek().getTechnicianId();
            return getCurrentLocation(technicianId) != null;
        }

        // Bỏ qua thợ không còn GPS sẵn sàng trước khi bắt đầu lượt mới.
        private void startTurn(LocalDateTime now) {
            while (!queue.isEmpty() && !firstTechnicianHasGps()) {
                queue.poll();
            }
            turnStart = now;
        }

        private void advanceTurnIfNeeded(LocalDateTime now) {
            if (queue.isEmpty()) {
                return;
            }

            LocalDateTime turnDeadline = turnStart.plusSeconds(OFFER_SECONDS);
            boolean turnExpired = !now.isBefore(turnDeadline);
            if (turnExpired || !firstTechnicianHasGps()) {
                queue.poll();
                startTurn(now);
            }
        }
    }

    // Khách hủy đơn thành công cũng gọi hàm này để dừng mời.
    public static void removeQueue(Long orderId) {
        OrderQueue state = orderQueues.remove(orderId);
        if (state != null) {
            Long technicianId;
            synchronized (state) {
                technicianId = state.invitedTechnicianId();
            }
            OfferEvents.offersChanged(technicianId);
        }
    }

    // Chỉ hủy trong database nếu đơn vẫn đang chờ nhận.
    private static void cancelPendingOrder(Long orderId) {
        new ServiceOrderProcessingDAO().cancelIfPending(orderId);
        removeQueue(orderId);
        OrderStatusWebSocket.notifyOrder(orderId, "ORDER_UPDATED");
    }

    // Sau khi lưu đơn thành công, ráp bước lọc thợ và bước xếp hàng.
    public static void createQueue(ServiceOrder order) {
        createQueue(order, now());
    }

    // kiểm tra xem đơn đã là trạng thái PENDING_ACCEPTANCE và có thời hạn chờ hay chưa
    private static boolean isPending(ServiceOrderProcessing processing) {
        if (processing == null || processing.getProcessingStatus() != OrderProcessingStatus.PENDING_ACCEPTANCE) {
            return false;
        }
        return processing.getAcceptanceDeadline() != null;
    }

    private static void createQueue(ServiceOrder order, LocalDateTime now) {
        if (order == null || order.getServiceOrderId() == null || order.getBookingTime() == null) {
            return;
        }

        List<ServiceOrderDetail> serviceDetails = order.getServiceDetails();
        if (serviceDetails == null || serviceDetails.isEmpty()) {
            return;
        }

        ServiceOrderProcessing processing = order.getProcessing();
        if (!isPending(processing)) {
            return;
        }

        Long orderId = order.getServiceOrderId();
        if (!now.isBefore(processing.getAcceptanceDeadline())) {
            cancelPendingOrder(orderId);
            return;
        }

        // Giữ chỗ để hai request cho cùng một đơn chỉ quét thợ một lần.
        OrderQueue state = new OrderQueue();
        if (orderQueues.putIfAbsent(orderId, state) != null) {
            return;
        }

        try {
            List<CandidateDTO> prefiltered = prefilterCandidates(order);
            List<CandidateDTO> candidates = filterCandidatesBySchedule(order, prefiltered);
            if (candidates.isEmpty()) {
                // Chưa có thợ thì bỏ chỗ giữ trong RAM để lần rà sau tìm lại.
                orderQueues.remove(orderId, state);
                return;
            }

            loadScoringData(candidates, now);
            double systemRating = new ReviewDAO().getSystemRating();
            PriorityQueue<CandidateDTO> queue = buildQueue(candidates, systemRating);
            Long firstTechnician;
            synchronized (state) {
                state.queue = queue;
                state.startTurn(now);
                firstTechnician = state.invitedTechnicianId();
                if (firstTechnician == null) {
                    orderQueues.remove(orderId, state);
                    return;
                }
            }
            OfferEvents.offersChanged(firstTechnician);
        } catch (RuntimeException e) {
            orderQueues.remove(orderId, state);
            throw e;
        }
    }

    // 4. Chuyển lượt hoặc hủy đơn khi hết hạn.

    // Đơn chưa có hàng đợi sẽ được tìm thợ lại. Khi mời hết hàng đợi thì hủy đơn.
    public static void processPendingOrders(LocalDateTime now) {
        ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
        ServiceOrderDAO orderDAO = new ServiceOrderDAO();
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
                if (!currentLocations.isEmpty()) {
                    // Tìm thợ cho đơn đang chờ mà chưa có hàng đợi.
                    createQueue(orderDAO.findByIdWithDetails(orderId), now);
                }
                continue;
            }

            Long previous;
            Long next;
            synchronized (state) {
                if (orderQueues.get(orderId) != state || state.queue == null) {
                    continue;
                }
                previous = state.invitedTechnicianId();
                state.advanceTurnIfNeeded(now);
                next = state.invitedTechnicianId();
            }
            if (next == null) {
                cancelPendingOrder(orderId);
            }
            if (!Objects.equals(previous, next)) {
                OfferEvents.offersChanged(previous);
                OfferEvents.offersChanged(next);
            }
        }
    }

    public static void cancelLateAcceptedOrders(LocalDateTime now) {
        new ServiceOrderProcessingDAO().cancelLateAcceptedOrders(now.minusMinutes(30));
    }

    // 5. Hiển thị lời mời và xác nhận nhận đơn.

    private record Invitation(Long technicianId, LocalDateTime deadline) {
    }

    public record Offer(ServiceOrder order, long remainingMillis, BigDecimal laborCost, String area) {
        public ServiceOrder getOrder() {
            return order;
        }

        public long getRemainingMillis() {
            return remainingMillis;
        }

        public long remainingSeconds() {
            return (remainingMillis + 999) / 1000;
        }

        public long getRemainingSeconds() {
            return remainingSeconds();
        }

        public BigDecimal getLaborCost() {
            return laborCost;
        }

        public int getRepairMinutes() {
            return ScheduleService.repairMinutes(order);
        }

        public String getArea() {
            return area;
        }
    }

    // Chỉ lấy khu vực từ địa chỉ văn bản để hiện trước khi thợ nhận đơn.
    private static String extractArea(String address) {
        List<String> areaParts = new ArrayList<>();
        for (String part : address.split(",")) {
            String name = part.strip();
            boolean hasAreaName = name.matches("(?iu)(?:phường|xã|quận|huyện|thị xã|thành phố|tp\\.?)\\s*\\p{L}.*");
            boolean hasAreaNumber = name.matches("(?iu)(?:phường|quận)\\s+\\d+");
            if (hasAreaName || hasAreaNumber) {
                areaParts.add(name);
            }
        }
        return String.join(", ", areaParts);
    }

    // Đọc đầu hàng đợi và kiểm tra hạn của lượt lẫn hạn chung của đơn.
    private static Invitation currentInvitation(ServiceOrderProcessing processing, LocalDateTime now) {
        if (!isPending(processing)) {
            return null;
        }

        LocalDateTime orderDeadline = processing.getAcceptanceDeadline();
        if (!now.isBefore(orderDeadline)) {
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
            if (orderDeadline.isBefore(turnDeadline)) {
                turnDeadline = orderDeadline;
            }
            if (!now.isBefore(turnDeadline)) {
                return null;
            }

            CandidateDTO candidate = state.queue.peek();
            if (candidate == null) {
                return null;
            }
            return new Invitation(candidate.getTechnicianId(), turnDeadline);
        }
    }

    private static boolean isInvited(ServiceOrderProcessing processing, Long technicianId, LocalDateTime now) {
        Invitation invitation = currentInvitation(processing, now);
        if (invitation == null) {
            return false;
        }
        return technicianId.equals(invitation.technicianId());
    }

    // Chỉ tải chi tiết các đơn đang mời đúng thợ này.
    public static List<Offer> findOffers(Long technicianId, LocalDateTime now) {
        ServiceOrderDAO orderDAO = new ServiceOrderDAO();
        ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
        List<Offer> offers = new ArrayList<>();
        if (technicianId == null || getCurrentLocation(technicianId) == null || orderQueues.isEmpty()) {
            return offers;
        }

        for (ServiceOrderProcessing processing : processingDAO.findByStatus(OrderProcessingStatus.PENDING_ACCEPTANCE)) {
            Invitation invitation = currentInvitation(processing, now);
            if (invitation == null || !technicianId.equals(invitation.technicianId())) {
                continue;
            }
            ServiceOrder order = orderDAO.findByIdWithDetails(processing.getServiceOrderId());
            if (order != null && isPending(order.getProcessing())) {
                long remainingMillis = Duration.between(now, invitation.deadline()).toMillis();
                String area = extractArea(order.getServiceLocation().getAddress());
                offers.add(new Offer(order, remainingMillis, order.calculateLaborCost(), area));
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
        if (!isInvited(pending, technicianId, now)) {
            return false;
        }

        TechnicianDAO technicianDAO = new TechnicianDAO();
        try (EntityManager entityManager = JpaUtil.getEntityManager()) {
            EntityTransaction transaction = entityManager.getTransaction();
            try {
                transaction.begin();

                // Hai đơn của cùng một thợ phải kiểm tra lịch lần lượt.
                Technician technician = technicianDAO.lockTechnician(entityManager, technicianId);
                if (technician == null || getCurrentLocation(technicianId) == null) {
                    return false;
                }
                ServiceOrderProcessing processing = processingDAO.lockProcessing(entityManager, orderId);
                if (!isPending(processing)) {
                    return false;
                }

                ServiceOrder order = processing.getServiceOrder();
                if (order.getServiceDetails().isEmpty()) {
                    return false;
                }

                Long serviceCategoryId = categoryId(order);
                if (!technicianDAO.isEligibleForCategory(entityManager, technicianId, serviceCategoryId)) {
                    return false;
                }

                List<ServiceOrderProcessing> activeOrders =
                        processingDAO.queryActiveOrdersForTechnicians(entityManager, List.of(technicianId));
                if (!ScheduleService.isFree(activeOrders, order)) {
                    return false;
                }

                // Lượt có thể đã hết trong lúc chờ khóa database.
                if (!isInvited(processing, technicianId, now())) {
                    return false;
                }
                if (!processingDAO.acceptIfPending(entityManager, orderId, technician)) {
                    return false;
                }
                transaction.commit();
            } finally {
                if (transaction.isActive()) {
                    transaction.rollback();
                }
            }
        }
        removeQueue(orderId);
        OrderStatusWebSocket.notifyOrder(orderId, "ORDER_UPDATED");
        return true;
    }
}
