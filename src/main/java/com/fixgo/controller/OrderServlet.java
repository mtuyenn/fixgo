package com.fixgo.controller;

import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.service.OrderPageService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Map;

@WebServlet("/customer/orders")
public class OrderServlet extends HttpServlet {
    private final OrderPageService orderPageService = new OrderPageService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String action = request.getParameter("action");
        if (!"list".equals(action)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        HttpSession session = request.getSession(false);
        Account account = session == null ? null : (Account) session.getAttribute("account");
        if (account == null) {
            response.sendRedirect(request.getContextPath() + "/login?next=orders");
            return;
        }
        if (account.getRole() != Role.CUSTOMER || account.getStatus() != AccountStatus.ACTIVE) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        long customerId = account.getUser().getUserId();
        response.setHeader("Cache-Control", "no-store");
        Map<String, Object> attributes = orderPageService.orderList(customerId, request.getParameter("q"),
                request.getParameter("period"), request.getParameter("from"), request.getParameter("to"));
        if (attributes.containsKey("listError")) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        }
        attributes.forEach(request::setAttribute);
        request.getRequestDispatcher("/order_list.jsp").forward(request, response);
    }
}
