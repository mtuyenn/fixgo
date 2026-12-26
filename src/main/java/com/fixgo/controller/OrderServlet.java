package com.fixgo.controller;

import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.service.BookingService;
import com.fixgo.service.BookingService.BookingForms;
import com.fixgo.service.BookingService.BookingRequest;
import com.fixgo.service.BookingService.ExpiredForm;
import com.fixgo.service.BookingService.InvalidBooking;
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
    private static final String BOOKING_FORMS = "bookingForms";
    private final BookingService bookingService = new BookingService();
    private final OrderPageService orderPageService = new OrderPageService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String action = request.getParameter("action");
        boolean newForm = "new".equals(action);
        boolean orderList = "list".equals(action);
        boolean orderDetail = "detail".equals(action);
        if (!newForm && !orderList && !orderDetail && !"created".equals(action)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        long serviceId = 0;
        if (newForm) {
            String id = request.getParameter("serviceId");
            if (id == null) {
                response.sendRedirect(request.getContextPath() + "/services");
                return;
            }
            try {
                serviceId = Long.parseLong(id);
                if (serviceId <= 0) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException e) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                request.setAttribute("serviceError", "Mã dịch vụ không hợp lệ.");
                request.getRequestDispatcher("/order_form.jsp").forward(request, response);
                return;
            }
        }

        HttpSession session = request.getSession(false);
        Account account = session == null ? null : (Account) session.getAttribute("account");
        if (account == null && (newForm || orderList || orderDetail)) {
            String next = newForm ? "/login?next=order&serviceId=" + serviceId : "/login?next=orders";
            response.sendRedirect(request.getContextPath() + next);
            return;
        }
        if (account == null || account.getRole() != Role.CUSTOMER || account.getStatus() != AccountStatus.ACTIVE) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        long customerId = account.getUser().getUserId();
        response.setHeader("Cache-Control", "no-store");
        Map<String, Object> attributes;
        String view;
        switch (action) {
            case "new" -> {
                view = "/order_form.jsp";
                attributes = orderPageService.bookingForm(customerId, serviceId);
                if (attributes == null) {
                    response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                    attributes = Map.of("serviceError", "Dịch vụ này không còn trong danh mục.");
                } else {
                    BookingForms forms;
                    synchronized (session) {
                        forms = (BookingForms) session.getAttribute(BOOKING_FORMS);
                        if (forms == null) {
                            forms = new BookingForms();
                            session.setAttribute(BOOKING_FORMS, forms);
                        }
                    }
                    request.setAttribute("bookingToken", forms.open(account.getAccountId(), serviceId));
                }
            }
            case "list" -> {
                view = "/order_list.jsp";
                attributes = orderPageService.orderList(customerId, request.getParameter("q"),
                        request.getParameter("period"), request.getParameter("from"), request.getParameter("to"));
                if (attributes.containsKey("listError")) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                }
            }
            case "detail" -> {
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
            default -> {
                view = "/order_created.jsp";
                long orderId;
                try {
                    orderId = Long.parseLong(request.getParameter("id"));
                } catch (NumberFormatException e) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                    return;
                }
                attributes = orderPageService.createdOrder(customerId, orderId);
                if (attributes == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
            }
        }
        attributes.forEach(request::setAttribute);
        request.getRequestDispatcher(view).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        String action = request.getParameter("action");
        if ("cancel".equals(action)) {
            handleCancel(request, response);
            return;
        }
        String error;
        int status;
        HttpSession session = request.getSession(false);
        Account account = session == null ? null : (Account) session.getAttribute("account");
        if (!"create".equals(action)) {
            status = HttpServletResponse.SC_NOT_FOUND;
            error = "Thao tác đặt đơn không hợp lệ.";
        } else if (account == null) {
            status = HttpServletResponse.SC_UNAUTHORIZED;
            error = "Phiên đăng nhập đã hết. Vui lòng đăng nhập lại.";
        } else if (account.getRole() != Role.CUSTOMER || account.getStatus() != AccountStatus.ACTIVE) {
            status = HttpServletResponse.SC_FORBIDDEN;
            error = "Tài khoản này không thể đặt đơn.";
        } else {
            BookingRequest booking = new BookingRequest(request.getParameterValues("serviceId"),
                    request.getParameterValues("quantity"), request.getParameterValues("reviewedPrice"),
                    request.getParameter("locationSource"), request.getParameter("address"),
                    request.getParameter("latitude"), request.getParameter("longitude"),
                    request.getParameter("bookingType"), request.getParameter("appointmentDate"),
                    request.getParameter("appointmentTime"));
            try {
                long orderId = bookingService.submit(account.getAccountId(),
                        (BookingForms) session.getAttribute(BOOKING_FORMS), request.getParameter("bookingToken"), booking);
                response.setStatus(HttpServletResponse.SC_CREATED);
                response.setHeader("Location", response.encodeRedirectURL(request.getContextPath()
                        + "/customer/orders?action=created&id=" + orderId));
                return;
            } catch (ExpiredForm e) {
                status = HttpServletResponse.SC_FORBIDDEN;
                error = e.getMessage();
            } catch (InvalidBooking e) {
                status = HttpServletResponse.SC_BAD_REQUEST;
                error = e.getMessage();
            } catch (RuntimeException e) {
                log("Không thể lưu đơn sửa chữa", e);
                status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
                error = "Chưa thể đặt đơn. Vui lòng thử lại.";
            }
        }
        response.setStatus(status);
        response.setContentType("text/plain; charset=UTF-8");
        response.getWriter().write(error);
    }

    private void handleCancel(HttpServletRequest request, HttpServletResponse response) throws IOException {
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
