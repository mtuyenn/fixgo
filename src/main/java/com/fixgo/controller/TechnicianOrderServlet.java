package com.fixgo.controller;

import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.enumeration.AvailabilityStatus;
import com.fixgo.service.DispatchService;
import com.fixgo.service.ProfileService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionBindingEvent;
import jakarta.servlet.http.HttpSessionBindingListener;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;

@WebServlet("/technician/orders")
public class TechnicianOrderServlet extends HttpServlet {
    static final String GPS_SESSION = "offersGps";
    private static final String OFFERS_URL = "/technician/orders";
    private static final String OFFER_CARDS_JSP = "/WEB-INF/views/offer-cards.jsp";
    private static final DateTimeFormatter APPOINTMENT_FORMAT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");
    private final ProfileService profileService = new ProfileService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false); // không tự tạo session mới nếu chưa có
        Account account = null;
        if (session != null) {
            account = (Account) session.getAttribute("account");
        }
        if (account == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        Long technicianId = account.getUser().getUserId();
        request.setAttribute("formatter", APPOINTMENT_FORMAT);

        Technician technician = profileService.getTechnician(technicianId);
        if (technician == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Location currentLocation = DispatchService.getCurrentLocation(technicianId);
        boolean ready = technician.getAvailabilityStatus() == AvailabilityStatus.AVAILABLE && currentLocation != null;
        List<DispatchService.Offer> offers = List.of();
        if (ready) {
            offers = DispatchService.findOffers(technicianId, DispatchService.now());
        }
        request.setAttribute("offers", offers);
        if ("cards".equals(request.getParameter("view"))) {
            response.setHeader("X-FixGo-Ready", Boolean.toString(ready));
            request.getRequestDispatcher(OFFER_CARDS_JSP).forward(request, response);
            return;
        }

        request.setAttribute("ready", ready);
        request.setAttribute("walletBalance", profileService.getWalletBalance(technicianId));
        request.setAttribute("error", session.getAttribute("error"));
        request.setAttribute("acceptedOrderId", session.getAttribute("acceptedOrderId"));
        session.removeAttribute("error");
        session.removeAttribute("acceptedOrderId");

        request.getRequestDispatcher("/offers.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false);
        Account account = null;
        if (session != null) {
            account = (Account) session.getAttribute("account");
        }
        if (account == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        Long technicianId = account.getUser().getUserId();
        String action = request.getParameter("action");
        if ("availability".equals(action)) {
            updateAvailability(request, session, technicianId);
            response.sendRedirect(request.getContextPath() + OFFERS_URL);
            return;
        }
        if (!"accept".equals(action)) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        Long orderId = readOrderId(request);
        if (orderId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        if (DispatchService.acceptOrder(orderId, technicianId, DispatchService.now())) {
            session.setAttribute("acceptedOrderId", orderId);
        } else {
            session.setAttribute("error", "Lời mời đã hết hạn hoặc thợ không còn đủ điều kiện nhận đơn.");
        }
        response.sendRedirect(request.getContextPath() + OFFERS_URL);
    }

    private Long readOrderId(HttpServletRequest request) {
        try {
            long orderId = Long.parseLong(request.getParameter("orderId"));
            if (orderId <= 0) {
                return null;
            }
            return orderId;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void updateAvailability(HttpServletRequest request, HttpSession session, Long technicianId) {
        Location location = null;
        String ready = request.getParameter("ready");
        if (!"true".equals(ready) && !"false".equals(ready)) {
            session.setAttribute("error", "Vui lòng chọn lại trạng thái nhận đơn.");
            return;
        }
        if ("true".equals(ready)) {
            location = readLocation(request.getParameter("latitude"), request.getParameter("longitude"));
            if (location == null) {
                session.setAttribute("error", "Bạn cần bật GPS và cho phép truy cập vị trí để tìm đơn hàng.");
                return;
            }
        }

        String error = profileService.setAvailability(technicianId, location);
        if (error != null) {
            session.setAttribute("error", error);
        } else if (location == null) {
            session.removeAttribute(GPS_SESSION);
        } else {
            try {
                session.setAttribute(GPS_SESSION, new ReadyLocation(technicianId, location));
            } catch (IllegalStateException e) {
                DispatchService.clearCurrentLocation(technicianId, location);
            }
        }
    }

    static Location readLocation(String latitudeText, String longitudeText) {
        if (latitudeText == null || longitudeText == null) {
            return null;
        }
        try {
            double latitude = Double.parseDouble(latitudeText);
            double longitude = Double.parseDouble(longitudeText);
            if (Double.isFinite(latitude) && Double.isFinite(longitude)) {
                return new Location("Vị trí GPS", latitude, longitude);
            }
        } catch (IllegalArgumentException ignored) {
            // Giá trị ngoài khoảng cho phép hoặc sai định dạng.
        }
        return null;
    }

    static class ReadyLocation implements HttpSessionBindingListener {
        private final Long technicianId;
        private Location location;

        private ReadyLocation(Long technicianId, Location location) {
            this.technicianId = technicianId;
            this.location = location;
        }

        synchronized Location current(Long userId) {
            if (!technicianId.equals(userId)) {
                return null;
            }

            Location currentLocation = DispatchService.getCurrentLocation(userId);
            // Cùng đối tượng nghĩa là vị trí vẫn thuộc phiên này.
            if (location != currentLocation) {
                return null;
            }
            return location;
        }

        synchronized boolean update(Location next) {
            if (location == null) {
                return false;
            }
            Location saved = DispatchService.updateCurrentLocation(technicianId, location, next);
            if (saved == null) {
                return false;
            }
            location = saved;
            return true;
        }

        @Override
        public void valueUnbound(HttpSessionBindingEvent event) {
            Location previous;
            synchronized (this) {
                previous = location;
                location = null;
            }
            if (previous != null) {
                DispatchService.clearCurrentLocation(technicianId, previous);
            }
        }
    }
}
