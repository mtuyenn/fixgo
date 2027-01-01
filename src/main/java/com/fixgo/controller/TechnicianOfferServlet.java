package com.fixgo.controller;

import com.fixgo.model.dto.OfferDTO;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.service.DispatchService;
import com.fixgo.service.ProfileService;
import com.fixgo.util.FormUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.List;

@WebServlet("/technician/offers")
public class TechnicianOfferServlet extends HttpServlet {
    private static final String OFFERS_URL = "/technician/offers";
    private final ProfileService profileService = new ProfileService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Account account = (Account) request.getAttribute("account");
        Technician technician = (Technician) account.getUser();
        Long technicianId = technician.getUserId();

        boolean ready = DispatchService.isReady(technician);

        List<OfferDTO> offers = List.of();
        if (ready) {
            offers = DispatchService.findOffers(technicianId, DispatchService.now());
        }

        request.setAttribute("ready", ready);
        request.setAttribute("offers", offers);
        request.setAttribute("walletBalance", profileService.getWalletBalance(technician));
        FormUtil.showMessages(request, "error", "acceptedOrderId");
        request.getRequestDispatcher("/WEB-INF/views/technician/offers.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {

        HttpSession session = request.getSession();
        Account account = (Account) request.getAttribute("account");
        Long technicianId = account.getUser().getUserId();
        String action = request.getParameter("action");
        String destination = OFFERS_URL;

        if ("availability".equals(action)) {
            destination = updateAvailability(request, session, technicianId);
        } else if ("accept".equals(action)) {
            Long orderId = FormUtil.positiveId(request.getParameter("orderId"));
            if (orderId == null) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }
            if (DispatchService.acceptOrder(orderId, technicianId, DispatchService.now())) {
                session.setAttribute("acceptedOrderId", orderId);
            } else {
                session.setAttribute("error", "Lời mời đã hết hạn hoặc thợ không còn đủ điều kiện nhận đơn.");
            }
        } else {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        response.sendRedirect(request.getContextPath() + destination);
    }

    private String updateAvailability(HttpServletRequest request, HttpSession session, Long technicianId) {
        String returnTo = request.getParameter("returnTo");
        boolean shortcut = "profile".equals(returnTo) || "my-orders".equals(returnTo);
        String ready = request.getParameter("ready");
        Location location = null;

        if (shortcut) {
            // Từ trang hồ sơ hoặc đơn của tôi, mở trang nhận đơn để lấy GPS khi bật sẵn sàng.
            if (DispatchService.getCurrentLocation(technicianId) == null) {
                return OFFERS_URL;
            }
        } else if ("true".equals(ready)) {
            location = FormUtil.location("Vị trí GPS", request.getParameter("latitude"), request.getParameter("longitude"));
            if (location == null) {
                session.setAttribute("error", "Bạn cần bật GPS và cho phép truy cập vị trí để tìm đơn hàng.");
                return OFFERS_URL;
            }
        } else if (!"false".equals(ready)) {
            session.setAttribute("error", "Vui lòng chọn lại trạng thái nhận đơn.");
            return OFFERS_URL;
        }

        String error = profileService.setAvailability(technicianId, location);
        if (error != null) {
            session.setAttribute("error", error);
        } else if (shortcut) {
            session.setAttribute("message", "Đã chuyển sang trạng thái Đang nghỉ.");
        }

        if ("my-orders".equals(returnTo)) {
            Long id = FormUtil.positiveId(request.getParameter("orderId"));
            return "/technician/my-orders" + (id == null ? "" : "?orderId=" + id);
        }
        return "profile".equals(returnTo) ? "/profile" : OFFERS_URL;
    }
}
