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
import com.fixgo.model.enumeration.AvailabilityStatus;
import com.fixgo.model.enumeration.BookingType;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.util.JpaUtil;
import com.fixgo.websocket.OrderStatusWebSocket;
import com.fixgo.websocket.TechnicianOfferSocket;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class DispatchService {
    public static final double MAX_RADIUS_KM = 12;
    private static final int OFFER_SECONDS = 60;
    public static final int BAYES_C = 5;
    private static final ZoneId BOOKING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private static final TechnicianDAO technicians = new TechnicianDAO();
    private static final ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
    private static final ServiceOrderDAO orders = new ServiceOrderDAO();
    private static final ReviewDAO reviews = new ReviewDAO();

    // Mỗi đơn có một hàng đợi trong RAM.
    private static final Map<Long, OrderQueue> orderQueues = new ConcurrentHashMap<>();
    // GPS được lấy một lần khi thợ bật sẵn sàng.
    private static final Map<Long, Location> currentLocations = new ConcurrentHashMap<>();

    public static Location getCurrentLocation(Long technicianId) {
        return currentLocations.get(technicianId);
    }

    public static boolean isReady(Technician technician) {
        return technician != null && technician.getAvailabilityStatus() == AvailabilityStatus.AVAILABLE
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

    public static void clearCurrentLocation(Long technicianId, Location location) {
        if (currentLocations.remove(technicianId, location)) {
            TechnicianOfferSocket.offersChanged(technicianId);
        }
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(BOOKING_ZONE);
    }

    private static Long categoryId(ServiceOrder order) {
        return order.getServiceDetails().getFirst().getService().getServiceCategory().getCategoryId();
    }

    // Bước 1. Lưu khoảng cách của từng thợ gần khách, rồi loại thợ vướng lịch.
    private static Map<Long, Double> findCandidates(ServiceOrder order) {
        Map<Long, Double> distances = new HashMap<>();
        for (Long id : technicians.findAvailableIdsByCategory(categoryId(order))) {
            Location gps = currentLocations.get(id);
            if (gps == null) continue;
            double km = gps.distanceTo(order.getServiceLocation());
            if (km <= MAX_RADIUS_KM) distances.put(id, km);
        }
        if (distances.isEmpty()) return distances;

        for (ServiceOrderProcessing job : processingDAO.findActiveOrdersByTechnicians(distances.keySet())) {
            if (ScheduleService.blocksOrder(job, order)) {
                distances.remove(job.getTechnician().getUserId());
            }
        }
        return distances;
    }

    public static double distanceScore(double distance) {
        return 1 - distance / MAX_RADIUS_KM;
    }

    // Thợ chưa có đánh giá bắt đầu với mức trung bình của hệ thống.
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

    // Bước 2. Chấm điểm một lần rồi đưa thợ vào hàng đợi ưu tiên.
    private static PriorityQueue<CandidateDTO> rank(Map<Long, Double> distances, LocalDateTime time) {
        Set<Long> ids = distances.keySet();
        Map<Long, Integer> counts = processingDAO.countOrdersTodayByTechnicians(ids, time.toLocalDate().atStartOfDay());
        Map<Long, ReviewDAO.RatingStats> ratings = reviews.findRatingStatsByTechnicians(ids);
        double average = reviews.getSystemRating();

        PriorityQueue<CandidateDTO> candidates = new PriorityQueue<>(DispatchService::compareCandidates);
        for (Long id : ids) {
            ReviewDAO.RatingStats rating = ratings.getOrDefault(id, new ReviewDAO.RatingStats(0, 0));
            double distance = distanceScore(distances.get(id));
            double quality = ratingScore(rating.totalStars(), rating.reviewCount(), average);
            double load = loadScore(counts.getOrDefault(id, 0));
            candidates.offer(new CandidateDTO(id, totalScore(distance, quality, load)));
        }
        return candidates;
    }

    public static int compareCandidates(CandidateDTO first, CandidateDTO second) {
        int byScore = Double.compare(second.score(), first.score());
        if (byScore != 0) return byScore;
        return first.technicianId().compareTo(second.technicianId());
    }

    public static LocalDateTime acceptanceDeadline(ServiceOrder order) {
        int minutes = order.getBookingType() == BookingType.INSTANT_BOOKING ? 10 : 30;
        return order.getBookingTime().plusMinutes(minutes);
    }

    // Bước 3. Mỗi đơn chỉ mời một thợ. Hết lượt thì lấy người tiếp theo trong hàng đợi.
    private static class OrderQueue {
        final PriorityQueue<CandidateDTO> waiting;
        // Servlet đọc người được mời trong lúc Listener có thể chuyển lượt.
        volatile Long invited;
        LocalDateTime start;
        LocalDateTime end;

        OrderQueue(PriorityQueue<CandidateDTO> waiting, LocalDateTime now, LocalDateTime deadline) {
            this.waiting = waiting;
            next(now, deadline);
        }

        void next(LocalDateTime now, LocalDateTime deadline) {
            invited = null;
            while (!waiting.isEmpty()) {
                Long id = waiting.poll().technicianId();
                if (currentLocations.containsKey(id)) {
                    invited = id;
                    break;
                }
            }
            start = now;
            end = now.plusSeconds(OFFER_SECONDS);
            if (end.isAfter(deadline)) end = deadline;
        }

        boolean isTurn(Long id, LocalDateTime now) {
            return id.equals(invited) && !now.isBefore(start) && now.isBefore(end);
        }
    }

    public static void removeQueue(Long orderId) {
        OrderQueue queue = orderQueues.remove(orderId);
        if (queue != null) TechnicianOfferSocket.offersChanged(queue.invited);
    }

    private static void cancelPendingOrder(Long orderId) {
        processingDAO.cancelIfPending(orderId);
        removeQueue(orderId);
        OrderStatusWebSocket.notifyOrder(orderId);
    }

    private static void inviteFirst(Long id, LocalDateTime now, LocalDateTime deadline) {
        if (currentLocations.isEmpty()) return;

        // Đơn có thể đã bị khách hủy sau lúc Listener lấy danh sách chờ.
        ServiceOrder order = orders.findByIdWithDetails(id);
        if (order == null || order.getServiceDetails().isEmpty()) return;
        ServiceOrderProcessing job = order.getProcessing();
        if (job == null || job.getProcessingStatus() != OrderProcessingStatus.PENDING_ACCEPTANCE) return;

        Map<Long, Double> candidates = findCandidates(order);
        if (candidates.isEmpty()) return;
        OrderQueue queue = new OrderQueue(rank(candidates, now), now, deadline);
        if (queue.invited != null) {
            orderQueues.put(id, queue);
            TechnicianOfferSocket.offersChanged(queue.invited);
        }
    }

    // Listener gọi mỗi 5 giây. Đơn chưa tìm thấy thợ được tìm lại đến hết hạn.
    public static void processPendingOrders(LocalDateTime now) {
        for (ServiceOrderProcessing job : processingDAO.findByStatus(OrderProcessingStatus.PENDING_ACCEPTANCE)) {
            LocalDateTime deadline = job.getAcceptanceDeadline();
            if (deadline == null) continue;
            Long id = job.getServiceOrderId();
            if (!now.isBefore(deadline)) {
                cancelPendingOrder(id);
                continue;
            }

            OrderQueue queue = orderQueues.get(id);
            if (queue == null) {
                inviteFirst(id, now, deadline);
                continue;
            }

            // Thợ tắt GPS hoặc hết 60 giây thì chuyển lượt.
            Long previous;
            Long next;
            synchronized (queue) {
                previous = queue.invited;
                if (previous == null) continue;
                if (now.isBefore(queue.end) && currentLocations.containsKey(previous)) continue;
                queue.next(now, deadline);
                next = queue.invited;
            }
            TechnicianOfferSocket.offersChanged(previous);
            if (next == null) {
                cancelPendingOrder(id);
            } else {
                TechnicianOfferSocket.offersChanged(next);
            }
        }
    }

    public static void cancelLateAcceptedOrders(LocalDateTime now) {
        processingDAO.cancelLateAcceptedOrders(now.minusMinutes(30));
    }

    public record Offer(ServiceOrder order, long remainingMillis, BigDecimal laborCost, String area) {
        public long remainingSeconds() {
            return (remainingMillis + 999) / 1000;
        }

        public int getRepairMinutes() {
            return ScheduleService.repairMinutes(order);
        }
    }

    // Trước khi nhận đơn, chỉ hiện tên khu vực như "Phường Bến Nghé" hoặc "Quận 1".
    private static String extractArea(String address) {
        List<String> areaParts = new ArrayList<>();
        for (String part : address.split(",")) {
            String name = part.strip();
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.matches("(phường|quận)\\s+\\d+")) {
                areaParts.add(name);
                continue;
            }
            for (String prefix : List.of("phường", "xã", "quận", "huyện", "thị xã", "thành phố", "tp.", "tp")) {
                if (!lower.startsWith(prefix)) continue;
                String rest = name.substring(prefix.length()).stripLeading();
                if (!rest.isEmpty() && Character.isLetter(rest.codePointAt(0))) areaParts.add(name);
                break;
            }
        }
        return String.join(", ", areaParts);
    }

    // Chỉ hiển thị lời mời còn lượt và đơn vẫn đang chờ trong cơ sở dữ liệu.
    public static List<Offer> findOffers(Long technicianId, LocalDateTime now) {
        if (technicianId == null || !currentLocations.containsKey(technicianId)) return List.of();
        List<Long> ids = new ArrayList<>();
        for (var entry : orderQueues.entrySet()) {
            if (technicianId.equals(entry.getValue().invited)) ids.add(entry.getKey());
        }

        List<Offer> offers = new ArrayList<>();
        for (ServiceOrder order : orders.findPendingOffers(ids)) {
            OrderQueue queue = orderQueues.get(order.getServiceOrderId());
            if (queue == null) continue;
            long remaining;
            synchronized (queue) {
                if (!queue.isTurn(technicianId, now)) continue;
                remaining = Duration.between(now, queue.end).toMillis();
            }
            String area = extractArea(order.getServiceLocation().getAddress());
            offers.add(new Offer(order, remaining, order.calculateLaborCost(), area));
        }
        return offers;
    }

    // Khóa thợ để tránh trùng lịch, khóa đơn để tránh hai người cùng nhận.
    public static boolean acceptOrder(Long orderId, Long technicianId, LocalDateTime requestedAt) {
        if (orderId == null || technicianId == null) return false;
        OrderQueue queue = orderQueues.get(orderId);
        if (queue == null || !technicianId.equals(queue.invited)) return false;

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
                if (order.getServiceDetails().isEmpty()
                        || !technicians.isEligibleForCategory(em, technicianId, categoryId(order))) return false;
                List<ServiceOrderProcessing> schedule = processingDAO.queryActiveOrdersForTechnicians(em, List.of(technicianId));
                if (!ScheduleService.isFree(schedule, order)) return false;

                // Sau khi chờ khóa, lượt mời có thể đã hết.
                synchronized (queue) {
                    if (orderQueues.get(orderId) != queue || !queue.isTurn(technicianId, requestedAt)
                            || !queue.isTurn(technicianId, now())) return false;
                    job.setTechnician(tech);
                    job.setProcessingStatus(OrderProcessingStatus.ACCEPTED);
                    tx.commit();
                }
            } finally {
                if (tx.isActive()) tx.rollback();
            }
        }
        removeQueue(orderId);
        OrderStatusWebSocket.notifyOrder(orderId);
        return true;
    }
}
