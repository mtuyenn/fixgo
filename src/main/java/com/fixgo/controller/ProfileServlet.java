package com.fixgo.controller;

import com.fixgo.model.dao.*;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.*;
import com.fixgo.model.enumeration.*;
import com.fixgo.util.PasswordUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.util.List;

@WebServlet("/profile")
public class ProfileServlet extends HttpServlet {

    private final AccountDAO accountDAO = new AccountDAO();
    private final CustomerDAO customerDAO = new CustomerDAO();
    private final TechnicianDAO technicianDAO = new TechnicianDAO();
    private final QualificationProfileDAO profileDAO = new QualificationProfileDAO();
    private final ServiceCategoryDAO categoryDAO = new ServiceCategoryDAO();

    // mở trang hồ sơ cá nhân
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        Account sessionAcc = (Account) session.getAttribute("account");
        if (sessionAcc == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        // thông báo chỉ hiện một lần (giống TechnicianOrderServlet)
        request.setAttribute("message", session.getAttribute("message"));
        request.setAttribute("error", session.getAttribute("error"));
        session.removeAttribute("message");
        session.removeAttribute("error");

        Account account = accountDAO.findByEmail(sessionAcc.getEmail());
        session.setAttribute("account", account);
        Long userId = account.getUser().getUserId();

        if (account.getRole() == Role.CUSTOMER) {
            request.setAttribute("customer", customerDAO.findByIdWithAddresses(userId));
        } else if (account.getRole() == Role.TECHNICIAN) {
            request.setAttribute("technician", technicianDAO.findById(userId));
            request.setAttribute("profiles", profileDAO.findByTechnicianId(userId));
            request.setAttribute("categories", categoryDAO.findAll());
        }

        request.getRequestDispatcher("/profile.jsp").forward(request, response);
    }

    // lưu các thay đổi trên trang hồ sơ
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        HttpSession session = request.getSession();
        Account sessionAcc = (Account) session.getAttribute("account");
        if (sessionAcc == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        Account account = accountDAO.findByEmail(sessionAcc.getEmail());
        String action = request.getParameter("action");
        if (action == null) {
            action = "";
        }

        if (action.equals("info")) {
            handleUpdateInfo(request, response, session, account);
        } else if (action.equals("password")) {
            handleChangePassword(request, response, session, account);
        } else if (action.equals("address")) {
            handleCustomerAddress(request, response, session, account);
        } else if (action.equals("qualification")) {
            handleQualification(request, response, session, account);
        } else if (action.equals("location")) {
            handleBaseLocation(request, response, session, account);
        } else if (action.equals("availability")) {
            handleAvailability(request, response, session, account);
        } else {
            response.sendRedirect(request.getContextPath() + "/profile");
        }
    }

    // sửa họ tên, số điện thoại, CCCD
    private void handleUpdateInfo(HttpServletRequest request, HttpServletResponse response,
                                  HttpSession session, Account account) throws IOException {
        String fullName = request.getParameter("fullName");
        String phone = request.getParameter("phoneNumber");
        String nationalId = request.getParameter("nationalId");

        if (fullName == null || fullName.isBlank() || phone == null || phone.isBlank()) {
            session.setAttribute("error", "Họ tên và số điện thoại không được để trống.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=info");
            return;
        }

        String cleanNationalId = (nationalId == null || nationalId.isBlank()) ? null : nationalId.trim();
        Long userId = account.getUser().getUserId();

        try {
            if (account.getRole() == Role.CUSTOMER) {
                Customer customer = customerDAO.findByIdWithAddresses(userId);
                customer.updateInfo(fullName.trim(), phone.trim());
                customer.setNationalId(cleanNationalId);
                customerDAO.update(customer);
            } else if (account.getRole() == Role.TECHNICIAN) {
                Technician tech = technicianDAO.findById(userId);
                tech.updateInfo(fullName.trim(), phone.trim());
                tech.setNationalId(cleanNationalId);
                technicianDAO.update(tech);
            }
            session.setAttribute("message", "Đã cập nhật thông tin cá nhân.");
        } catch (Exception e) {
            session.setAttribute("error", "Không thể lưu thông tin (số CCCD có thể đã trùng).");
        }
        response.sendRedirect(request.getContextPath() + "/profile?tab=info");
    }

    // đổi mật khẩu
    private void handleChangePassword(HttpServletRequest request, HttpServletResponse response,
                                      HttpSession session, Account account) throws IOException {
        String oldPass = request.getParameter("oldPassword");
        String newPass = request.getParameter("newPassword");
        String confirmPass = request.getParameter("confirmPassword");

        if (!PasswordUtil.checkPassword(oldPass, account.getPasswordHash())) {
            session.setAttribute("error", "Mật khẩu hiện tại chưa đúng.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=password");
            return;
        }

        if (newPass == null || newPass.length() < 6 || !newPass.equals(confirmPass)) {
            session.setAttribute("error", "Mật khẩu mới phải từ 6 ký tự và khớp với ô nhập lại.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=password");
            return;
        }

        account.changePassword(PasswordUtil.hashAndSaltPassword(newPass));
        accountDAO.update(account);
        session.setAttribute("message", "Đổi mật khẩu thành công.");
        response.sendRedirect(request.getContextPath() + "/profile?tab=password");
    }

