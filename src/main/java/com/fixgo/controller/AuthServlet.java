package com.fixgo.controller;

import com.fixgo.model.dao.AccountDAO;
import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.identity.*;
import com.fixgo.model.enumeration.*;
import com.fixgo.util.*;
import jakarta.mail.MessagingException;
import jakarta.persistence.EntityManager;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;

@WebServlet({"/register", "/verify"})
public class AuthServlet extends HttpServlet {

    private static final long FIVE_MINUTES_MS = 5 * 60 * 1000;
    private final AccountDAO accountDAO = new AccountDAO();

    // mở trang đăng ký
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.getRequestDispatcher("/register.jsp").forward(request, response);
    }

    // xử lý đăng ký và xác minh mã 6 số
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        String path = request.getServletPath();

        if (path.equals("/register")) {
            handleRegister(request, response);
        } else if (path.equals("/verify")) {
            String action = request.getParameter("action");
            if (action != null && action.equals("resend")) {
                handleResendCode(request, response);
            } else {
                handleVerifyCode(request, response);
            }
        }
    }

    // bước 1: tạo tài khoản mới và gửi mã xác minh qua email
    private void handleRegister(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String role = request.getParameter("role");
        String fullName = request.getParameter("fullName");
        String phoneNumber = request.getParameter("phoneNumber");
        String nationalId = request.getParameter("nationalId");
        String email = request.getParameter("email");
        String password = request.getParameter("password");
        String confirmPassword = request.getParameter("confirmPassword");

        // giữ lại thông tin đã nhập trên form nếu có lỗi
        request.setAttribute("role", role);
        request.setAttribute("fullName", fullName);
        request.setAttribute("phoneNumber", phoneNumber);
        request.setAttribute("nationalId", nationalId);
        request.setAttribute("email", email);

        if (fullName == null || fullName.isBlank()
                || email == null || email.isBlank()
                || password == null || password.isBlank()) {
            request.setAttribute("error", "Vui lòng nhập đầy đủ họ tên, email và mật khẩu.");
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        email = email.trim().toLowerCase();

        if (!password.equals(confirmPassword)) {
            request.setAttribute("error", "Mật khẩu nhập lại không khớp.");
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        if (accountDAO.existsByEmail(email)) {
            request.setAttribute("error", "Email này đã được đăng ký. Vui lòng dùng email khác.");
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        String cleanNationalId = (nationalId == null || nationalId.isBlank()) ? null : nationalId.trim();

        if (existsByNationalId(cleanNationalId)) {
            request.setAttribute("error", "Số CCCD này đã được đăng ký ở tài khoản khác.");
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        Role accountRole;
        User user;
        if (role != null && role.equals("TECHNICIAN")) {
            accountRole = Role.TECHNICIAN;
            Technician technician = new Technician(cleanNationalId, fullName.trim(), phoneNumber, null);
            new Wallet(technician);
            user = technician;
        } else {
            accountRole = Role.CUSTOMER;
            user = new Customer(cleanNationalId, fullName.trim(), phoneNumber);
        }

        String passwordHash = PasswordUtil.hashAndSaltPassword(password);
        Account account = new Account(email, passwordHash, accountRole, user);

        String code = MailUtil.generateCode();
        try {
            MailUtil.sendVerificationEmail(email, code);
        } catch (MessagingException e) {
            request.setAttribute("error", "Không gửi được email xác minh. Vui lòng kiểm tra lại địa chỉ email.");
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        accountDAO.save(account);

        HttpSession session = request.getSession();
        session.setAttribute("verifyEmail", email);
        session.setAttribute("verifyCode", code);
        session.setAttribute("verifyExpireTime", System.currentTimeMillis() + FIVE_MINUTES_MS);

        request.setAttribute("step", 2);
        request.setAttribute("remainingSeconds", 300);
        request.getRequestDispatcher("/register.jsp").forward(request, response);
    }

    // bước 2: kiểm tra mã xác minh 6 số
    private void handleVerifyCode(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        String verifyEmail = (String) session.getAttribute("verifyEmail");
        String verifyCode = (String) session.getAttribute("verifyCode");
        Long expireTime = (Long) session.getAttribute("verifyExpireTime");

        if (verifyEmail == null || verifyCode == null || expireTime == null) {
            response.sendRedirect(request.getContextPath() + "/register");
            return;
        }

        String inputCode = request.getParameter("code");
        if (inputCode != null) {
            inputCode = inputCode.trim();
        }
        long remainingSeconds = (expireTime - System.currentTimeMillis()) / 1000;

        if (remainingSeconds <= 0) {
            request.setAttribute("step", 2);
            request.setAttribute("remainingSeconds", 0);
            request.setAttribute("codeError", "Mã xác minh đã hết hạn (quá 5 phút). Vui lòng bấm Gửi lại mã.");
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        if (!verifyCode.equals(inputCode)) {
            request.setAttribute("step", 2);
            request.setAttribute("remainingSeconds", remainingSeconds);
            request.setAttribute("codeError", "Mã xác minh chưa đúng. Vui lòng kiểm tra lại.");
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        Account account = accountDAO.findByEmail(verifyEmail);
        if (account != null) {
            account.setStatus(AccountStatus.ACTIVE);
            accountDAO.update(account);
        }

        session.removeAttribute("verifyEmail");
        session.removeAttribute("verifyCode");
        session.removeAttribute("verifyExpireTime");

        response.sendRedirect(request.getContextPath() + "/login");
    }

    // bước 2: gửi lại mã xác minh mới
    private void handleResendCode(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        String verifyEmail = (String) session.getAttribute("verifyEmail");

        if (verifyEmail == null) {
            response.sendRedirect(request.getContextPath() + "/register");
            return;
        }

        String newCode = MailUtil.generateCode();
        try {
            MailUtil.sendVerificationEmail(verifyEmail, newCode);
            session.setAttribute("verifyCode", newCode);
            session.setAttribute("verifyExpireTime", System.currentTimeMillis() + FIVE_MINUTES_MS);
            request.setAttribute("message", "Đã gửi mã xác minh mới tới " + verifyEmail);
            request.setAttribute("remainingSeconds", 300);
        } catch (MessagingException e) {
            e.printStackTrace();
            request.setAttribute("codeError", "Không thể gửi lại mã lúc này. Vui lòng thử lại.");
            request.setAttribute("remainingSeconds", 0);
        }

        request.setAttribute("step", 2);
        request.getRequestDispatcher("/register.jsp").forward(request, response);
    }

    // kiểm tra số CCCD đã tồn tại trong bảng users chưa
    private boolean existsByNationalId(String nationalId) {
        if (nationalId == null) {
            return false;
        }
        EntityManager em = JpaUtil.getEntityManager();
        try {
            Long count = em.createQuery("SELECT COUNT(u) FROM User u WHERE u.nationalId = :nid", Long.class)
                    .setParameter("nid", nationalId)
                    .getSingleResult();
            return count > 0;
        } finally {
            em.close();
        }
    }
}
