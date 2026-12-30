package com.fixgo.controller;

import com.fixgo.model.dao.InvoiceDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.service.PaymentService;
import com.fixgo.util.VnPayUtil;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

// hiển thị hóa đơn, xử lý thanh toán VNPay Sandbox và xác nhận thu tiền mặt (COD)
@WebServlet(urlPatterns = {"/payment", "/payment/return", "/technician/payment"})
public class PaymentServlet extends HttpServlet {

    private final PaymentService paymentService = new PaymentService();
    private final InvoiceDAO invoiceDAO = new InvoiceDAO();
    private final ServiceOrderDAO serviceOrderDAO = new ServiceOrderDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Account account = getSignedInAccount(request);
        if (account == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        String includedPath = (String) request.getAttribute(RequestDispatcher.INCLUDE_SERVLET_PATH);
        String path = (includedPath != null) ? includedPath : request.getServletPath();

        if ("/payment/return".equals(path)) {
            handleVnPayReturn(request, response, account);
            return;
        }

        Long orderId = parseLong(request.getParameter("orderId"));
        if (orderId == null && request.getAttribute("order") instanceof ServiceOrder existingOrder) {
            orderId = existingOrder.getServiceOrderId();
        }
        if (orderId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        ServiceOrder order = serviceOrderDAO.findByIdWithDetails(orderId);
        if (order == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        Long userId = account.getUser().getUserId();
        boolean technicianView = "/technician/payment".equals(path);
        ServiceOrderProcessing processing = order.getProcessing();
        boolean allowed = technicianView
                ? (account.getRole() == Role.TECHNICIAN
                        && processing != null
                        && processing.getTechnician() != null
                        && processing.getTechnician().getUserId().equals(userId))
                : (account.getRole() == Role.CUSTOMER
                        && order.getCustomer().getUserId().equals(userId));
        if (!allowed) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Invoice invoice = invoiceDAO.findByOrderId(orderId);
        boolean codWaiting = invoice != null
                && invoice.getPayment() == null
                && paymentService.isCodWaiting(invoice.getInvoiceId());

        request.setAttribute("order", order);
        request.setAttribute("invoice", invoice);
        request.setAttribute("codWaiting", codWaiting);

        String viewPath = technicianView ? "/parts/cod_confirm.jsp" : "/parts/invoice.jsp";
        if (includedPath != null) {
            request.getRequestDispatcher(viewPath).include(request, response);
        } else {
            request.getRequestDispatcher(viewPath).forward(request, response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        request.setCharacterEncoding("UTF-8");
        Account account = getSignedInAccount(request);
        if (account == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        String path = request.getServletPath();
        if ("/payment".equals(path)) {
            handleCustomerPayment(request, response, account);
        } else if ("/technician/payment".equals(path)) {
            handleTechnicianConfirmCod(request, response, account);
        } else {
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        }
    }

    // khách hàng chọn thanh toán qua VNPay hoặc tiền mặt (COD)
    private void handleCustomerPayment(HttpServletRequest request, HttpServletResponse response,
                                       Account account) throws IOException {
        if (account.getRole() != Role.CUSTOMER) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Long invoiceId = parseLong(request.getParameter("invoiceId"));
        if (invoiceId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        Invoice invoice = invoiceDAO.findByIdWithDetails(invoiceId);
        if (invoice == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        Long customerId = account.getUser().getUserId();
        if (!invoice.getServiceOrder().getCustomer().getUserId().equals(customerId)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        HttpSession session = request.getSession();
        Long orderId = invoice.getServiceOrder().getServiceOrderId();
        String detailUrl = request.getContextPath() + "/customer/orders?action=detail&id=" + orderId;

        if (invoice.getPayment() != null) {
            session.setAttribute("message", "Hóa đơn này đã được thanh toán.");
            response.sendRedirect(detailUrl);
            return;
        }

        String method = request.getParameter("method");
        try {
            if ("vnpay".equals(method)) {
                ServiceOrderProcessing processing = invoice.getServiceOrder().getProcessing();
                if (processing == null
                        || processing.getProcessingStatus() != OrderProcessingStatus.COMPLETED) {
                    session.setAttribute("error", "Đơn dịch vụ chưa hoàn thành để thanh toán.");
                    response.sendRedirect(detailUrl);
                    return;
                }
                String payUrl = VnPayUtil.buildPaymentUrl(
                        invoiceId, invoice.getTotalAmount(), buildReturnUrl(request), request.getRemoteAddr());
                response.sendRedirect(payUrl);
                return;
            }
            if ("cod".equals(method)) {
                paymentService.requestCodByCustomer(invoiceId, customerId);
                session.setAttribute("message", "Đã chọn thanh toán tiền mặt.");
                response.sendRedirect(detailUrl);
                return;
            }
            if ("cancel_cod".equals(method)) {
                paymentService.cancelCodRequest(invoiceId, customerId);
                response.sendRedirect(detailUrl);
                return;
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            session.setAttribute("error", e.getMessage());
            response.sendRedirect(detailUrl);
            return;
        }

        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
    }

    // kỹ thuật viên xác nhận đã nhận đủ tiền mặt từ khách cho hóa đơn COD
    private void handleTechnicianConfirmCod(HttpServletRequest request, HttpServletResponse response,
                                            Account account) throws IOException {
        if (account.getRole() != Role.TECHNICIAN) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Long invoiceId = parseLong(request.getParameter("invoiceId"));
        if (invoiceId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        Invoice invoice = invoiceDAO.findByIdWithDetails(invoiceId);
        if (invoice == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        ServiceOrderProcessing processing = invoice.getServiceOrder().getProcessing();
        Long technicianId = account.getUser().getUserId();
        if (processing == null
                || processing.getTechnician() == null
                || !processing.getTechnician().getUserId().equals(technicianId)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        HttpSession session = request.getSession();
        Long orderId = invoice.getServiceOrder().getServiceOrderId();
        try {
            boolean completed = paymentService.confirmCodByTechnician(invoiceId, technicianId);
            session.setAttribute("message", completed
                    ? "Đã xác nhận thu tiền mặt."
                    : "Hóa đơn này đã được thanh toán.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            session.setAttribute("error", e.getMessage());
        }
        response.sendRedirect(request.getContextPath() + "/technician/my-orders?orderId=" + orderId);
    }

    // đón kết quả từ VNPay, kiểm tra chữ ký và quay về trang chi tiết đơn hàng
    private void handleVnPayReturn(HttpServletRequest request, HttpServletResponse response,
                                   Account account) throws IOException {
        if (account.getRole() != Role.CUSTOMER) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Map<String, String> params = new HashMap<>();
        request.getParameterMap().forEach((key, values) -> {
            if (values != null && values.length > 0) {
                params.put(key, values[0]);
            }
        });

        HttpSession session = request.getSession();
        Long invoiceId = VnPayUtil.parseInvoiceId(params.get("vnp_TxnRef"));
        Invoice invoice = (invoiceId != null) ? invoiceDAO.findByIdWithDetails(invoiceId) : null;
        if (invoice == null) {
            session.setAttribute("error", "Không tìm thấy hóa đơn thanh toán hợp lệ.");
            response.sendRedirect(request.getContextPath() + "/customer/orders");
            return;
        }
        if (!invoice.getServiceOrder().getCustomer().getUserId().equals(account.getUser().getUserId())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Long orderId = invoice.getServiceOrder().getServiceOrderId();
        String detailUrl = request.getContextPath() + "/customer/orders?action=detail&id=" + orderId;

        if (!VnPayUtil.isSuccessResponse(params)) {
            session.setAttribute("error", "Thanh toán không thành công hoặc giao dịch đã bị hủy.");
            response.sendRedirect(detailUrl);
            return;
        }

        String vnpTxnNo = params.get("vnp_TransactionNo");
        String transactionId = (vnpTxnNo != null && !vnpTxnNo.isBlank() && !"0".equals(vnpTxnNo.trim()))
                ? vnpTxnNo.trim()
                : params.get("vnp_TxnRef");
        BigDecimal paidAmount = VnPayUtil.parseVnpAmount(params.get("vnp_Amount"));

        try {
            paymentService.completeVnPayPayment(invoiceId, transactionId, paidAmount);
            session.setAttribute("message", "Thanh toán hóa đơn qua VNPay thành công.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            session.setAttribute("error", e.getMessage());
        }
        response.sendRedirect(detailUrl);
    }

    private static Account getSignedInAccount(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Account account = (session != null) ? (Account) session.getAttribute("account") : null;
        return (account != null && account.getUser() != null) ? account : null;
    }

    private static String buildReturnUrl(HttpServletRequest request) {
        int port = request.getServerPort();
        String portPart = (port == 80 || port == 443) ? "" : ":" + port;
        return request.getScheme() + "://" + request.getServerName() + portPart
                + request.getContextPath() + "/payment/return";
    }

    private static Long parseLong(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            long value = Long.parseLong(raw.trim());
            return value > 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
