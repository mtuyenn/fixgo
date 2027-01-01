package com.fixgo.controller;

import com.fixgo.model.dao.AccountDAO;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.service.AuthService;
import com.fixgo.util.MailUtil;
import jakarta.mail.MessagingException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;

@WebServlet({"/register", "/verify"})
public class AuthServlet extends HttpServlet {

    // Mỗi phiên chỉ giữ một mã, hết hạn sau 5 phút hoặc 5 lần nhập sai.
    private static class Verification {
        final Long accountId;
        final String code;
        final long expires = System.currentTimeMillis() + 5 * 60_000;
        int attemptsLeft = 5;

        Verification(Long accountId, String code) {
            this.accountId = accountId;
            this.code = code;
        }
    }

    private final AccountDAO accountDAO = new AccountDAO();
    private final AuthService authService = new AuthService();

    // mở trang đăng ký (/register) hoặc mở lại bước 2 nhập mã (/verify)
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (request.getServletPath().equals("/register")) {
            request.getRequestDispatcher("/WEB-INF/views/auth/register.jsp").forward(request, response);
            return;
        }

        verify(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        if ("/register".equals(request.getServletPath())) {
            handleRegister(request, response);
        } else {
            verify(request, response);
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

        String error = authService.validateRegistration(fullName, phone, nationalId, email, password, confirmPassword);
        if (error == null && !MailUtil.isConfigured()) {
            error = "Hiện chưa gửi được email xác minh. Vui lòng thử lại sau.";
        }
        if (error != null) {
            request.setAttribute("error", error);
            request.getRequestDispatcher("/WEB-INF/views/auth/register.jsp").forward(request, response);
            return;
        }

        Account account = authService.createPendingAccount(role, nationalId, fullName, phone, email, password);

        HttpSession session = request.getSession();
        clearVerifySession(session);
        session.setAttribute("verifyAccountId", account.getAccountId());

        sendCode(request, account, false);
        showVerification(request, response, account);
    }

    // GET mở lại bước xác minh. POST gửi lại mã hoặc kiểm tra mã đã nhập.
    private void verify(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        Long id = (Long) session.getAttribute("verifyAccountId");
        Account account = id == null ? null : accountDAO.findById(id);
        if (account == null || account.getStatus() != AccountStatus.PENDING_VERIFICATION) {
            clearVerifySession(session);
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        if ("POST".equals(request.getMethod())) {
            if ("resend".equals(request.getParameter("action"))) {
                sendCode(request, account, true);
            } else {
                String error = checkCode(session, id, request.getParameter("code"));
                if (error == null) {
                    accountDAO.activatePendingAccount(id);
                    clearVerifySession(session);
                    response.sendRedirect(request.getContextPath() + "/login");
                    return;
                }
                request.setAttribute("codeError", error);
            }
        }
        showVerification(request, response, account);
    }

    private void sendCode(HttpServletRequest request, Account account, boolean resend) {
        try {
            String code = MailUtil.sendVerificationEmail(account.getEmail());
            request.getSession().setAttribute("verification", new Verification(account.getAccountId(), code));
            if (resend) {
                request.setAttribute("message", "Đã gửi mã xác minh mới tới " + account.getEmail());
            }
        } catch (MessagingException e) {
            getServletContext().log("Lỗi gửi email xác minh: " + e.getClass().getSimpleName());
            request.setAttribute("codeError", "Hiện chưa gửi được email xác minh. Vui lòng thử lại sau.");
        }
    }

    private String checkCode(HttpSession session, Long id, String input) {
        Verification otp = (Verification) session.getAttribute("verification");
        if (otp == null || !otp.accountId.equals(id)) {
            session.removeAttribute("verification");
            return "Mã xác minh không còn hiệu lực. Vui lòng bấm Gửi mã mới.";
        }
        if (System.currentTimeMillis() >= otp.expires) {
            session.removeAttribute("verification");
            return "Mã xác minh đã hết hạn (quá 5 phút). Vui lòng bấm Gửi lại mã.";
        }
        if (input != null && otp.code.equals(input.trim())) return null;

        if (--otp.attemptsLeft <= 0) {
            session.removeAttribute("verification");
            return "Bạn đã nhập sai 5 lần. Mã đã bị hủy, vui lòng bấm Gửi lại mã.";
        }
        return "Mã xác minh chưa đúng (còn " + otp.attemptsLeft + " lần thử).";
    }

    private void showVerification(HttpServletRequest request, HttpServletResponse response, Account account)
            throws ServletException, IOException {
        Verification otp = (Verification) request.getSession().getAttribute("verification");
        long now = System.currentTimeMillis();
        boolean valid = otp != null && otp.accountId.equals(account.getAccountId()) && otp.expires > now;
        request.setAttribute("step", 2);
        request.setAttribute("verifyEmail", account.getEmail());
        request.setAttribute("hasCode", valid);
        request.setAttribute("remainingSeconds", valid ? (otp.expires - now) / 1000 : 0);
        request.getRequestDispatcher("/WEB-INF/views/auth/register.jsp").forward(request, response);
    }

    private void clearVerifySession(HttpSession session) {
        session.removeAttribute("verifyAccountId");
        session.removeAttribute("verification");
    }
}
