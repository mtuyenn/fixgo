package com.fixgo.service;

import com.fixgo.model.dao.CustomerDAO;
import com.fixgo.model.dao.ServiceDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.dto.BookingFormDTO;
import com.fixgo.model.dto.BookingRequestDTO;
import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Customer;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.BookingType;
import com.fixgo.util.FormUtil;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

public class BookingService {
    private final CustomerDAO customerDAO = new CustomerDAO();
    private final ServiceDAO serviceDAO = new ServiceDAO();
    private final ServiceOrderDAO orderDAO = new ServiceOrderDAO();

    public BookingFormDTO loadFormData(long customerId, long serviceId) {
        Service selected = serviceDAO.findById(serviceId);
        if (selected == null) {
            return null;
        }
        Customer customer = customerDAO.findByIdWithAddresses(customerId);
        ServiceCategory category = selected.getServiceCategory();
        List<Service> services = new ArrayList<>(category.getServices());
        services.remove(selected);
        services.add(0, selected);
        return new BookingFormDTO(
                selected,
                customer == null ? List.of() : customer.getAddresses(),
                services,
                CatalogService.categoryLabel(category)
        );
    }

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

    // Session chỉ giữ form mới nhất. Mã riêng giúp nhận ra tab cũ dù chọn cùng dịch vụ.
    public static class BookingForm {
        private final long customerId;
        private final long primaryServiceId;
        private final String token = UUID.randomUUID().toString();
        private Long orderId;

        public BookingForm(long customerId, long primaryServiceId) {
            this.customerId = customerId;
            this.primaryServiceId = primaryServiceId;
        }

        public String getToken() {
            return token;
        }
    }

    public long submit(long customerId, BookingForm form, String token, BookingRequestDTO request) {
        if (form == null || form.customerId != customerId || !form.token.equals(token)) throw new ExpiredForm();

        // Hai lần bấm đặt cùng lúc chỉ lưu một đơn.
        synchronized (form) {
            if (form.orderId == null) form.orderId = create(form, request);
            return form.orderId;
        }
    }

