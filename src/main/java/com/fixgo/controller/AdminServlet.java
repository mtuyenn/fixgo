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
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.dao.ServiceDAO;
import com.fixgo.model.entity.catalog.Service;
import java.math.BigDecimal;

import java.io.IOException;

@WebServlet("/admin/services")
public class AdminServlet extends HttpServlet {

    private final ServiceCategoryDAO categoryDAO = new ServiceCategoryDAO();
    private final ServiceDAO serviceDAO = new ServiceDAO();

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
        request.getRequestDispatcher("/admin_services.jsp")
                .forward(request, response);
    }

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        String action = request.getParameter("action");

        // Kiểm tra quyền trước khi cho phép thêm nhóm.
        HttpSession session = request.getSession(false);
        Account account = session == null
                ? null
                : (Account) session.getAttribute("account");

        if (account == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        if (account.getRole() != Role.ADMIN
                || account.getStatus() != AccountStatus.ACTIVE) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        if ("addService".equals(action)) {
            try {
                Long categoryId = Long.valueOf(request.getParameter("categoryId"));
                String serviceName = request.getParameter("serviceName");
                BigDecimal unitPrice = new BigDecimal(request.getParameter("unitPrice"));
                int duration = Integer.parseInt(request.getParameter("estimatedDuration"));

                if (serviceName == null || serviceName.isBlank()
                        || serviceName.trim().length() > 255
                        || unitPrice.signum() < 0
                        || unitPrice.scale() > 2
                        || unitPrice.precision() - unitPrice.scale() > 13
                        || duration <= 0) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                    return;
                }

                ServiceCategory category = categoryDAO.findByIdWithServices(categoryId);

                if (category == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }

                Service service = new Service(
                        serviceName.trim(),
                        unitPrice,
                        duration,
                        category
                );

                serviceDAO.save(service);

                response.sendRedirect(
                        request.getContextPath()
                                + "/admin/services?categoryId=" + categoryId
                );
                return;

            } catch (NumberFormatException | NullPointerException e) {
                response.sendError(
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Thông tin dịch vụ không hợp lệ."
                );
                return;
            }
        }

        if (!"addCategory".equals(action)) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        String categoryName = request.getParameter("categoryName");

        if (categoryName == null || categoryName.isBlank()) {
            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Tên nhóm dịch vụ không được để trống."
            );
            return;
        }

        ServiceCategory category = new ServiceCategory();
        category.setCategoryName(categoryName.trim());

        categoryDAO.save(category);

        response.sendRedirect(request.getContextPath() + "/admin/services");
    }

}