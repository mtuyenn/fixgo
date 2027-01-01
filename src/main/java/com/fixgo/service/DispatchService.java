package com.fixgo.service;

import com.fixgo.model.dao.ReviewDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.dao.ServiceOrderProcessingDAO;
import com.fixgo.model.dao.TechnicianDAO;
import com.fixgo.model.dto.CandidateDTO;
import com.fixgo.model.dto.OfferDTO;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.AvailabilityStatus;
import com.fixgo.model.enumeration.BookingType;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.util.JpaUtil;
import com.fixgo.websocket.OrderStatusWebSocket;
import com.fixgo.websocket.TechnicianOfferSocket;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class DispatchService {
    public static final double MAX_RADIUS_KM = 12;
    public static final int BAYES_C = 5;
    private static final int OFFER_SECONDS = 60;
    private static final ZoneId BOOKING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter APPOINTMENT_FORMAT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private static final TechnicianDAO technicians = new TechnicianDAO();
    private static final ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
    private static final ServiceOrderDAO orders = new ServiceOrderDAO();
    private static final ReviewDAO reviews = new ReviewDAO();

    // Mỗi đơn chờ nhận có một hàng đợi mời thợ trong RAM.
    private static final Map<Long, OrderQueue> orderQueues = new ConcurrentHashMap<>();
    // Vị trí GPS được lưu khi thợ bật sẵn sàng và xóa khi thợ tạm nghỉ hoặc đăng xuất.
    private static final Map<Long, Location> currentLocations = new ConcurrentHashMap<>();

    public static Location getCurrentLocation(Long technicianId) {
        return currentLocations.get(technicianId);
    }

    public static boolean isReady(Technician technician) {
        return technician != null
                && technician.getAvailabilityStatus() == AvailabilityStatus.AVAILABLE
                && getCurrentLocation(technician.getUserId()) != null;
    }

    public static void setCurrentLocation(Long technicianId, Location location) {
        if (location == null) {
            currentLocations.remove(technicianId);
        } else {
            currentLocations.put(technicianId, location);
        }
        TechnicianOfferSocket.offersChanged(technicianId);
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(BOOKING_ZONE);
    }

    private static Long getCategoryId(ServiceOrder order) {
        return order.getServiceDetails().get(0).getService().getServiceCategory().getCategoryId();
    }

    // Bước 1. Lọc thợ đúng chuyên môn, trong bán kính 12 km và không bị trùng lịch.
    private static Map<Long, CandidateDTO> findCandidates(ServiceOrder order) {
        Long categoryId = getCategoryId(order);
        Map<Long, CandidateDTO> candidates = new HashMap<>();
        for (Long id : technicians.findAvailableIdsByCategory(categoryId)) {
            Location gps = currentLocations.get(id);
            if (gps == null) {
                continue;
            }
            double km = gps.distanceTo(order.getServiceLocation());
            if (km <= MAX_RADIUS_KM) {
                CandidateDTO candidate = new CandidateDTO();
                candidate.setTechnicianId(id);
                candidate.setDistance(km);
                candidates.put(id, candidate);
            }
        }
        if (candidates.isEmpty()) {
            return candidates;
        }

        for (ServiceOrderProcessing job : processingDAO.findActiveOrdersByTechnicians(candidates.keySet())) {
            if (ScheduleService.blocksOrder(job, order)) {
                candidates.remove(job.getTechnician().getUserId());
            }
        }
        return candidates;
    }

    public static double distanceScore(double distance) {
        return 1 - distance / MAX_RADIUS_KM;
    }

    // Thợ chưa có đánh giá bắt đầu với mức trung bình của hệ thống (trung bình Bayes).
    public static double ratingScore(int totalStars, int reviewCount, double systemRating) {
        double bayesRating = (BAYES_C * systemRating + totalStars) / (BAYES_C + reviewCount);
        return bayesRating / 5;
    }

    public static double loadScore(int ordersToday) {
        return 1.0 / (1.0 + ordersToday);
    }

    public static double totalScore(double distanceScore, double ratingScore, double loadScore) {
        return 0.35 * distanceScore + 0.35 * ratingScore + 0.30 * loadScore;
    }

    // Bước 2. Lấy số đơn trong ngày, điểm đánh giá rồi chấm điểm và đưa vào hàng đợi ưu tiên.
    private static PriorityQueue<CandidateDTO> rank(Map<Long, CandidateDTO> candidates, LocalDateTime time) {
        Set<Long> ids = candidates.keySet();
        LocalDateTime startOfDay = time.toLocalDate().atStartOfDay();
        Map<Long, Integer> counts = processingDAO.countOrdersTodayByTechnicians(ids, startOfDay); // đếm xem thợ có bao nhiêu đơn  trong hôm nay
        Map<Long, ReviewDAO.RatingStats> ratings = reviews.findRatingStatsByTechnicians(ids);
        double systemRating = reviews.getSystemRating();

        PriorityQueue<CandidateDTO> queue = new PriorityQueue<>();
        for (CandidateDTO candidate : candidates.values()) {
            Long id = candidate.getTechnicianId();
            ReviewDAO.RatingStats rating = ratings.get(id);
            if (rating != null) {
                candidate.setTotalStars(rating.totalStars());
                candidate.setReviewCount(rating.reviewCount());
            }
            candidate.setOrdersToday(counts.getOrDefault(id, 0));

            double dScore = distanceScore(candidate.getDistance());
            double rScore = ratingScore(candidate.getTotalStars(), candidate.getReviewCount(), systemRating);
            double lScore = loadScore(candidate.getOrdersToday());
            candidate.setScore(totalScore(dScore, rScore, lScore));
            queue.offer(candidate);
        }
        return queue;
    }

    // Hạn tìm thợ: Đặt ngay tối đa 10 phút, Đặt lịch hẹn tối đa 30 phút.
    public static LocalDateTime acceptanceDeadline(ServiceOrder order) {
        int minutes = order.getBookingType() == BookingType.INSTANT_BOOKING ? 10 : 30;
        return order.getBookingTime().plusMinutes(minutes);
    }

    // Bước 3. Mỗi đơn chỉ mời một thợ trong 60 giây. Hết lượt thì chuyển sang người kế tiếp.
    private static class OrderQueue {
        private final PriorityQueue<CandidateDTO> waiting; // queue chứa các thợ được mời
        private Long invited; // id thợ được mời ở lượt hiêện tại
        private LocalDateTime start; // thời gian bắt đầu của lượt mời đơn
        private LocalDateTime end; // thời gian kết thúc đợt mời đơn

        OrderQueue(PriorityQueue<CandidateDTO> waiting, LocalDateTime now, LocalDateTime deadline) {
            this.waiting = waiting;
            next(now, deadline);
        }

        synchronized Long getInvited() {
            return invited;
        }

        synchronized void next(LocalDateTime now, LocalDateTime deadline) {
            invited = null; // xóa người được mời ở lượt cũ đi
            while (!waiting.isEmpty()) {
                Long id = waiting.poll().getTechnicianId();
                if (currentLocations.containsKey(id)) {
                    invited = id;
                    break;
                }
            }
            start = now;
            end = now.plusSeconds(OFFER_SECONDS);
            if (end.isAfter(deadline)) {
                end = deadline;
            }
        }

        synchronized boolean isTurn(Long id, LocalDateTime now) {
            return id.equals(invited) && !now.isBefore(start) && now.isBefore(end);
        }

        synchronized long remainingSeconds(Long id, LocalDateTime now) {
            if (!isTurn(id, now)) {
                return 0;
            }
            long millis = Duration.between(now, end).toMillis();
            return (long) Math.ceil(millis / 1000.0);
        }

        // Nếu thợ hiện tại hết 60 giây hoặc tắt GPS thì chuyển lượt.
        // Trả về [người cũ, người mới], hoặc null nếu vẫn còn trong lượt.
        synchronized Long[] advanceIfNeeded(LocalDateTime now, LocalDateTime deadline) {
            if (invited == null) {
                return null;
            }
            if (now.isBefore(end) && currentLocations.containsKey(invited)) {
                return null;
            }
            Long previous = invited;
            next(now, deadline);
            return new Long[]{previous, invited};
        }
    }

    public static void removeQueue(Long orderId) {
        OrderQueue queue = orderQueues.remove(orderId);
        if (queue != null) {
            TechnicianOfferSocket.offersChanged(queue.getInvited());
        }
    }

    private static void cancelPendingOrder(Long orderId) {
        processingDAO.cancelIfPending(orderId);
        removeQueue(orderId);
        OrderStatusWebSocket.notifyOrder(orderId);
    }

    private static void inviteFirst(Long orderId, LocalDateTime now, LocalDateTime deadline) {
        if (currentLocations.isEmpty()) {
            return;
        }

        ServiceOrder order = orders.findByIdWithDetails(orderId);
        if (order == null || order.getServiceDetails().isEmpty()) {
            return;
        }
        ServiceOrderProcessing job = order.getProcessing();
        if (job == null || job.getProcessingStatus() != OrderProcessingStatus.PENDING_ACCEPTANCE) {
            return;
        }

        Map<Long, CandidateDTO> candidates = findCandidates(order);
        if (candidates.isEmpty()) {
            return;
        }

        OrderQueue queue = new OrderQueue(rank(candidates, now), now, deadline);
        Long firstInvited = queue.getInvited();
        if (firstInvited != null) {
            orderQueues.put(orderId, queue);
            TechnicianOfferSocket.offersChanged(firstInvited);
        }
    }

    // DispatchListener gọi mỗi 5 giây để rà các đơn đang chờ thợ nhận.
    public static void processPendingOrders(LocalDateTime now) {
        for (ServiceOrderProcessing job : processingDAO.findByStatus(OrderProcessingStatus.PENDING_ACCEPTANCE)) {
            LocalDateTime deadline = job.getAcceptanceDeadline();
            if (deadline == null) {
                continue;
            }
            Long orderId = job.getServiceOrderId();
            if (!now.isBefore(deadline)) {
                cancelPendingOrder(orderId);
                continue;
            }

            OrderQueue queue = orderQueues.get(orderId);
            if (queue == null) {
                inviteFirst(orderId, now, deadline);
                continue;
            }

            Long[] turnChange = queue.advanceIfNeeded(now, deadline);
            if (turnChange == null) {
                continue;
            }
            Long previous = turnChange[0];
            Long next = turnChange[1];
            TechnicianOfferSocket.offersChanged(previous);
            if (next == null) {
                cancelPendingOrder(orderId);
            } else {
                TechnicianOfferSocket.offersChanged(next);
            }
        }
    }

    public static void cancelLateAcceptedOrders(LocalDateTime now) {
        processingDAO.cancelLateAcceptedOrders(now.minusMinutes(30));
    }

    // Trước khi nhận đơn, ẩn số nhà/tên đường (phần đầu) và chỉ hiện khu vực.
    private static String extractArea(String address) {
        if (address == null || address.isBlank()) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        for (String part : address.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                parts.add(trimmed);
            }
        }
        if (parts.size() <= 1) {
            return parts.isEmpty() ? "" : parts.get(0);
        }
        return String.join(", ", parts.subList(1, parts.size()));
    }

    // Lấy danh sách lời mời đang đến lượt của thợ và vẫn đang chờ nhận trong cơ sở dữ liệu.
    public static List<OfferDTO> findOffers(Long technicianId, LocalDateTime now) {
        if (technicianId == null || !currentLocations.containsKey(technicianId)) {
            return List.of();
        }
        List<Long> orderIds = new ArrayList<>();
        for (Map.Entry<Long, OrderQueue> entry : orderQueues.entrySet()) {
            if (technicianId.equals(entry.getValue().getInvited())) {
                orderIds.add(entry.getKey());
            }
        }

        List<OfferDTO> offers = new ArrayList<>();
        for (ServiceOrder order : orders.findPendingOffers(orderIds)) {
            OrderQueue queue = orderQueues.get(order.getServiceOrderId());
            if (queue == null) {
                continue;
            }
            long seconds = queue.remainingSeconds(technicianId, now);
            if (seconds <= 0) {
                continue;
            }
            String area = extractArea(order.getServiceLocation().getAddress());
            String appointmentText = "";
            if (order.getAppointmentTime() != null) {
                appointmentText = order.getAppointmentTime().format(APPOINTMENT_FORMAT);
            }
            offers.add(new OfferDTO(
                    order,
                    seconds,
                    order.calculateLaborCost(),
                    ScheduleService.repairMinutes(order),
                    area,
                    appointmentText
            ));
        }
        return offers;
    }

    // Khóa thợ để tránh trùng lịch và khóa đơn để tránh hai yêu cầu nhận trùng cùng lúc.
    public static boolean acceptOrder(Long orderId, Long technicianId, LocalDateTime now) {
        if (orderId == null || technicianId == null) {
            return false;
        }
        OrderQueue queue = orderQueues.get(orderId);
        if (queue == null || !queue.isTurn(technicianId, now)) {
            return false;
        }

        try (EntityManager em = JpaUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                Technician tech = technicians.lockTechnician(em, technicianId);
                ServiceOrderProcessing job = processingDAO.lockProcessing(em, orderId);
                if (!isReady(tech) || job == null || job.getProcessingStatus() != OrderProcessingStatus.PENDING_ACCEPTANCE) {
                    return false;
                }
                ServiceOrder order = job.getServiceOrder();
                if (order.getServiceDetails().isEmpty()) {
                    return false;
                }
                List<ServiceOrderProcessing> schedule = processingDAO.queryActiveOrdersForTechnicians(em, List.of(technicianId));
                if (!ScheduleService.isFree(schedule, order)) {
                    return false;
                }

                // Kiểm tra lại lượt mời trước khi commit phòng lúc chờ khóa thì lượt đã chuyển cho người khác.
                synchronized (queue) {
                    if (orderQueues.get(orderId) != queue || !queue.isTurn(technicianId, now)) {
                        return false;
                    }
                    job.setTechnician(tech);
                    job.setProcessingStatus(OrderProcessingStatus.ACCEPTED);
                    tx.commit();
                }
            } finally {
                if (tx.isActive()) {
                    tx.rollback();
                }
            }
        }
        removeQueue(orderId);
        OrderStatusWebSocket.notifyOrder(orderId);
        return true;
    }
}