    // khách hàng thêm hoặc xóa địa chỉ đã lưu
    private void handleCustomerAddress(HttpServletRequest request, HttpServletResponse response,
                                       HttpSession session, Account account) throws IOException {
        if (account.getRole() != Role.CUSTOMER) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Customer customer = customerDAO.findByIdWithAddresses(account.getUser().getUserId());
        String subAction = request.getParameter("subAction");

        if (subAction != null && subAction.equals("delete")) {
            int index = Integer.parseInt(request.getParameter("index"));
            if (index >= 0 && index < customer.getAddresses().size()) {
                customer.getAddresses().remove(index);
                customerDAO.update(customer);
                session.setAttribute("message", "Đã xóa địa chỉ.");
            }
        } else {
            String address = request.getParameter("address");
            Double lat = parseDouble(request.getParameter("latitude"));
            Double lng = parseDouble(request.getParameter("longitude"));

            if (address == null || address.isBlank() || lat == null || lng == null) {
                session.setAttribute("error", "Vui lòng nhập địa chỉ và bấm ghim vị trí trên bản đồ.");
                response.sendRedirect(request.getContextPath() + "/profile?tab=address");
                return;
            }

            customer.getAddresses().add(new Location(address.trim(), lat, lng));
            customerDAO.update(customer);
            session.setAttribute("message", "Đã thêm địa chỉ mới.");
        }
        response.sendRedirect(request.getContextPath() + "/profile?tab=address");
    }

    // thợ nộp hoặc cập nhật hồ sơ chuyên môn (BR02)
    private void handleQualification(HttpServletRequest request, HttpServletResponse response,
                                     HttpSession session, Account account) throws IOException {
        if (account.getRole() != Role.TECHNICIAN) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Long userId = account.getUser().getUserId();
        Long categoryId = Long.valueOf(request.getParameter("categoryId"));
        String certificate = request.getParameter("certificate");
        int years = Integer.parseInt(request.getParameter("experienceYears"));

        ServiceCategory category = categoryDAO.findById(categoryId);
        if (category == null || certificate == null || certificate.isBlank() || years < 0) {
            session.setAttribute("error", "Vui lòng nhập đầy đủ chứng chỉ và số năm kinh nghiệm.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=qualification");
            return;
        }

        List<QualificationProfile> profiles = profileDAO.findByTechnicianId(userId);
        QualificationProfile existing = null;
        for (QualificationProfile p : profiles) {
            if (p.getServiceCategory().getCategoryId().equals(categoryId)) {
                existing = p;
                break;
            }
        }

        if (existing == null) {
            Technician techRef = new Technician();
            techRef.setUserId(userId);
            profileDAO.save(new QualificationProfile(techRef, category, certificate.trim(), years));
            session.setAttribute("message", "Đã nộp hồ sơ chuyên môn, chờ quản trị viên duyệt.");
        } else if (existing.getApprovalStatus() == ApprovalStatus.APPROVED) {
            session.setAttribute("error", "Hồ sơ nhóm dịch vụ này đã được duyệt.");
        } else {
            // hồ sơ bị từ chối hoặc đang chờ duyệt: sửa lại hồ sơ cũ, không tạo mới
            existing.setCertificate(certificate.trim());
            existing.setExperienceYears(years);
            existing.setApprovalStatus(ApprovalStatus.PENDING_APPROVAL);
            existing.setApprovedBy(null);
            profileDAO.update(existing);
            session.setAttribute("message", "Đã cập nhật và gửi lại hồ sơ chuyên môn.");
        }
        response.sendRedirect(request.getContextPath() + "/profile?tab=qualification");
    }

    // thợ lưu vị trí cơ sở
    private void handleBaseLocation(HttpServletRequest request, HttpServletResponse response,
                                    HttpSession session, Account account) throws IOException {
        if (account.getRole() != Role.TECHNICIAN) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String address = request.getParameter("address");
        Double lat = parseDouble(request.getParameter("latitude"));
        Double lng = parseDouble(request.getParameter("longitude"));

        if (address == null || address.isBlank() || lat == null || lng == null) {
            session.setAttribute("error", "Vui lòng nhập địa chỉ cơ sở và ghim vị trí trên bản đồ.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=location");
            return;
        }

        Technician tech = technicianDAO.findById(account.getUser().getUserId());
        tech.setBaseLocation(new Location(address.trim(), lat, lng));
        technicianDAO.update(tech);

        session.setAttribute("message", "Đã lưu vị trí cơ sở.");
        response.sendRedirect(request.getContextPath() + "/profile?tab=location");
    }

    // thợ bật hoặc tắt trạng thái sẵn sàng
    private void handleAvailability(HttpServletRequest request, HttpServletResponse response,
                                    HttpSession session, Account account) throws IOException {
        if (account.getRole() != Role.TECHNICIAN) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Technician tech = technicianDAO.findById(account.getUser().getUserId());
        if (tech.getAvailabilityStatus() == AvailabilityStatus.AVAILABLE) {
            tech.updateStatus(AvailabilityStatus.UNAVAILABLE);
            session.setAttribute("message", "Đã chuyển sang trạng thái Đang nghỉ.");
        } else {
            if (tech.getBaseLocation() == null) {
                session.setAttribute("error", "Bạn cần ghim Vị trí cơ sở trước khi bật Sẵn sàng.");
                response.sendRedirect(request.getContextPath() + "/profile?tab=location");
                return;
            }
            tech.updateStatus(AvailabilityStatus.AVAILABLE);
            session.setAttribute("message", "Đã bật Sẵn sàng nhận đơn.");
        }
        technicianDAO.update(tech);
        response.sendRedirect(request.getContextPath() + "/profile");
    }

    private Double parseDouble(String val) {
        if (val == null || val.isBlank()) {
            return null;
        }
        try {
            return Double.valueOf(val.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