    private long create(BookingForm form, BookingRequestDTO input) {
        BookingType type = readBookingType(input.getBookingType());
        LocalDateTime now = DispatchService.now();
        LocalDateTime appointment = appointmentTime(type, input.getDate(), input.getTime(), now);

        try (EntityManager em = JpaUtil.getEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                Customer customer = customerDAO.findById(em, form.customerId);
                if (customer == null) throw new InvalidBooking("Không tìm thấy hồ sơ khách hàng.");

                ServiceOrder order = new ServiceOrder();
                order.setCustomer(customer);
                order.setServiceLocation(readAddress(customer, input));
                order.setBookingType(type);
                order.setBookingTime(now);
                order.setAppointmentTime(appointment);
                addServices(em, order, form.primaryServiceId, input);
                new ServiceOrderProcessing(order).setAcceptanceDeadline(DispatchService.acceptanceDeadline(order));
                orderDAO.save(em, order);
                tx.commit();
                return order.getServiceOrderId();
            } finally {
                if (tx.isActive()) tx.rollback();
            }
        }
    }

    // Đọc từng dòng một lần. Chỉ lưu giá từ CSDL sau khi đối chiếu với giá khách vừa xem.
    private void addServices(EntityManager em, ServiceOrder order, long primaryId, BookingRequestDTO input) {
        String[] ids = input.getServiceIds();
        String[] quantities = input.getQuantities();
        String[] prices = input.getPrices();

        if (ids == null || quantities == null || prices == null
                || ids.length != quantities.length || ids.length != prices.length) {
            throw new InvalidBooking("Danh sách dịch vụ chưa hợp lệ.");
        }

        Service primary = serviceDAO.findById(em, primaryId);
        if (primary == null) throw new InvalidBooking("Dịch vụ đã chọn không còn trong danh mục.");

        Long categoryId = primary.getServiceCategory().getCategoryId();
        HashSet<Long> selected = new HashSet<>();
        long minutes = 0;

        for (int i = 0; i < ids.length; i++) {
            long id;
            int quantity;
            BigDecimal price;

            try {
                id = Long.parseLong(ids[i]);
                quantity = Integer.parseInt(quantities[i]);
                price = new BigDecimal(prices[i]);

                if (id <= 0 || !selected.add(id) || quantity < 1 || price.signum() < 0) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException e) {
                throw new InvalidBooking("Kiểm tra lại dịch vụ và số lượng. Mỗi số lượng phải là số nguyên dương.");
            }

            Service service = serviceDAO.findById(em, id);
            if (service == null || !categoryId.equals(service.getServiceCategory().getCategoryId())) {
                throw new InvalidBooking("Chỉ có thể đặt các dịch vụ còn hoạt động trong cùng một nhóm.");
            }
            if (service.getUnitPrice().compareTo(price) != 0) {
                throw new InvalidBooking("Đơn giá đã thay đổi. Vui lòng mở lại danh mục để kiểm tra giá mới.");
            }
            minutes += (long) quantity * service.getEstimatedDuration();
            if (minutes > Integer.MAX_VALUE) {
                throw new InvalidBooking("Tổng thời lượng vượt quá giới hạn. Vui lòng giảm số lượng.");
            }
            new ServiceOrderDetail(order, service, service.getUnitPrice(), quantity);
        }
        if (!selected.contains(primaryId)) throw new InvalidBooking("Đơn phải có dịch vụ đã chọn từ danh mục.");
    }

    private Location readAddress(Customer customer, BookingRequestDTO input) {
        if (input.getAddress() == null || input.getLatitude() == null || input.getLongitude() == null) {
            throw new InvalidBooking("Hãy chọn địa điểm sửa chữa.");
        }

        Location location = FormUtil.location(input.getAddress().strip(), input.getLatitude(), input.getLongitude());
        if (location == null || location.getAddress().length() > 255) {
            throw new InvalidBooking("Địa chỉ hoặc tọa độ chưa hợp lệ.");
        }

        if ("pin".equals(input.getLocationSource())) return location;
        if (!"saved".equals(input.getLocationSource())) throw new InvalidBooking("Hãy chọn địa điểm sửa chữa.");
        
        Location saved = customer.findAddress(location);
        if (saved == null) throw new InvalidBooking("Địa chỉ đã lưu đã thay đổi. Vui lòng chọn lại địa chỉ.");
        return new Location(saved.getAddress(), saved.getLatitude(), saved.getLongitude());
    }

    private BookingType readBookingType(String value) {
        if ("INSTANT_BOOKING".equals(value)) return BookingType.INSTANT_BOOKING;
        if ("SCHEDULED_BOOKING".equals(value)) return BookingType.SCHEDULED_BOOKING;
        throw new InvalidBooking("Hãy chọn Đặt ngay hoặc Đặt lịch hẹn.");
    }

    private LocalDateTime appointmentTime(BookingType type, String date, String time, LocalDateTime now) {
        if (type == BookingType.INSTANT_BOOKING) return now;
        if (date == null || time == null || !date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")
                || !time.matches("[0-9]{2}:[0-9]{2}")) {
            throw new InvalidBooking("Chọn đủ ngày và giờ hẹn.");
        }
        try {
            LocalDateTime appointment = LocalDateTime.parse(date + "T" + time);
            LocalTime hour = appointment.toLocalTime();
            if (!appointment.isAfter(now) || hour.isBefore(LocalTime.of(8, 0)) || hour.isAfter(LocalTime.of(18, 0))) {
                throw new InvalidBooking("Lịch hẹn phải ở tương lai và trong khung 08:00–18:00 theo giờ Việt Nam.");
            }
            return appointment;
        } catch (DateTimeParseException e) {
            throw new InvalidBooking("Ngày hoặc giờ hẹn không hợp lệ.");
        }
    }
}
