package com.fixgo.service;

import com.fixgo.model.dao.ReviewDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.dao.ServiceOrderProcessingDAO;
import com.fixgo.model.dao.TechnicianDAO;
import com.fixgo.model.dto.CandidateDTO;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.entity.order.Review;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.BookingType;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class DispatchService {
    // bán kính Trái Đất (km)
    public static final double EARTH_RADIUS_KM = 6371;
    // hoa hồng 15% tiền công
    public static final BigDecimal COMMISSION_RATE = new BigDecimal("0.15");
    // số giây mỗi đợt
    public static final int INSTANT_WAVE_SECONDS = 60;
    public static final int SCHEDULED_WAVE_SECONDS = 600;
    // bán kính lớn nhất (km)
    public static final double MAX_RADIUS_KM = 12;
    // trọng số: khoảng cách, uy tín, cân bằng tải
    public static final double[] WEIGHTS = {0.35, 0.35, 0.3};
    // bán kính mỗi đợt (km)
    public static final double[] RADIUS_KM = {3, 7, 12};
    // số thợ được mời mỗi đợt
    public static final int[] TOP_N = {3, 6, 9};
    // số đánh giá ảo
    public static final int BAYES_C = 5;

    // số dư ví >= 15% tiền công
    public static boolean hasEnoughBalance(BigDecimal balance, BigDecimal laborCost) {
        BigDecimal commission = laborCost.multiply(COMMISSION_RATE);
        return (balance.compareTo(commission) >= 0);
    }

    // khoảng cách theo công thức Haversine
    public static double distanceKm(Location a, Location b) {
        double dLat = Math.toRadians(b.getLatitude() - a.getLatitude());
        double dLng = Math.toRadians(b.getLongitude() - a.getLongitude());
        double h = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(a.getLatitude()))
                * Math.cos(Math.toRadians(b.getLatitude()))
                * Math.pow(Math.sin(dLng / 2), 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(h));
    }

    // đợt hiện tại: 1, 2 hoặc 3
    public static int waveNumber(LocalDateTime bookingTime, LocalDateTime now, BookingType bookingType) {
        long elapsedSeconds = Duration.between(bookingTime, now).getSeconds();
        if(bookingType == BookingType.INSTANT_BOOKING) {
            long wave = elapsedSeconds / INSTANT_WAVE_SECONDS + 1;
            if (wave > 3) {
                return 3;
            }
            return (int) wave;
        } else {
            long wave = elapsedSeconds / SCHEDULED_WAVE_SECONDS + 1;
            if (wave > 3) {
                return 3;
            }
            return (int) wave;
        }
    }

    // bán kính của đợt (km)
    public static double radiusOf(int wave) {
        return RADIUS_KM[wave - 1];
    }

    // số thợ được mời của đợt
    public static int topOf(int wave) {
        return TOP_N[wave - 1];
    }

    // điểm khoảng cách
    public static double distanceScore(double distance) {
        return 1 - distance / MAX_RADIUS_KM;
    }

    // điểm uy tín theo trung bình Bayes
    public static double ratingScore(int totalStars, int reviewCount, double systemRating) {
        double R_Bayes = (BAYES_C * systemRating + totalStars) / (BAYES_C + reviewCount);
        return R_Bayes / 5;
    }

    // điểm cân bằng tải
    public static double loadScore(int ordersToday, int minOrders) {
        return (1.0 + minOrders) / (1.0 + ordersToday);
    }

    // điểm tổng
    public static double totalScore(double distanceScore, double ratingScore, double loadScore) {
        return WEIGHTS[0] * distanceScore + WEIGHTS[1] * ratingScore + WEIGHTS[2] * loadScore;
    }

    // tiền công của đơn
    public static BigDecimal laborCost(ServiceOrder order) {
        BigDecimal total = BigDecimal.ZERO;
        for (ServiceOrderDetail detail : order.getServiceDetails()) {
            BigDecimal quantity = new BigDecimal(detail.getQuantity());
            total = total.add(detail.getUnitPriceAtBooking().multiply(quantity));
        }
        return total;
    }

    // lấy các thợ của nhóm dịch vụ kèm số liệu từ database
    public static List<CandidateDTO> createCandidates(Long categoryId, LocalDateTime now) {
        TechnicianDAO technicianDAO = new TechnicianDAO();
        ReviewDAO reviewDAO = new ReviewDAO();
        ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();

        LocalDateTime startOfDay = now.toLocalDate().atStartOfDay();
        LocalDateTime sevenDaysAgo = now.minusDays(7);

        List<CandidateDTO> candidates = new ArrayList<>();
        for (Technician technician : technicianDAO.findAvailableByCategory(categoryId)) {
            Long id = technician.getUserId();

            List<Review> reviews = reviewDAO.findByTechnicianId(id);
            int totalStars = 0;
            for (Review review : reviews) {
                totalStars += review.getRating();
            }

            CandidateDTO c = new CandidateDTO();
            c.setTechnician(technician);
            c.setTotalStars(totalStars);
            c.setReviewCount(reviews.size());
            c.setActiveOrders(processingDAO.findActiveByTechnicianId(id));
            c.setOrdersToday(processingDAO.countOrdersSince(id, startOfDay));
            c.setOrdersLast7Days(processingDAO.countOrdersSince(id, sevenDaysAgo));
            candidates.add(c);
        }
        return candidates;
    }

    // danh sách thợ được mời, điểm cao đứng trước
    public static List<CandidateDTO> findCandidates(ServiceOrder order, List<CandidateDTO> candidates,
                                                    BigDecimal laborCost, double systemRating,
                                                    LocalDateTime now) {
        int wave = waveNumber(order.getBookingTime(), now, order.getBookingType());
        double radius = radiusOf(wave);
        int top = topOf(wave);

        // lọc thợ
        List<CandidateDTO> validList = new ArrayList<>();
        for (CandidateDTO c : candidates) {
            // thợ chưa ghim vị trí thì bỏ qua
            if (c.getTechnician().getBaseLocation() == null) {
                continue;
            }
            double distance = distanceKm(c.getTechnician().getBaseLocation(), order.getServiceLocation());
            c.setDistance(distance);
            BigDecimal balance = c.getTechnician().getWallet().getBalance();

            if (distance <= radius && hasEnoughBalance(balance, laborCost)
                    && ScheduleService.isFree(c.getActiveOrders(), order)) {
                validList.add(c);
            }
        }

        // tìm số đơn ít nhất trong ngày
        int minOrders = Integer.MAX_VALUE;
        for (CandidateDTO c : validList) {
            if (c.getOrdersToday() < minOrders) {
                minOrders = c.getOrdersToday();
            }
        }

        // chấm điểm
        for (CandidateDTO c : validList) {
            double distanceScore = distanceScore(c.getDistance());
            double ratingScore = ratingScore(c.getTotalStars(), c.getReviewCount(), systemRating);
            double loadScore = loadScore(c.getOrdersToday(), minOrders);
            c.setScore(totalScore(distanceScore, ratingScore, loadScore));
        }

        // sắp xếp rồi lấy top thợ đầu tiên
        Collections.sort(validList);
        List<CandidateDTO> result = new ArrayList<>();
        for (int i = 0; i < validList.size() && i < top; i++) {
            result.add(validList.get(i));
        }
        return result;
    }

    // thợ có đang được mời nhận đơn này không
    public static boolean isInvited(ServiceOrder order, Long technicianId, LocalDateTime now) {
        ServiceOrderProcessing processing = order.getProcessing();
        if (processing.getProcessingStatus() != OrderProcessingStatus.PENDING_ACCEPTANCE
                || now.isAfter(processing.getAcceptanceDeadline())) {
            return false;
        }

        // các dịch vụ trong đơn cùng một nhóm nên lấy nhóm của dịch vụ đầu tiên
        Long categoryId = order.getServiceDetails().get(0).getService().getServiceCategory().getCategoryId();
        double systemRating = new ReviewDAO().getSystemRating();
        List<CandidateDTO> candidates = createCandidates(categoryId, now);

        for (CandidateDTO c : findCandidates(order, candidates, laborCost(order), systemRating, now)) {
            if (c.getTechnician().getUserId().equals(technicianId)) {
                return true;
            }
        }
        return false;
    }

    // các đơn đang mời thợ này
    public static List<ServiceOrder> findOffers(Long technicianId, LocalDateTime now) {
        ServiceOrderDAO orderDAO = new ServiceOrderDAO();
        List<ServiceOrder> offers = new ArrayList<>();
        for (ServiceOrder pending : orderDAO.findByStatus(OrderProcessingStatus.PENDING_ACCEPTANCE)) {
            ServiceOrder order = orderDAO.findByIdWithDetails(pending.getServiceOrderId());
            if (isInvited(order, technicianId, now)) {
                offers.add(order);
            }
        }
        return offers;
    }

    // thợ nhận đơn, trả về false nếu đơn đã có người khác nhận hoặc thợ không đủ điều kiện
    public static boolean acceptOrder(Long orderId, Long technicianId, LocalDateTime now) {
        ServiceOrder order = new ServiceOrderDAO().findByIdWithDetails(orderId);
        if (order == null || !isInvited(order, technicianId, now)) {
            return false;
        }

        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            // khóa dòng của thợ, thợ bấm nhận 2 đơn cùng lúc thì phải chờ nhau
            Technician technician = em.find(Technician.class, technicianId, LockModeType.PESSIMISTIC_WRITE);

            // kiểm tra lại lịch và số dư ví
            List<ServiceOrderProcessing> activeOrders =
                    new ServiceOrderProcessingDAO().findActiveByTechnicianId(technicianId);
            int rows = 0;
            if (ScheduleService.isFree(activeOrders, order)
                    && hasEnoughBalance(technician.getWallet().getBalance(), laborCost(order))) {
                // chỉ cập nhật khi đơn chưa có ai nhận
                String jpql = "UPDATE ServiceOrderProcessing p "
                        + "SET p.technician = :technician, p.processingStatus = :accepted "
                        + "WHERE p.serviceOrderId = :orderId AND p.processingStatus = :pending";
                rows = em.createQuery(jpql)
                        .setParameter("technician", technician)
                        .setParameter("accepted", OrderProcessingStatus.ACCEPTED)
                        .setParameter("orderId", orderId)
                        .setParameter("pending", OrderProcessingStatus.PENDING_ACCEPTANCE)
                        .executeUpdate();
            }
            tx.commit();
            return rows == 1;
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }
}
