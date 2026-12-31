package com.fixgo.controller;

import com.fixgo.model.dao.ServiceCategoryDAO;
import com.fixgo.model.entity.identity.Account;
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
import com.fixgo.model.dao.QualificationProfileDAO;
import com.fixgo.model.enumeration.ApprovalStatus;
import jakarta.persistence.PersistenceException;
import com.fixgo.model.dao.AccountDAO;
import com.fixgo.model.dao.AdminDAO;
import java.security.SecureRandom;
import java.util.Base64;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@WebServlet({"/admin/services", "/admin/users"})
public class AdminServlet extends HttpServlet {

    private final ServiceCategoryDAO categoryDAO = new ServiceCategoryDAO();
    private final ServiceDAO serviceDAO = new ServiceDAO();
    private final QualificationProfileDAO profileDAO = new QualificationProfileDAO();
    private final AccountDAO accountDAO = new AccountDAO();
    private final AdminDAO adminDAO = new AdminDAO();

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        // AuthFilter đã kiểm tra đăng nhập, trạng thái và vai trò admin.
        HttpSession session = request.getSession(false);
        if (session == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        synchronized (session) {
            if (session.getAttribute("adminCsrf") == null) {
                byte[] token = new byte[32];
                new SecureRandom().nextBytes(token);
                session.setAttribute("adminCsrf", Base64.getUrlEncoder().withoutPadding().encodeToString(token));
            }
        }

        if (request.getServletPath().equals("/admin/users")) {

            String email = request.getParameter("email");
            String roleText = request.getParameter("role");

            Role selectedRole = null;
            if (roleText != null && !roleText.isBlank()) {
                try {
                    selectedRole = Role.valueOf(roleText);
                } catch (IllegalArgumentException e) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                    return;
                }
            }

            request.setAttribute("accounts", accountDAO.search(email, selectedRole));

            var pendingProfiles = profileDAO.findByApprovalStatus(ApprovalStatus.PENDING_APPROVAL);
            request.setAttribute("pendingProfiles", pendingProfiles);

            Map<Long, String> technicianEmails = new HashMap<>();
            if (!pendingProfiles.isEmpty()) {
                for (Account technicianAccount : accountDAO.findByRole(Role.TECHNICIAN)) {
                    if (technicianAccount.getUser() != null) {
                        technicianEmails.put(technicianAccount.getUser().getUserId(), technicianAccount.getEmail());
                    }
                }
            }
            request.setAttribute("technicianEmails", technicianEmails);

            request.getRequestDispatcher("/WEB-INF/views/admin_users.jsp")
                    .forward(request, response);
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
        request.getRequestDispatcher("/WEB-INF/views/admin_services.jsp")
                .forward(request, response);
    }

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        String action = request.getParameter("action");

        // AuthFilter đã kiểm tra quyền; lấy tài khoản để ghi nhận người thao tác.
        HttpSession session = request.getSession(false);
        Account account = session == null
                ? null
                : (Account) session.getAttribute("account");

        if (account == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        String expectedToken = (String) session.getAttribute("adminCsrf");
        String submittedToken = request.getParameter("csrfToken");
        if (expectedToken == null || submittedToken == null || !java.security.MessageDigest.isEqual(
                expectedToken.getBytes(StandardCharsets.UTF_8), submittedToken.getBytes(StandardCharsets.UTF_8))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Yêu cầu không hợp lệ. Vui lòng tải lại trang.");
            return;
        }

        if (request.getServletPath().equals("/admin/users")) {

            if ("lockAccount".equals(action) || "unlockAccount".equals(action)) {
                try {
                    Long targetAccountId = Long.valueOf(request.getParameter("accountId"));
                    boolean lock = "lockAccount".equals(action);

                    boolean updated = adminDAO.updateAccountStatus(
                            account.getAccountId(),
                            targetAccountId,
                            lock
                    );

                    if (!updated) {
                        response.sendError(
                                HttpServletResponse.SC_CONFLICT,
                                "Không thể thay đổi trạng thái tài khoản này."
                        );
                        return;
                    }

                    String emailFilter = request.getParameter("email");
                    String roleFilter = request.getParameter("role");
                    response.sendRedirect(request.getContextPath() + "/admin/users?tab=accounts&email="
                            + URLEncoder.encode(emailFilter == null ? "" : emailFilter, StandardCharsets.UTF_8)
                            + "&role=" + URLEncoder.encode(roleFilter == null ? "" : roleFilter, StandardCharsets.UTF_8));

                } catch (NumberFormatException e) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                }

                return;
            }

            ApprovalStatus status;

            if ("approveProfile".equals(action)) {
                status = ApprovalStatus.APPROVED;
            } else if ("rejectProfile".equals(action)) {
                status = ApprovalStatus.REJECTED;
            } else {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }

            try {
                Long profileId = Long.valueOf(request.getParameter("profileId"));

                String certificate = request.getParameter("certificate");
                if (certificate == null) throw new NumberFormatException();
                int years = Integer.parseInt(request.getParameter("experienceYears"));
                boolean updated = adminDAO.updateProfileStatus(
                        profileId,
                        account.getAccountId(),
                        status, certificate, years
                );

                if (!updated) {
                    response.sendError(
                            HttpServletResponse.SC_CONFLICT,
                            "Hồ sơ đã thay đổi hoặc được xử lý. Vui lòng tải lại trang để kiểm tra."
                    );
                    return;
                }

                response.sendRedirect(request.getContextPath() + "/admin/users");

            } catch (NumberFormatException e) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            }

