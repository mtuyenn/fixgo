package com.fixgo.controller;

import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.model.dao.ReviewDAO;
import com.fixgo.model.entity.order.Review;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.persistence.PersistenceException;

import java.io.IOException;

@WebServlet("/customer/review")
public class ReviewServlet extends HttpServlet {

    private final ServiceOrderDAO orderDAO = new ServiceOrderDAO();
    private final ReviewDAO reviewDAO = new ReviewDAO();

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);

        Account account = session == null
                ? null
                : (Account) session.getAttribute("account");

        if (account == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        if (account.getRole() != Role.CUSTOMER
                || account.getStatus() != AccountStatus.ACTIVE) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String orderIdText = request.getParameter("orderId");
        String ratingText = request.getParameter("rating");
        String comment = request.getParameter("comment");

        Long orderId;
        int rating;

        try {
            orderId = Long.valueOf(orderIdText);
            rating = Integer.parseInt(ratingText);
        } catch (NumberFormatException e) {
            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Mã đơn hoặc số sao không hợp lệ."
            );
            return;
        }

        if (orderId <= 0 || rating < 1 || rating > 5) {
            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Mã đơn phải hợp lệ và số sao phải từ 1 đến 5."
            );
            return;
        }

        if (comment == null) {
            comment = "";
        } else {
            comment = comment.trim();
        }

        if (comment.length() > 1000) {
            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Nhận xét không được quá 1000 ký tự."
            );
            return;
        }

        ServiceOrder order = orderDAO.findByIdWithDetails(orderId);

        if (order == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        // Chỉ khách đặt đơn mới được đánh giá.
        if (!order.getCustomer().getUserId().equals(account.getUser().getUserId())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        if (order.getProcessing() == null
                || order.getProcessing().getProcessingStatus()
                != OrderProcessingStatus.COMPLETED) {
            response.sendError(
                    HttpServletResponse.SC_CONFLICT,
                    "Chỉ có thể đánh giá đơn đã hoàn thành."
            );
            return;
        }

        // Các bước kiểm tra và lưu đánh giá sẽ thêm tiếp ở đây.
        if (reviewDAO.findByOrderId(orderId) != null) {
            response.sendError(
                    HttpServletResponse.SC_CONFLICT,
                    "Đơn hàng này đã được đánh giá."
            );
            return;
        }

        try {
            Review review = new Review(order, rating, comment);
            reviewDAO.save(review);

            response.setStatus(HttpServletResponse.SC_CREATED);
            response.setContentType("text/plain; charset=UTF-8");
            response.getWriter().println("Đã gửi đánh giá thành công.");

        } catch (PersistenceException e) {
            // Hai yêu cầu cùng lúc có thể cùng vượt qua bước kiểm tra phía trên.
            if (reviewDAO.findByOrderId(orderId) != null) {
                response.sendError(
                        HttpServletResponse.SC_CONFLICT,
                        "Đơn hàng này đã được đánh giá."
                );
                return;
            }

            getServletContext().log("Không thể lưu đánh giá", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }
}
