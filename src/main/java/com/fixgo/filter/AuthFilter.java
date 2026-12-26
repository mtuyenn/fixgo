package com.fixgo.filter;

import com.fixgo.model.dao.AccountDAO;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.Role;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

@WebFilter(urlPatterns = {"/customer/*", "/technician/*", "/admin/*", "/profile",
        "/profile.jsp", "/payment", "/payment/*", "/offers.jsp"})
public class AuthFilter implements Filter {
    private final AccountDAO accountDAO = new AccountDAO();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        String path = httpRequest.getServletPath();
        if (path.equals("/offers.jsp")) {
            httpResponse.sendRedirect(httpRequest.getContextPath() + "/technician/orders");
            return;
        }

        HttpSession session = httpRequest.getSession(false);
        Account signedIn = null;
        if (session != null) {
            signedIn = (Account) session.getAttribute("account");
        }
        if (signedIn == null) {
            httpResponse.sendRedirect(httpRequest.getContextPath() + "/login");
            return;
        }

        Account account = accountDAO.findByEmail(signedIn.getEmail());
        if (account == null || account.getStatus() != AccountStatus.ACTIVE || account.getUser() == null
                || !account.getAccountId().equals(signedIn.getAccountId())) {
            session.invalidate();
            httpResponse.sendRedirect(httpRequest.getContextPath() + "/login");
            return;
        }

        Role required = requiredRole(path);
        if (required != null && account.getRole() != required) {
            httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        session.setAttribute("account", account);
        httpResponse.setHeader("Cache-Control", "no-store");
        chain.doFilter(request, response);
    }

    private Role requiredRole(String path) {
        if (path.equals("/customer") || path.startsWith("/customer/")) {
            return Role.CUSTOMER;
        }
        if (path.equals("/technician") || path.startsWith("/technician/")) {
            return Role.TECHNICIAN;
        }
        if (path.equals("/admin") || path.startsWith("/admin/")) {
            return Role.ADMIN;
        }
        return null;
    }
}
