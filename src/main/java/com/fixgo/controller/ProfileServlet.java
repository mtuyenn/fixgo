package com.fixgo.controller;

import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.identity.QualificationProfile;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.enumeration.AvailabilityStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.service.DispatchService;
import com.fixgo.service.ProfileService;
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
        HttpSession session = request.getSession();
        Account sessionAcc = (Account) session.getAttribute("account");
        if (sessionAcc == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        Account account = profileService.getActiveAccount(sessionAcc.getEmail());
        if (account == null) {
            session.invalidate();
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        session.setAttribute("account", account);

        // nếu yêu cầu xem file chứng chỉ (/uploads/certificates/...)
        if (request.getServletPath().equals("/uploads/certificates")) {
            serveCertificateFile(request, response, account);
            return;
        }

        // thông báo chỉ hiện một lần
        request.setAttribute("message", session.getAttribute("message"));
        request.setAttribute("error", session.getAttribute("error"));
        session.removeAttribute("message");
        session.removeAttribute("error");

        Long userId = account.getUser().getUserId();
        if (account.getRole() == Role.CUSTOMER) {
            request.setAttribute("customer", profileService.getCustomerWithAddresses(userId));
        } else if (account.getRole() == Role.TECHNICIAN) {
            Technician technician = profileService.getTechnician(userId);
            List<QualificationProfile> profiles = profileService.getQualifications(userId);
            boolean hasApproved = profileService.hasApprovedProfile(profiles);

            request.setAttribute("technician", technician);
            request.setAttribute("profiles", profiles);
            request.setAttribute("categories", profileService.getAllCategories());
            request.setAttribute("hasApprovedProfile", hasApproved);
            request.setAttribute("canToggleReady", hasApproved);
            request.setAttribute("technicianReady", technician != null
                    && technician.getAvailabilityStatus() == AvailabilityStatus.AVAILABLE
                    && DispatchService.getCurrentLocation(userId) != null);
            request.setAttribute("onboardingNotice", profileService.getOnboardingNotice(profiles));
            request.setAttribute("walletBalance", profileService.getWalletBalance(userId));
            request.setAttribute("techInitial", profileService.extractInitial(account.getUser().getFullName()));
        }

        request.getRequestDispatcher("/profile.jsp").forward(request, response);
    }

    // nhận tham số từ form, gọi ProfileService xử lý và chuyển hướng về tab tương ứng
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

        Account account = profileService.getActiveAccount(sessionAcc.getEmail());
        if (account == null) {
            session.invalidate();
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        String action;
        try {
            action = request.getParameter("action");
        } catch (IllegalStateException e) {
            session.setAttribute("error", "File chứng chỉ tải lên không được vượt quá 5MB.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=qualification");
            return;
        }
        if (action == null) {
            action = "";
        }

        Long userId = account.getUser().getUserId();

        if (action.equals("info")) {
            String error = profileService.updatePersonalInfo(account,
                    request.getParameter("fullName"),
                    request.getParameter("phoneNumber"),
                    request.getParameter("nationalId"));
            setResultMessage(session, error, "Đã cập nhật thông tin cá nhân.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=info");

        } else if (action.equals("password")) {
            String error = profileService.changePassword(account,
                    request.getParameter("oldPassword"),
                    request.getParameter("newPassword"),
                    request.getParameter("confirmPassword"));
            setResultMessage(session, error, "Đổi mật khẩu thành công.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=password");

        } else if (action.equals("address")) {
            if (account.getRole() != Role.CUSTOMER) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            String subAction = request.getParameter("subAction");
            if (subAction != null && subAction.equals("delete")) {
                String error = profileService.deleteCustomerAddress(userId,
                        request.getParameter("address"),
                        request.getParameter("latitude"),
                        request.getParameter("longitude"));
                setResultMessage(session, error, "Đã xóa địa chỉ.");
            } else {
                String error = profileService.addCustomerAddress(userId,
                        request.getParameter("address"),
                        request.getParameter("latitude"),
                        request.getParameter("longitude"));
                setResultMessage(session, error, "Đã thêm địa chỉ mới.");
            }
            response.sendRedirect(request.getContextPath() + "/profile?tab=address");

        } else if (action.equals("qualification")) {
            if (account.getRole() != Role.TECHNICIAN) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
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

        } else if (action.equals("location")) {
            if (account.getRole() != Role.TECHNICIAN) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            String error = profileService.updateBaseLocation(userId,
                    request.getParameter("address"),
                    request.getParameter("latitude"),
                    request.getParameter("longitude"));
            setResultMessage(session, error, "Đã lưu vị trí cơ sở.");
            response.sendRedirect(request.getContextPath() + "/profile?tab=location");

        } else if (action.equals("availability")) {
            if (account.getRole() != Role.TECHNICIAN) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            if (DispatchService.getCurrentLocation(userId) == null) {
                response.sendRedirect(request.getContextPath() + "/technician/orders");
                return;
            }
            String error = profileService.setAvailability(userId, null);
            if (error != null) {
                session.setAttribute("error", error);
            } else {
                session.removeAttribute(TechnicianOrderServlet.GPS_SESSION);
                session.setAttribute("message", "Đã chuyển sang trạng thái Đang nghỉ.");
            }
            String returnTo = request.getParameter("returnTo");
            if (returnTo != null && returnTo.equals("my-orders")) {
                String rawOrderId = request.getParameter("orderId");
                String suffix = (rawOrderId != null && rawOrderId.matches("[0-9]+"))
                        ? "?orderId=" + rawOrderId
                        : "";
                response.sendRedirect(request.getContextPath() + "/technician/my-orders" + suffix);
            } else {
                response.sendRedirect(request.getContextPath() + "/profile");
            }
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
