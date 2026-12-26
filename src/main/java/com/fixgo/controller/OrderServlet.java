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
        boolean orderList = "list".equals(action);
        boolean orderDetail = "detail".equals(action);
        if (!orderList && !orderDetail) {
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
        Map<String, Object> attributes;
        String view;
        if (orderList) {
            view = "/order_list.jsp";
            attributes = orderPageService.orderList(customerId, request.getParameter("q"),
                    request.getParameter("period"), request.getParameter("from"), request.getParameter("to"));
            if (attributes.containsKey("listError")) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            }
        } else {
            view = "/order_detail.jsp";
            long orderId;
            try {
                orderId = Long.parseLong(request.getParameter("id"));
            } catch (NumberFormatException e) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }
            attributes = orderPageService.orderDetail(customerId, orderId);
            if (attributes == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            request.setAttribute("hasInvoiceTemplate",
                    getServletContext().getResource("/parts/invoice.jsp") != null);
            Object detailMessage = session.getAttribute("detailMessage");
            if (detailMessage != null) {
                request.setAttribute("detailMessage", detailMessage);
                session.removeAttribute("detailMessage");
            }
        }
        attributes.forEach(request::setAttribute);
        request.getRequestDispatcher(view).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        if (!"cancel".equals(request.getParameter("action"))) {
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
        long orderId;
        try {
            orderId = Long.parseLong(request.getParameter("orderId"));
        } catch (NumberFormatException e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        Boolean cancelled = orderPageService.cancelOrder(account.getUser().getUserId(), orderId);
        if (cancelled == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        session.setAttribute("detailMessage", Boolean.TRUE.equals(cancelled)
                ? "Đã hủy đơn thành công."
                : "Không thể hủy đơn vì thợ đã xuất phát hoặc đơn đã kết thúc.");
        response.sendRedirect(request.getContextPath() + "/customer/orders?action=detail&id=" + orderId);
    }
}
