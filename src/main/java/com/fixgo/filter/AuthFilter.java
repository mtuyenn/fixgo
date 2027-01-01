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
        "/profile.jsp", "/uploads/certificates/*", "/payment", "/payment/*", "/offers.jsp"})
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
        Account signedIn = session == null ? null : (Account) session.getAttribute("account");
        if (signedIn == null) {
            httpResponse.sendRedirect(loginRedirectUrl(httpRequest, path));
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
        request.setAttribute("account", account);
        httpResponse.setHeader("Cache-Control", "no-store");
        chain.doFilter(request, response);
    }

    private String loginRedirectUrl(HttpServletRequest request, String path) {
        String loginUrl = request.getContextPath() + "/login";
        if (!"/customer/orders".equals(path)) {
            return loginUrl;
        }
        String action = request.getParameter("action");
        if ("list".equals(action)) {
            return loginUrl + "?next=orders";
        }
        if ("new".equals(action)) {
            String serviceId = request.getParameter("serviceId");
            if (serviceId != null && serviceId.matches("[1-9][0-9]{0,18}")) {
                return loginUrl + "?next=order&serviceId=" + serviceId;
            }
            return loginUrl + "?next=order";
        }
        return loginUrl;
    }

    private Role requiredRole(String path) {
        if (path.equals("/customer") || path.startsWith("/customer/")
                || path.equals("/payment") || path.startsWith("/payment/")) {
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
