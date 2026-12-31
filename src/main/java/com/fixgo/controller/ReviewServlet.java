package com.fixgo.controller;

import com.fixgo.model.dao.ReviewDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.order.Review;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.util.FormUtil;
import jakarta.persistence.PersistenceException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

@WebServlet("/customer/review")
public class ReviewServlet extends HttpServlet {

    private final ServiceOrderDAO orderDAO = new ServiceOrderDAO();
    private final ReviewDAO reviewDAO = new ReviewDAO();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");

        Account account = (Account) request.getAttribute("account");
        Long orderId = FormUtil.positiveId(request.getParameter("orderId"));
        Long rating = FormUtil.positiveId(request.getParameter("rating"));
        if (orderId == null || rating == null || rating > 5) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã đơn phải hợp lệ và số sao phải từ 1 đến 5.");
            return;
        }

        String comment = request.getParameter("comment");
        comment = comment == null ? "" : comment.trim();
        if (comment.length() > 1000) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Nhận xét không được quá 1000 ký tự.");
            return;
        }

        ServiceOrder order = orderDAO.findByIdWithDetails(orderId);

        if (order == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        // Chỉ khách đặt đơn mới được đánh giá.
        if (!order.belongsToCustomer(account.getUser().getUserId())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        if (order.getProcessing() == null
                || order.getProcessing().getProcessingStatus()
                != OrderProcessingStatus.COMPLETED) {
            response.sendError(HttpServletResponse.SC_CONFLICT, "Chỉ có thể đánh giá đơn đã hoàn thành.");
            return;
        }

        if (reviewDAO.findByOrderId(orderId) != null) {
            response.sendError(HttpServletResponse.SC_CONFLICT, "Đơn hàng này đã được đánh giá.");
            return;
        }

        try {
            Review review = new Review(order, rating.intValue(), comment);
            reviewDAO.save(review);

            response.setStatus(HttpServletResponse.SC_CREATED);
            response.setContentType("text/plain; charset=UTF-8");
            response.getWriter().println("Đã gửi đánh giá thành công.");

        } catch (PersistenceException e) {
            // Hai yêu cầu cùng lúc có thể cùng vượt qua bước kiểm tra phía trên.
            if (reviewDAO.findByOrderId(orderId) != null) {
                response.sendError(HttpServletResponse.SC_CONFLICT, "Đơn hàng này đã được đánh giá.");
                return;
            }

            getServletContext().log("Không thể lưu đánh giá", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }
}
