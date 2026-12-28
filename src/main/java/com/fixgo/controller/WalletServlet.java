package com.fixgo.controller;

import com.fixgo.model.dao.WalletDAO;
import com.fixgo.model.entity.billing.Wallet;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.enumeration.Role;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.math.BigDecimal;

// trang ví của kỹ thuật viên (UC14): xem số dư khả dụng và rút tiền mô phỏng
@WebServlet("/technician/wallet")
public class WalletServlet extends HttpServlet {

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999.99");
    private final WalletDAO walletDAO = new WalletDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Account account = (session != null) ? (Account) session.getAttribute("account") : null;
        if (account == null || account.getUser() == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        if (account.getRole() != Role.TECHNICIAN) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        // thông báo một lần sau khi redirect
        request.setAttribute("message", session.getAttribute("message"));
        request.setAttribute("error", session.getAttribute("error"));
        session.removeAttribute("message");
        session.removeAttribute("error");

        Long technicianId = account.getUser().getUserId();
        Wallet wallet = walletDAO.findOrCreateByTechnicianId(technicianId);
        request.setAttribute("wallet", wallet);
        request.getRequestDispatcher("/wallet.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        HttpSession session = request.getSession(false);
        Account account = (session != null) ? (Account) session.getAttribute("account") : null;
        if (account == null || account.getUser() == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        if (account.getRole() != Role.TECHNICIAN) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String bankName = request.getParameter("bankName");
        String bankAccount = request.getParameter("bankAccount");
        String cleanBank = (bankName != null) ? bankName.trim() : "";
        String cleanAccount = (bankAccount != null) ? bankAccount.trim() : "";
        if (cleanBank.isEmpty() || cleanBank.length() > 100
                || !cleanAccount.matches("\\d{6,20}")) {
            session.setAttribute("error", "Vui lòng nhập tên ngân hàng và số tài khoản hợp lệ (6–20 chữ số).");
            response.sendRedirect(request.getContextPath() + "/technician/wallet");
            return;
        }

        BigDecimal amount = parseAmount(request.getParameter("amount"));
        if (amount == null) {
            session.setAttribute("error", "Vui lòng nhập số tiền rút hợp lệ lớn hơn 0.");
            response.sendRedirect(request.getContextPath() + "/technician/wallet");
            return;
        }

        Long technicianId = account.getUser().getUserId();
        try {
            walletDAO.withdraw(technicianId, amount);
            String maskedAccount = "••••" + cleanAccount.substring(cleanAccount.length() - 4);
            session.setAttribute("message",
                    "Đã rút tiền về " + cleanBank + " (" + maskedAccount + ") thành công.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            session.setAttribute("error", "Số dư khả dụng trong ví không đủ.");
        }
        response.sendRedirect(request.getContextPath() + "/technician/wallet");
    }

    // đọc số tiền dương, tối đa 2 chữ số thập phân khớp cột NUMERIC(15, 2)
    public static BigDecimal parseAmount(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(raw.trim());
            if (value.signum() <= 0 || value.scale() > 2 || value.compareTo(MAX_AMOUNT) > 0) {
                return null;
            }
            return value;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
