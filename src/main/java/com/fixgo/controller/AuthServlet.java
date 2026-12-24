package com.fixgo.controller;

import com.fixgo.model.entity.identity.Account;
import com.fixgo.service.AuthService;
import com.fixgo.util.MailUtil;
import jakarta.mail.MessagingException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;

@WebServlet({"/register", "/verify"})
public class AuthServlet extends HttpServlet {

    private static final long FIVE_MINUTES_MS = 5 * 60 * 1000;
    private static final int MAX_OTP_ATTEMPTS = 5;

    private final AuthService authService = new AuthService();

    // mở trang đăng ký (/register) hoặc mở lại bước 2 nhập mã (/verify)
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (request.getServletPath().equals("/register")) {
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        HttpSession session = request.getSession();
        Account account = authService.getPendingAccount((Long) session.getAttribute("verifyAccountId"));
        if (account == null) {
            clearVerifySession(session);
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        prepareStep2Attributes(request, session, account);
        request.getRequestDispatcher("/register.jsp").forward(request, response);
    }

    // điều phối yêu cầu POST cho đăng ký và xác minh OTP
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
                handleSendOrResendCode(request, response);
            } else {
                handleVerifyCode(request, response);
            }
        }
    }

    // bước 1: nhận tham số đăng ký, gọi AuthService xử lý rồi chuyển sang bước 2
    private void handleRegister(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String role = request.getParameter("role");
        String fullName = request.getParameter("fullName");
        String phone = request.getParameter("phoneNumber");
        String nationalId = request.getParameter("nationalId");
        String email = request.getParameter("email");
        String password = request.getParameter("password");
        String confirmPassword = request.getParameter("confirmPassword");

        request.setAttribute("role", role);
        request.setAttribute("fullName", fullName);
        request.setAttribute("phoneNumber", phone);
        request.setAttribute("nationalId", nationalId);
        request.setAttribute("email", email);

        String error = authService.validateRegistration(fullName, phone, nationalId, email, password, confirmPassword);
        if (error != null) {
            request.setAttribute("error", error);
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        if (!MailUtil.isConfigured()) {
            getServletContext().log("Thiếu biến môi trường HOMEFIX_EMAIL hoặc HOMEFIX_PASSWORD.");
            request.setAttribute("error", "Hiện chưa gửi được email xác minh. Vui lòng thử lại sau.");
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        Account account = authService.createPendingAccount(role, nationalId, fullName, phone, email, password);

        HttpSession session = request.getSession();
        clearVerifySession(session);
        session.setAttribute("verifyAccountId", account.getAccountId());

        MailUtil.checkAndRecordSend(account.getAccountId());
        try {
            String code = authService.sendNewOtp(account.getEmail());
            storeNewOtpInSession(session, account.getAccountId(), code);
        } catch (MessagingException e) {
            getServletContext().log("Lỗi gửi email xác minh: " + e.getClass().getSimpleName());
            request.setAttribute("codeError", "Hiện chưa gửi được email xác minh. Vui lòng thử lại sau.");
        }

        prepareStep2Attributes(request, session, account);
        request.getRequestDispatcher("/register.jsp").forward(request, response);
    }

    // bước 2: gửi mã mới hoặc gửi lại mã
    private void handleSendOrResendCode(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        Account account = authService.getPendingAccount((Long) session.getAttribute("verifyAccountId"));
        if (account == null) {
            clearVerifySession(session);
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        if (!MailUtil.isConfigured()) {
            getServletContext().log("Thiếu biến môi trường HOMEFIX_EMAIL hoặc HOMEFIX_PASSWORD.");
            request.setAttribute("codeError", "Hiện chưa gửi được email xác minh. Vui lòng thử lại sau.");
            prepareStep2Attributes(request, session, account);
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        String rateError = MailUtil.checkAndRecordSend(account.getAccountId());
        if (rateError != null) {
            request.setAttribute("codeError", rateError);
            prepareStep2Attributes(request, session, account);
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        try {
            String newCode = authService.sendNewOtp(account.getEmail());
            storeNewOtpInSession(session, account.getAccountId(), newCode);
            request.setAttribute("message", "Đã gửi mã xác minh mới tới " + account.getEmail());
        } catch (MessagingException e) {
            getServletContext().log("Lỗi gửi lại email xác minh: " + e.getClass().getSimpleName());
            request.setAttribute("codeError", "Hiện chưa gửi được email xác minh. Vui lòng thử lại sau.");
        }

        prepareStep2Attributes(request, session, account);
        request.getRequestDispatcher("/register.jsp").forward(request, response);
    }

    // bước 2: kiểm tra mã xác minh 6 số (tối đa 5 lần nhập sai)
    private void handleVerifyCode(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        Account account = authService.getPendingAccount((Long) session.getAttribute("verifyAccountId"));
        if (account == null) {
            clearVerifySession(session);
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        Long accountId = account.getAccountId();
        String verifyCode = (String) session.getAttribute("verifyCode");
        Long expireTime = (Long) session.getAttribute("verifyExpireTime");
        Integer attempts = (Integer) session.getAttribute("verifyAttempts");
        Long codeAccountId = (Long) session.getAttribute("verifyCodeAccountId");
        Integer sessionVersion = (Integer) session.getAttribute("verifyVersion");

        if (verifyCode == null || expireTime == null
                || !accountId.equals(codeAccountId)
                || !MailUtil.isLatestCodeVersion(accountId, sessionVersion)) {
            invalidateCurrentCode(session);
            request.setAttribute("codeError", "Mã xác minh không còn hiệu lực. Vui lòng bấm Gửi mã mới.");
            prepareStep2Attributes(request, session, account);
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        if (System.currentTimeMillis() >= expireTime) {
            invalidateCurrentCode(session);
            request.setAttribute("codeError", "Mã xác minh đã hết hạn (quá 5 phút). Vui lòng bấm Gửi lại mã.");
            prepareStep2Attributes(request, session, account);
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        String inputCode = request.getParameter("code");
        if (inputCode != null) {
            inputCode = inputCode.trim();
        }

        if (!verifyCode.equals(inputCode)) {
            int failCount = (attempts == null ? 0 : attempts) + 1;
            session.setAttribute("verifyAttempts", failCount);

            if (failCount >= MAX_OTP_ATTEMPTS) {
                invalidateCurrentCode(session);
                request.setAttribute("codeError", "Bạn đã nhập sai 5 lần. Mã đã bị hủy, vui lòng bấm Gửi lại mã.");
            } else {
                request.setAttribute("codeError", "Mã xác minh chưa đúng (còn " + (MAX_OTP_ATTEMPTS - failCount) + " lần thử).");
            }
            prepareStep2Attributes(request, session, account);
            request.getRequestDispatcher("/register.jsp").forward(request, response);
            return;
        }

        authService.activateAccount(accountId);
        clearVerifySession(session);
        response.sendRedirect(request.getContextPath() + "/login");
    }

    private void prepareStep2Attributes(HttpServletRequest request, HttpSession session, Account account) {
        request.setAttribute("step", 2);
        request.setAttribute("verifyEmail", account.getEmail());

        String verifyCode = (String) session.getAttribute("verifyCode");
        Long expireTime = (Long) session.getAttribute("verifyExpireTime");
        Long codeAccountId = (Long) session.getAttribute("verifyCodeAccountId");
        Integer sessionVersion = (Integer) session.getAttribute("verifyVersion");
        long now = System.currentTimeMillis();

        boolean validCode = verifyCode != null && expireTime != null
                && now < expireTime
                && account.getAccountId().equals(codeAccountId)
                && MailUtil.isLatestCodeVersion(account.getAccountId(), sessionVersion);

        request.setAttribute("hasCode", validCode);
        request.setAttribute("remainingSeconds", validCode ? (expireTime - now) / 1000 : 0);
    }

    private void storeNewOtpInSession(HttpSession session, Long accountId, String code) {
        session.setAttribute("verifyCode", code);
        session.setAttribute("verifyCodeAccountId", accountId);
        session.setAttribute("verifyExpireTime", System.currentTimeMillis() + FIVE_MINUTES_MS);
        session.setAttribute("verifyAttempts", 0);
        session.setAttribute("verifyVersion", MailUtil.nextCodeVersion(accountId));
    }

    private void invalidateCurrentCode(HttpSession session) {
        session.removeAttribute("verifyCode");
        session.removeAttribute("verifyExpireTime");
        session.removeAttribute("verifyAttempts");
        session.removeAttribute("verifyCodeAccountId");
        session.removeAttribute("verifyVersion");
    }

    private void clearVerifySession(HttpSession session) {
        session.removeAttribute("verifyAccountId");
        invalidateCurrentCode(session);
    }
}
