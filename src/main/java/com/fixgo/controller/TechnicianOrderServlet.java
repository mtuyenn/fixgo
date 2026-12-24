package com.fixgo.controller;

import com.fixgo.model.entity.identity.Account;
import com.fixgo.service.DispatchService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@WebServlet("/technician/orders")
public class TechnicianOrderServlet extends HttpServlet {

    // trang đơn chờ nhận
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        Account account = (Account) session.getAttribute("account");
        if (account == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        Long technicianId = account.getUser().getUserId();
        request.setAttribute("offers", DispatchService.findOffers(technicianId, LocalDateTime.now()));
        request.setAttribute("formatter", DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy"));

        // thông báo chỉ hiện một lần
        request.setAttribute("message", session.getAttribute("message"));
        session.removeAttribute("message");

        request.getRequestDispatcher("/offers.jsp").forward(request, response);
    }

    // thợ bấm nút Nhận
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        Account account = (Account) session.getAttribute("account");

        if (account == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        String action = request.getParameter("action");
        if ("accept".equals(action)) {
            Long orderId;
            try {
                orderId = Long.valueOf(request.getParameter("orderId"));
            } catch (NumberFormatException e) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }
            if (orderId <= 0) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }

            Long technicianId = account.getUser().getUserId();

            if (DispatchService.acceptOrder(orderId, technicianId, LocalDateTime.now())) {
                session.setAttribute("message", "Nhận đơn thành công.");
            } else {
                session.setAttribute("message", "Đơn đã có thợ khác nhận hoặc bạn không còn được mời.");
            }
        }
        response.sendRedirect(request.getContextPath() + "/technician/orders");
    }
}
