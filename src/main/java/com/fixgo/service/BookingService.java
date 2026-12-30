package com.fixgo.service;

import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.identity.Customer;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.BookingType;
import com.fixgo.model.enumeration.Role;
import com.fixgo.util.JpaUtil;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

public class BookingService {
    private static final ZoneId BOOKING_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final Consumer<ServiceOrder> queueCreator;

    public BookingService() {
        this(DispatchService::createQueue);
    }

    public BookingService(Consumer<ServiceOrder> queueCreator) {
        this.queueCreator = Objects.requireNonNull(queueCreator);
    }

    private record Line(long serviceId, int quantity, BigDecimal reviewedPrice) {}

    private record AddressChoice(String source, String address, double latitude, double longitude) {}

    public record BookingRequest(String[] serviceIds, String[] quantities, String[] prices,
                                 String locationSource, String address, String latitude, String longitude,
                                 String bookingType, String date, String time) {}

    public static class InvalidBooking extends IllegalArgumentException {
        public InvalidBooking(String message) {
            super(message);
        }
    }

    public static class ExpiredForm extends InvalidBooking {
        public ExpiredForm() {
            super("Phiên đặt đơn đã hết. Vui lòng mở lại danh mục.");
        }
    }

    public static class BookingForms {
        private final LinkedHashMap<String, BookingForm> forms = new LinkedHashMap<>();

        public synchronized String open(long accountId, long serviceId) {
            String token = UUID.randomUUID().toString();
            forms.put(token, new BookingForm(accountId, serviceId));
            if (forms.size() > 32) {
                forms.pollFirstEntry();
            }
            return token;
        }

        private synchronized BookingForm find(String token) {
            return forms.get(token);
        }
    }

    private static class BookingForm {
        private final long accountId;
        private final long primaryServiceId;
        private Long orderId;
        private boolean queued;

        private BookingForm(long accountId, long primaryServiceId) {
            this.accountId = accountId;
            this.primaryServiceId = primaryServiceId;
        }
    }

    // Hai yêu cầu gửi lại từ cùng một form dùng chung kết quả; tách riêng bước tạo hàng chờ để thử lại khi lỗi.
    public long submit(long accountId, BookingForms forms, String token, BookingRequest request) {
        BookingForm form = forms == null ? null : forms.find(token);
        if (form == null || form.accountId != accountId) {
            throw new ExpiredForm();
        }
        synchronized (form) {
            if (form.orderId == null) {
                BookingType type = readBookingType(request.bookingType());
                form.orderId = create(accountId, form.primaryServiceId, readLines(request, form.primaryServiceId),
                        readAddress(request), type, readTime(request.date(), request.time(), type));
            }
            if (!form.queued) {
                startDispatch(form.orderId);
                form.queued = true;
            }
            return form.orderId;
        }
    }

    // Nạp lại đơn đã lưu kèm chi tiết dịch vụ và nhóm để thử lại tạo hàng chờ điều phối.
    private void startDispatch(long orderId) {
        try (var em = JpaUtil.getEntityManager()) {
            List<ServiceOrder> orders = em.createQuery(
                            "SELECT DISTINCT o FROM ServiceOrder o "
                                    + "LEFT JOIN FETCH o.serviceDetails d "
                                    + "LEFT JOIN FETCH d.service s "
                                    + "LEFT JOIN FETCH s.serviceCategory "
                                    + "LEFT JOIN FETCH o.processing "
                                    + "WHERE o.serviceOrderId = :id",
                            ServiceOrder.class)
                    .setParameter("id", orderId)
                    .getResultList();
            if (!orders.isEmpty()) {
                queueCreator.accept(orders.get(0));
            }
        }
    }

    // Lưu đơn, các dòng dịch vụ và trạng thái ban đầu trong cùng một giao dịch.
    private long create(long accountId, long primaryServiceId, List<Line> lines, AddressChoice choice,
                       BookingType type, LocalDateTime requestedTime) {
        try (var em = JpaUtil.getEntityManager()) {
            var transaction = em.getTransaction();
            transaction.begin();
            try {
                Account account = em.find(Account.class, accountId);
                if (account == null || account.getStatus() != AccountStatus.ACTIVE
                        || account.getRole() != Role.CUSTOMER || account.getUser() == null) {
                    throw new InvalidBooking("Tài khoản khách hàng không còn khả dụng.");
                }
                Customer customer = em.find(Customer.class, account.getUser().getUserId());
                if (customer == null) {
                    throw new InvalidBooking("Không tìm thấy hồ sơ khách hàng.");
                }
                Location location = resolveAddress(customer, choice);
                Service primaryService = em.find(Service.class, primaryServiceId);
                if (primaryService == null) {
                    throw new InvalidBooking("Dịch vụ đã chọn không còn trong danh mục.");
                }

                LocalDateTime now = LocalDateTime.now(BOOKING_ZONE);
                LocalDateTime appointment = resolveTime(type, requestedTime, now);
                var order = new ServiceOrder();
                order.setCustomer(customer);
                order.setServiceLocation(location);
                order.setBookingType(type);
                order.setBookingTime(now);
                order.setAppointmentTime(appointment);

                var identifiers = em.getEntityManagerFactory().getPersistenceUnitUtil();
                Object categoryId = identifiers.getIdentifier(primaryService.getServiceCategory());
                long totalMinutes = 0;
                for (Line line : lines) {
                    Service service = em.find(Service.class, line.serviceId());
                    if (service == null || !categoryId.equals(identifiers.getIdentifier(service.getServiceCategory()))) {
                        throw new InvalidBooking("Chỉ có thể đặt các dịch vụ còn hoạt động trong cùng một nhóm.");
                    }
                    BigDecimal price = service.getUnitPrice();
                    if (price.compareTo(line.reviewedPrice()) != 0) {
                        throw new InvalidBooking("Đơn giá đã thay đổi. Vui lòng mở lại danh mục để kiểm tra giá mới.");
                    }
                    totalMinutes += (long) line.quantity() * service.getEstimatedDuration();
                    if (totalMinutes > Integer.MAX_VALUE) {
                        throw new InvalidBooking("Tổng thời lượng vượt quá giới hạn. Vui lòng giảm số lượng.");
                    }
                    new ServiceOrderDetail(order, service, price, line.quantity());
                }

                new ServiceOrderProcessing(order).setAcceptanceDeadline(DispatchService.acceptanceDeadline(order));
                em.persist(order);
                transaction.commit();
                return order.getServiceOrderId();
            } finally {
                if (transaction.isActive()) {
                    transaction.rollback();
                }
            }
        }
    }

