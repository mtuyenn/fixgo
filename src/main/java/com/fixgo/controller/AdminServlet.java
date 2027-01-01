package com.fixgo.controller;

import com.fixgo.model.dao.AccountDAO;
import com.fixgo.model.dao.QualificationProfileDAO;
import com.fixgo.model.dao.ServiceCategoryDAO;
import com.fixgo.model.dao.ServiceDAO;
import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.enumeration.ApprovalStatus;
import com.fixgo.model.enumeration.Role;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@WebServlet({"/admin/services", "/admin/users"})
public class AdminServlet extends HttpServlet {

    private final ServiceCategoryDAO categoryDAO = new ServiceCategoryDAO();
    private final ServiceDAO serviceDAO = new ServiceDAO();
    private final QualificationProfileDAO profileDAO = new QualificationProfileDAO();
    private final AccountDAO accountDAO = new AccountDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        boolean users = "/admin/users".equals(request.getServletPath());
        try {
            if (users) {
                showUsers(request);
            } else {
                showServices(request);
            }
        } catch (IllegalArgumentException e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        String page = users ? "/WEB-INF/views/admin/users.jsp" : "/WEB-INF/views/admin/services.jsp";
        request.getRequestDispatcher(page).forward(request, response);
    }

    private void showUsers(HttpServletRequest request) {
        String email = request.getParameter("email");
        String keyword = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        String roleText = request.getParameter("role");
        Role role = roleText == null || roleText.isBlank() ? null : Role.valueOf(roleText);

        List<Account> accounts = new ArrayList<>();
        Map<Long, String> technicianEmails = new HashMap<>();
        for (Account account : accountDAO.findAll()) {
            // Danh sách hồ sơ chờ duyệt độc lập với bộ lọc tài khoản.
            if (account.getRole() == Role.TECHNICIAN && account.getUser() != null) {
                technicianEmails.put(account.getUser().getUserId(), account.getEmail());
            }
            if ((role == null || account.getRole() == role)
                    && account.getEmail().toLowerCase(Locale.ROOT).contains(keyword)) {
                accounts.add(account);
            }
        }
        request.setAttribute("accounts", accounts);
        request.setAttribute("technicianEmails", technicianEmails);
        request.setAttribute("pendingProfiles", profileDAO.findByApprovalStatus(ApprovalStatus.PENDING_APPROVAL));
    }

    private void showServices(HttpServletRequest request) {
        List<ServiceCategory> categories = categoryDAO.findAllWithServices();
        request.setAttribute("categories", categories);
        String text = request.getParameter("categoryId");
        Long id = text == null || text.isBlank() ? null : Long.valueOf(text);
        if (!categories.isEmpty()) {
            ServiceCategory selected = categories.get(0);
            for (ServiceCategory category : categories) {
                if (category.getCategoryId().equals(id)) {
                    selected = category;
                    break;
                }
            }
            request.setAttribute("selectedCategory", selected);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        String action = request.getParameter("action");
        if (action == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        try {
            if ("/admin/users".equals(request.getServletPath())) {
                if (!updateUser(request, action)) {
                    response.sendError(HttpServletResponse.SC_CONFLICT, "Tài khoản hoặc hồ sơ không còn hợp lệ.");
                    return;
                }
                response.sendRedirect(request.getContextPath() + "/admin/users");
            } else {
                String query = updateCatalog(request, action);
                response.sendRedirect(request.getContextPath() + "/admin/services" + query);
            }
        } catch (IllegalArgumentException e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (EntityNotFoundException e) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
        } catch (PersistenceException e) {
            getServletContext().log("Không thể cập nhật dữ liệu", e);
            response.sendError(HttpServletResponse.SC_CONFLICT, "Không thể cập nhật dữ liệu. Vui lòng tải lại và thử lại.");
        }
    }

    private boolean updateUser(HttpServletRequest request, String action) {
        if ("lockAccount".equals(action) || "unlockAccount".equals(action)) {
            Long id = Long.valueOf(request.getParameter("accountId"));
            return accountDAO.setLocked(id, "lockAccount".equals(action));
        }
        if (!"approveProfile".equals(action) && !"rejectProfile".equals(action)) {
            throw new IllegalArgumentException();
        }
        Account admin = (Account) request.getAttribute("account");
        Long profileId = Long.valueOf(request.getParameter("profileId"));
        ApprovalStatus status = "approveProfile".equals(action) ? ApprovalStatus.APPROVED : ApprovalStatus.REJECTED;
        return profileDAO.review(profileId, admin.getUser().getUserId(), status);
    }

    private String updateCatalog(HttpServletRequest request, String action) {
        if ("deleteService".equals(action)) {
            Long id = Long.valueOf(request.getParameter("serviceId"));
            if (id <= 0) throw new IllegalArgumentException();
            ServiceDAO.DeleteResult result = serviceDAO.deleteIfUnused(id);
            String query = "?categoryId=" + result.categoryId();
            return result.deleted() ? query : query + "&error=serviceInUse";
        }
        if ("addCategory".equals(action)) {
            ServiceCategory category = new ServiceCategory();
            category.setCategoryName(readName(request, "categoryName"));
            categoryDAO.save(category);
            return "";
        }

        Long categoryId = Long.valueOf(request.getParameter("categoryId"));
        if (categoryId <= 0) throw new IllegalArgumentException();
        String query = "?categoryId=" + categoryId;
        switch (action) {
            case "deleteCategory":
                return categoryDAO.deleteIfUnused(categoryId) ? "" : query + "&error=categoryInUse";
            case "editCategory":
                categoryDAO.rename(categoryId, readName(request, "categoryName"));
                break;
            case "addService":
            case "editService":
                saveService(request, categoryId, "addService".equals(action));
                break;
            default:
                throw new IllegalArgumentException();
        }
        return query;
    }

    private String readName(HttpServletRequest request, String field) {
        String name = request.getParameter(field);
        if (name == null || name.isBlank() || name.trim().length() > 255) {
            throw new IllegalArgumentException();
        }
        return name.trim();
    }

    private void saveService(HttpServletRequest request, Long categoryId, boolean adding) {
        String name = readName(request, "serviceName");
        String rawPrice = request.getParameter("unitPrice");
        if (rawPrice == null) throw new IllegalArgumentException();
        BigDecimal price = new BigDecimal(rawPrice);
        int duration = Integer.parseInt(request.getParameter("estimatedDuration"));
        if (price.signum() < 0 || price.scale() > 2 || price.precision() - price.scale() > 13 || duration <= 0) {
            throw new IllegalArgumentException();
        }
        if (adding) {
            ServiceCategory category = categoryDAO.findByIdWithServices(categoryId);
            if (category == null) throw new EntityNotFoundException();
            serviceDAO.save(new Service(name, price, duration, category));
        } else {
            Service service = serviceDAO.findById(Long.valueOf(request.getParameter("serviceId")));
            if (service == null) throw new EntityNotFoundException();
            service.setServiceName(name);
            service.setUnitPrice(price);
            service.setEstimatedDuration(duration);
            serviceDAO.update(service);
        }
    }
}
