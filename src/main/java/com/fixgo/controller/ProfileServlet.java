package com.fixgo.controller;

import com.fixgo.model.dao.CustomerDAO;
import com.fixgo.model.dao.QualificationProfileDAO;
import com.fixgo.model.dao.ServiceCategoryDAO;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.identity.QualificationProfile;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.enumeration.Role;
import com.fixgo.service.DispatchService;
import com.fixgo.service.ProfileService;
import com.fixgo.util.FormUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@WebServlet({"/profile", "/uploads/certificates/*"})
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = 5 * 1024 * 1024,
        maxRequestSize = 6 * 1024 * 1024
)
public class ProfileServlet extends HttpServlet {

    private final ProfileService profileService = new ProfileService();

    // mở trang hồ sơ cá nhân hoặc trả file chứng chỉ đã tải lên
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Account account = (Account) request.getAttribute("account");

        // nếu yêu cầu xem file chứng chỉ (/uploads/certificates/...)
        if (request.getServletPath().equals("/uploads/certificates")) {
            serveCertificateFile(request, response, account);
            return;
        }

        FormUtil.showMessages(request, "message", "error");

        Long userId = account.getUser().getUserId();
        if (account.getRole() == Role.CUSTOMER) {
            request.setAttribute("customer", new CustomerDAO().findByIdWithAddresses(userId));
        } else if (account.getUser() instanceof Technician technician) {
            List<QualificationProfile> profiles = new QualificationProfileDAO().findByTechnicianId(userId);
            String notice = profileService.getOnboardingNotice(profiles);

            request.setAttribute("technician", technician);
            request.setAttribute("profiles", profiles);
            request.setAttribute("categories", new ServiceCategoryDAO().findAll());
            request.setAttribute("hasApprovedProfile", notice == null);
            request.setAttribute("technicianReady", DispatchService.isReady(technician));
            request.setAttribute("onboardingNotice", notice);
            request.setAttribute("walletBalance", profileService.getWalletBalance(technician));
            request.setAttribute("techInitial", profileService.extractInitial(account.getUser().getFullName()));
        }

        request.getRequestDispatcher("/WEB-INF/views/auth/profile.jsp").forward(request, response);
    }

    // nhận tham số từ form, gọi ProfileService xử lý và chuyển hướng về tab tương ứng
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        HttpSession session = request.getSession();
        Account account = (Account) request.getAttribute("account");

        String action;
        try {
            action = request.getParameter("action");
        } catch (IllegalStateException e) {
            session.setAttribute("error", "File chứng chỉ tải lên không được vượt quá 5MB.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=qualification");
            return;
        }
        boolean forTechnician = "qualification".equals(action) || "location".equals(action);
        if ((forTechnician && account.getRole() != Role.TECHNICIAN)
                || ("address".equals(action) && account.getRole() != Role.CUSTOMER)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Long userId = account.getUser().getUserId();
        if ("info".equals(action)) {
            String error = profileService.updatePersonalInfo(account,
                    request.getParameter("fullName"),
                    request.getParameter("phoneNumber"),
                    request.getParameter("nationalId"));
            setResultMessage(session, error, "Đã cập nhật thông tin cá nhân.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=info");

        } else if ("password".equals(action)) {
            String error = profileService.changePassword(account,
                    request.getParameter("oldPassword"),
                    request.getParameter("newPassword"),
                    request.getParameter("confirmPassword"));
            setResultMessage(session, error, "Đổi mật khẩu thành công.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=password");

        } else if ("address".equals(action)) {
            boolean delete = "delete".equals(request.getParameter("subAction"));
            String error = profileService.changeAddress(userId, request.getParameter("address"),
                    request.getParameter("latitude"), request.getParameter("longitude"), delete);
            setResultMessage(session, error, delete ? "Đã xóa địa chỉ." : "Đã thêm địa chỉ mới.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=address");

        } else if ("qualification".equals(action)) {
            Part filePart;
            try {
                filePart = request.getPart("certificateFile");
            } catch (IllegalStateException | ServletException e) {
                session.setAttribute("error", "File chứng chỉ tải lên không hợp lệ hoặc vượt quá 5MB.");
                response.sendRedirect(request.getContextPath() + "/profile?tab=qualification");
                return;
            }
            String error = profileService.submitQualification(userId,
                    request.getParameter("categoryId"),
                    request.getParameter("experienceYears"),
                    filePart);
            setResultMessage(session, error, "Đã nộp hồ sơ chuyên môn, chờ quản trị viên duyệt.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=qualification");

        } else if ("location".equals(action)) {
            String error = profileService.updateBaseLocation(userId,
                    request.getParameter("address"),
                    request.getParameter("latitude"),
                    request.getParameter("longitude"));
            setResultMessage(session, error, "Đã lưu vị trí cơ sở.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=location");

        } else {
            response.sendRedirect(request.getContextPath() + "/profile");
        }
    }

    private void serveCertificateFile(HttpServletRequest request, HttpServletResponse response, Account viewer)
            throws IOException {
        String pathInfo = request.getPathInfo();
        if (!profileService.canViewCertificate(viewer, pathInfo)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Path filePath = profileService.getCertificateFilePath(pathInfo);
        if (filePath == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        String mimeType = getServletContext().getMimeType(filePath.getFileName().toString());
        if (mimeType == null) {
            mimeType = "application/octet-stream";
        }
        response.setContentType(mimeType);
        response.setHeader("Content-Disposition", "inline; filename=\"" + filePath.getFileName() + "\"");
        Files.copy(filePath, response.getOutputStream());
    }

    private void setResultMessage(HttpSession session, String error, String successMessage) {
        if (error != null) {
            session.setAttribute("error", error);
        } else {
            session.setAttribute("message", successMessage);
        }
    }
}