    private List<Line> readLines(BookingRequest request, long primaryServiceId) {
        String[] ids = request.serviceIds();
        String[] quantities = request.quantities();
        String[] prices = request.prices();
        if (ids == null || quantities == null || prices == null
                || ids.length != quantities.length || ids.length != prices.length) {
            throw new InvalidBooking("Danh sách dịch vụ chưa hợp lệ.");
        }
        var serviceIds = new HashSet<Long>();
        var lines = new ArrayList<Line>();
        try {
            for (int i = 0; i < ids.length; i++) {
                long id = Long.parseLong(ids[i]);
                int quantity = Integer.parseInt(quantities[i]);
                BigDecimal price = new BigDecimal(prices[i]);
                if (id <= 0 || !serviceIds.add(id) || quantity < 1 || price.signum() < 0) {
                    throw new NumberFormatException();
                }
                lines.add(new Line(id, quantity, price));
            }
        } catch (NumberFormatException e) {
            throw new InvalidBooking("Kiểm tra lại dịch vụ và số lượng. Mỗi số lượng phải là số nguyên dương.");
        }
        if (!serviceIds.contains(primaryServiceId)) {
            throw new InvalidBooking("Đơn phải có dịch vụ đã chọn từ danh mục.");
        }
        return lines;
    }

    private AddressChoice readAddress(BookingRequest request) {
        if (request.address() == null || request.latitude() == null || request.longitude() == null) {
            throw new InvalidBooking("Hãy chọn địa điểm sửa chữa.");
        }
        try {
            return new AddressChoice(request.locationSource(), request.address().strip(),
                    Double.parseDouble(request.latitude()), Double.parseDouble(request.longitude()));
        } catch (NumberFormatException e) {
            throw new InvalidBooking("Tọa độ địa điểm chưa hợp lệ.");
        }
    }

    private BookingType readBookingType(String value) {
        for (BookingType type : BookingType.values()) {
            if (type.name().equals(value)) {
                return type;
            }
        }
        throw new InvalidBooking("Hãy chọn Đặt ngay hoặc Đặt lịch hẹn.");
    }

    private LocalDateTime readTime(String date, String time, BookingType type) {
        if (type == BookingType.INSTANT_BOOKING) {
            return null;
        }
        if (date == null || time == null || !date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")
                || !time.matches("[0-9]{2}:[0-9]{2}")) {
            throw new InvalidBooking("Chọn đủ ngày và giờ hẹn.");
        }
        try {
            return LocalDateTime.parse(date + "T" + time);
        } catch (DateTimeParseException e) {
            throw new InvalidBooking("Ngày hoặc giờ hẹn không hợp lệ.");
        }
    }

    private Location resolveAddress(Customer customer, AddressChoice choice) {
        if (choice.address().isBlank() || choice.address().length() > 255
                || !Double.isFinite(choice.latitude()) || !Double.isFinite(choice.longitude())
                || Math.abs(choice.latitude()) > 90 || Math.abs(choice.longitude()) > 180) {
            throw new InvalidBooking("Địa chỉ hoặc tọa độ chưa hợp lệ.");
        }
        if ("pin".equals(choice.source())) {
            return new Location(choice.address(), choice.latitude(), choice.longitude());
        }
        if ("saved".equals(choice.source())) {
            for (Location saved : customer.getAddresses()) {
                if (saved != null && saved.getAddress() != null && saved.getAddress().strip().equals(choice.address())
                        && saved.getLatitude() != null && saved.getLatitude() == choice.latitude()
                        && saved.getLongitude() != null && saved.getLongitude() == choice.longitude()) {
                    return new Location(saved.getAddress(), saved.getLatitude(), saved.getLongitude());
                }
            }
            throw new InvalidBooking("Địa chỉ đã lưu đã thay đổi. Vui lòng chọn lại địa chỉ.");
        }
        throw new InvalidBooking("Hãy chọn địa điểm sửa chữa.");
    }

    private LocalDateTime resolveTime(BookingType type, LocalDateTime requested, LocalDateTime now) {
        if (type == BookingType.INSTANT_BOOKING) {
            return now;
        }
        if (requested == null || !requested.isAfter(now)
                || requested.toLocalTime().isBefore(LocalTime.of(8, 0))
                || requested.toLocalTime().isAfter(LocalTime.of(18, 0))) {
            throw new InvalidBooking("Lịch hẹn phải ở tương lai và trong khung 08:00–18:00 theo giờ Việt Nam.");
        }
        return requested;
    }
}
