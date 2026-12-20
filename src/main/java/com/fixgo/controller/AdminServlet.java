package com.fixgo.controller;

import com.fixgo.model.dao.ServiceCategoryDAO;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.Role;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

@WebServlet("/admin/services")
public class AdminServlet extends HttpServlet {

    private final ServiceCategoryDAO categoryDAO = new ServiceCategoryDAO();

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        // Không tạo session mới nếu người dùng chưa đăng nhập.
        HttpSession session = request.getSession(false);

        Account account = null;
        if (session != null) {
            account = (Account) session.getAttribute("account");
        }

        // Chưa đăng nhập thì chuyển sang trang đăng nhập.
        if (account == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        // Chỉ cho tài khoản admin đang hoạt động truy cập.
        if (account.getRole() != Role.ADMIN
                || account.getStatus() != AccountStatus.ACTIVE) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        // Lấy tất cả nhóm và các dịch vụ thuộc mỗi nhóm.
                var categories = categoryDAO.findAllWithServices();
                request.setAttribute("categories", categories);

                String categoryIdText = request.getParameter("categoryId");

        // Mặc định chọn nhóm đầu tiên nếu danh sách không rỗng.
                if (!categories.isEmpty()) {
                    request.setAttribute("selectedCategory", categories.get(0));
                }

        // Nếu người dùng bấm chọn nhóm, tìm nhóm có ID tương ứng.
                if (categoryIdText != null && !categoryIdText.isBlank()) {
                    try {
                        Long categoryId = Long.valueOf(categoryIdText);

                        for (var category : categories) {
                            if (category.getCategoryId().equals(categoryId)) {
                                request.setAttribute("selectedCategory", category);
                                break;
                            }
                        }
                    } catch (NumberFormatException e) {
                        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                        return;
                    }
                }

        // Chuyển dữ liệu sang JSP.
        request.getRequestDispatcher("/WEB-INF/admin_services.jsp")
                .forward(request, response);
    }
}