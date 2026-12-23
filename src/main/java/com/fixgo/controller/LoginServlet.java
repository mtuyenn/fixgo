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

import java.awt.*;
import java.io.IOException;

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
        }
        email = email.trim();

        Account account = accountDAO.findByEmail(email);
        String message;

        if (account == null || !PasswordUtil.checkPassword(password, account.getPasswordHash())) {
            message = "Email hoặc mật khẩu chưa đúng.";
        } else if (account.getStatus() == AccountStatus.LOCKED) {
            message = "Tài khoản của bạn đã bị khóa.";
        } else if (account.getStatus() == AccountStatus.PENDING_VERIFICATION) {
            message = "Tài khoản chưa xác minh email. Bạn nhập mã đã gửi qua email để xác minh.";
        } else {
            // đăng nhập đúng: đổi mã session rồi lưu account vào session
            HttpSession session = request.getSession();
            request.changeSessionId();
            session.setAttribute("account", account);

            String next = request.getParameter("next");
            boolean booking = account.getRole() == Role.CUSTOMER && "order".equals(next);
            String destination;
            if (booking) {
                destination = "/customer/orders?action=new";
                String serviceId = request.getParameter("serviceId");
                if (serviceId != null && serviceId.matches("[1-9][0-9]{0,18}")) {
                    destination += "&serviceId=" + serviceId;
                }
            } else if (account.getRole() == Role.CUSTOMER && "orders".equals(next)) {
                destination = "/customer/orders?action=list";
            } else {
                destination = getHomePage(account.getRole());
            }
            response.sendRedirect(request.getContextPath() + destination);
            return;
        }

        // đăng nhập sai: quay lại trang đăng nhập, giữ email đã gõ
        request.setAttribute("message", message);
        request.setAttribute("email", email);
        request.getRequestDispatcher("/login.jsp").forward(request, response);
    }

    // trang đầu tiên của từng vai trò
    private String getHomePage(Role role) {
        if (role == Role.TECHNICIAN) {
            return "/technician/orders";
        } else if (role == Role.ADMIN) {
            return "/admin/users";
        } else {
            return "/";
        }
    }
}
