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
import com.fixgo.model.dao.QualificationProfileDAO;
import com.fixgo.model.enumeration.ApprovalStatus;
import com.fixgo.model.entity.identity.Admin;
import com.fixgo.model.entity.identity.QualificationProfile;
import com.fixgo.util.JpaUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceException;
import com.fixgo.model.dao.AccountDAO;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@WebServlet({"/admin/services", "/admin/users"})
public class AdminServlet extends HttpServlet {

    private final ServiceCategoryDAO categoryDAO = new ServiceCategoryDAO();
    private final ServiceDAO serviceDAO = new ServiceDAO();
    private final QualificationProfileDAO profileDAO = new QualificationProfileDAO();
    private final AccountDAO accountDAO = new AccountDAO();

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

        if (request.getServletPath().equals("/admin/users")) {

            String email = request.getParameter("email");
            String roleText = request.getParameter("role");

            var accounts = accountDAO.findAll();

            if (email != null && !email.isBlank()) {
                String keyword = email.trim().toLowerCase();

                accounts = accounts.stream()
                        .filter(item -> item.getEmail().toLowerCase().contains(keyword))
                        .toList();
            }

            if (roleText != null && !roleText.isBlank()) {
                try {
                    Role selectedRole = Role.valueOf(roleText);

                    accounts = accounts.stream()
                            .filter(item -> item.getRole() == selectedRole)
                            .toList();

                } catch (IllegalArgumentException e) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                    return;
                }
            }

            request.setAttribute("accounts", accounts);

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

            request.getRequestDispatcher("/admin_users.jsp")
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

        if (request.getServletPath().equals("/admin/users")) {

            if ("lockAccount".equals(action) || "unlockAccount".equals(action)) {
                try {
                    Long targetAccountId = Long.valueOf(request.getParameter("accountId"));
                    boolean lock = "lockAccount".equals(action);

                    boolean updated = updateAccountStatus(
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

                    response.sendRedirect(request.getContextPath() + "/admin/users");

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

                boolean updated = updateProfileStatus(
                        profileId,
                        account.getAccountId(),
                        status
                );

                if (!updated) {
                    response.sendError(
                            HttpServletResponse.SC_CONFLICT,
                            "Hồ sơ không tồn tại, đã được xử lý hoặc tài khoản không hợp lệ."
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
            try {
                Long serviceId = Long.valueOf(request.getParameter("serviceId"));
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

                Service service = serviceDAO.findById(serviceId);

                if (service == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }

                service.setServiceName(serviceName.trim());
                service.setUnitPrice(unitPrice);
                service.setEstimatedDuration(duration);

                Long categoryId = Long.valueOf(request.getParameter("categoryId"));

                serviceDAO.update(service);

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

        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        Long selectedCategoryId = null;
        try {
            tx.begin();
            if ("deleteService".equals(action)) {
                Service service = em.find(Service.class, id, LockModeType.PESSIMISTIC_WRITE);
                if (service == null) {
                    tx.rollback();
                    response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy dịch vụ.");
                    return;
                }
                Long used = em.createQuery("SELECT COUNT(d) FROM ServiceOrderDetail d WHERE d.service.serviceId = :id", Long.class)
                        .setParameter("id", id).getSingleResult();
                if (used > 0) {
                    Long categoryId = service.getServiceCategory().getCategoryId();
                    tx.rollback();
                    response.sendRedirect(request.getContextPath() + "/admin/services?categoryId="
                            + categoryId + "&error=serviceInUse");
                    return;
                }
                selectedCategoryId = service.getServiceCategory().getCategoryId();
                em.remove(service);
            } else {
                ServiceCategory category = em.find(ServiceCategory.class, id, LockModeType.PESSIMISTIC_WRITE);
                if (category == null) {
                    tx.rollback();
                    response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy nhóm dịch vụ.");
                    return;
                }
                if ("editCategory".equals(action)) {
                    category.setCategoryName(categoryName.trim());
                    selectedCategoryId = id;
                } else {
                    Long services = em.createQuery("SELECT COUNT(s) FROM Service s WHERE s.serviceCategory.categoryId = :id", Long.class)
                            .setParameter("id", id).getSingleResult();
                    Long profiles = em.createQuery("SELECT COUNT(p) FROM QualificationProfile p WHERE p.serviceCategory.categoryId = :id", Long.class)
                            .setParameter("id", id).getSingleResult();
                    if (services > 0 || profiles > 0) {
                        tx.rollback();
                        response.sendRedirect(request.getContextPath() + "/admin/services?categoryId="
                                + id + "&error=categoryInUse");
                        return;
                    }
                    em.remove(category);
                }
            }
            tx.commit();
        } catch (PersistenceException e) {
            if (tx.isActive()) tx.rollback();
            getServletContext().log("Không thể cập nhật danh mục dịch vụ", e);
            response.sendError(HttpServletResponse.SC_CONFLICT, "Không thể cập nhật dữ liệu; vui lòng tải lại và thử lại.");
            return;
        } finally {
            if (tx.isActive()) tx.rollback();
            em.close();
        }
        response.sendRedirect(request.getContextPath() + "/admin/services"
                + (selectedCategoryId == null ? "" : "?categoryId=" + selectedCategoryId));
    }

    private boolean updateProfileStatus(
            Long profileId,
            Long accountId,
            ApprovalStatus status
    ) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction transaction = em.getTransaction();

        try {
            transaction.begin();

            // Lấy lại tài khoản từ database.
            Account adminAccount = em.find(Account.class, accountId);

            if (adminAccount == null
                    || adminAccount.getRole() != Role.ADMIN
                    || adminAccount.getStatus() != AccountStatus.ACTIVE) {
                transaction.rollback();
                return false;
            }

            // Khóa hồ sơ trong lúc kiểm tra và cập nhật.
            QualificationProfile profile = em.find(
                    QualificationProfile.class,
                    profileId,
                    LockModeType.PESSIMISTIC_WRITE
            );

            if (profile == null
                    || profile.getApprovalStatus() != ApprovalStatus.PENDING_APPROVAL) {
                transaction.rollback();
                return false;
            }

            Long adminUserId = adminAccount.getUser().getUserId();
            Admin admin = em.find(Admin.class, adminUserId);

            if (admin == null) {
                transaction.rollback();
                return false;
            }

            // Hàm có sẵn sẽ đặt trạng thái và người duyệt.
            admin.approveProfile(profile, status);

            transaction.commit();
            return true;

        } catch (RuntimeException e) {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    private boolean updateAccountStatus(
            Long adminAccountId,
            Long targetAccountId,
            boolean lock
    ) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction transaction = em.getTransaction();

        try {
            transaction.begin();

            // Kiểm tra lại tài khoản quản trị trong database.
            Account adminAccount = em.find(Account.class, adminAccountId);

            if (adminAccount == null
                    || adminAccount.getRole() != Role.ADMIN
                    || adminAccount.getStatus() != AccountStatus.ACTIVE) {
                transaction.rollback();
                return false;
            }

            Account target = em.find(
                    Account.class,
                    targetAccountId,
                    LockModeType.PESSIMISTIC_WRITE
            );

            if (target == null || target.getRole() == Role.ADMIN) {
                transaction.rollback();
                return false;
            }

            if (lock && target.getStatus() == AccountStatus.ACTIVE) {
                target.setStatus(AccountStatus.LOCKED);
            } else if (!lock && target.getStatus() == AccountStatus.LOCKED) {
                target.setStatus(AccountStatus.ACTIVE);
            } else {
                transaction.rollback();
                return false;
            }

            transaction.commit();
            return true;

        } catch (RuntimeException e) {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

}
