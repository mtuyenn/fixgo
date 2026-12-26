package com.fixgo.controller;

import com.fixgo.model.dao.AccountDAO;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.util.PasswordUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Locale;

@WebServlet(urlPatterns = {"/login", "/logout"})
public class LoginServlet extends HttpServlet {

    private final AccountDAO accountDAO = new AccountDAO();

    // mở trang đăng nhập, hoặc đăng xuất
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (request.getServletPath().equals("/logout")) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            response.sendRedirect(request.getContextPath() + "/");
            return;
        }

        request.getRequestDispatcher("/login.jsp").forward(request, response);
    }

    // người dùng bấm nút Đăng nhập
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        String email = request.getParameter("email");
        String password = request.getParameter("password");
        if (email == null) {
            email = "";
        } else {
            email = email.trim().toLowerCase(Locale.ROOT);
        }

        Account account = accountDAO.findByEmail(email);
        String error = null;

        if (account == null || !PasswordUtil.checkPassword(password, account.getPasswordHash())) {
            error = "Email hoặc mật khẩu chưa đúng.";
        } else if (account.getStatus() == AccountStatus.LOCKED) {
            error = "Tài khoản của bạn đã bị khóa.";
        }

        if (error != null) {
            request.setAttribute("message", error);
            request.setAttribute("email", email);
            request.getRequestDispatcher("/login.jsp").forward(request, response);
            return;
        }

        HttpSession session = request.getSession();
        session.removeAttribute(TechnicianOrderServlet.GPS_SESSION); // xóa GPS của thợ nếu đăng nhập đè mà chưa đăng xuất
        request.changeSessionId();
        if (account.getStatus() == AccountStatus.PENDING_VERIFICATION) {
            session.removeAttribute("account");
            session.setAttribute("verifyAccountId", account.getAccountId());
            response.sendRedirect(request.getContextPath() + "/verify");
            return;
        }

        session.removeAttribute("verifyAccountId");
        session.setAttribute("account", account);
        String nextPage = destinationAfterLogin(account.getRole(), request);
        response.sendRedirect(request.getContextPath() + nextPage);
    }

    private String destinationAfterLogin(Role role, HttpServletRequest request) {
        if (role == Role.TECHNICIAN) {
            return "/technician/orders";
        }

        if (role == Role.ADMIN) {
            return "/admin/users";
        }

        if (role != Role.CUSTOMER) {
            return "/";
        }

        String next = request.getParameter("next");
        if ("orders".equals(next)) {
            return "/customer/orders?action=list";
        }
        if (!"order".equals(next)) {
            return "/";
        }

        String serviceId = request.getParameter("serviceId");
        if (serviceId == null) {
            return "/services";
        }
        try {
            long id = Long.parseLong(serviceId);
            if (id > 0) {
                return "/customer/orders?action=new&serviceId=" + id;
            }
        } catch (NumberFormatException e) {
            return "/services";
        }
        return "/services";
    }
}