            return;
        }

        if ("editCategory".equals(action) || "deleteCategory".equals(action)
                || "deleteService".equals(action)) {
            updateCatalog(request, response, action);
            return;
        }

        if ("editService".equals(action)) {
            if (request.getParameter("unitPrice") == null || request.getParameter("estimatedDuration") == null) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST); return;
            }
            try {
                Long serviceId = Long.valueOf(request.getParameter("serviceId"));
                String serviceName = request.getParameter("serviceName");
                BigDecimal unitPrice = new BigDecimal(request.getParameter("unitPrice"));
                int duration = Integer.parseInt(request.getParameter("estimatedDuration"));

                if (!isValidService(serviceName, unitPrice, duration)) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                    return;
                }

                Service service = serviceDAO.findById(serviceId);

                if (service == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }

                service.setServiceName(serviceName.trim());
                service.setUnitPrice(unitPrice);
                service.setEstimatedDuration(duration);

                Long categoryId = service.getServiceCategory().getCategoryId();

                serviceDAO.update(service);

                response.sendRedirect(
                        request.getContextPath()
                                + "/admin/services?categoryId=" + categoryId
                );
                return;

            } catch (NumberFormatException e) {
                response.sendError(
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Thông tin dịch vụ không hợp lệ."
                );
                return;
            }
        }

        if ("addService".equals(action)) {
            if (request.getParameter("unitPrice") == null || request.getParameter("estimatedDuration") == null) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST); return;
            }
            try {
                Long categoryId = Long.valueOf(request.getParameter("categoryId"));
                String serviceName = request.getParameter("serviceName");
                BigDecimal unitPrice = new BigDecimal(request.getParameter("unitPrice"));
                int duration = Integer.parseInt(request.getParameter("estimatedDuration"));

                if (!isValidService(serviceName, unitPrice, duration)) {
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

            } catch (NumberFormatException e) {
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

        if (categoryName == null || categoryName.isBlank() || categoryName.trim().length() > 255) {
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

    static boolean isValidService(String name, BigDecimal price, int duration) {
        return name != null && !name.isBlank() && name.trim().length() <= 255
                && price.signum() >= 0 && price.scale() <= 2
                && price.precision() - price.scale() <= 13 && duration > 0;
    }

    private void updateCatalog(HttpServletRequest request, HttpServletResponse response, String action)
            throws IOException {
        Long id;
        try {
            id = Long.valueOf(request.getParameter("deleteService".equals(action) ? "serviceId" : "categoryId"));
            if (id <= 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã không hợp lệ.");
            return;
        }

        String categoryName = request.getParameter("categoryName");
        if ("editCategory".equals(action)
                && (categoryName == null || categoryName.isBlank() || categoryName.trim().length() > 255)) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Tên nhóm không hợp lệ.");
            return;
        }

        try {
            var result = adminDAO.updateCatalog(action, id, categoryName);
            if (result.status() == AdminDAO.CatalogStatus.NOT_FOUND) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            String url = request.getContextPath() + "/admin/services";
            if (result.categoryId() != null) url += "?categoryId=" + result.categoryId();
            if (result.status() == AdminDAO.CatalogStatus.SERVICE_IN_USE) url += "&error=serviceInUse";
            if (result.status() == AdminDAO.CatalogStatus.CATEGORY_IN_USE) url += "&error=categoryInUse";
            response.sendRedirect(url);
        } catch (PersistenceException e) {
            getServletContext().log("Không thể cập nhật danh mục dịch vụ", e);
            response.sendError(HttpServletResponse.SC_CONFLICT, "Không thể cập nhật dữ liệu; vui lòng tải lại và thử lại.");
        }
    }
}
