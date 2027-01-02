package com.fixgo.controller;

import com.fixgo.model.dao.InvoiceDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.service.PaymentService;
import com.fixgo.util.FormUtil;
import com.fixgo.util.VnPayUtil;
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

    private final InvoiceDAO invoiceDAO = new InvoiceDAO();
    private final PaymentService paymentService = new PaymentService();
    private final ServiceOrderDAO serviceOrderDAO = new ServiceOrderDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Account account = (Account) request.getAttribute("account");
        String path = request.getServletPath();
        if ("/payment/return".equals(path)) {
            handleVnPayReturn(request, response, account);
            return;
        }

        Long orderId = FormUtil.positiveId(request.getParameter("orderId"));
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
        boolean allowed = technicianView ? order.assignedTo(userId) : order.belongsToCustomer(userId);
        if (!allowed) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Invoice invoice = invoiceDAO.findByOrderId(orderId);
        request.setAttribute("order", order);
        request.setAttribute("invoice", invoice);
        if (invoice != null) {
            request.setAttribute("codWaiting", paymentService.isCodWaiting(invoice.getInvoiceId()));
        }

        String viewPath = technicianView
                ? "/WEB-INF/views/technician/parts/cod-confirm.jsp"
                : "/WEB-INF/views/customer/parts/invoice.jsp";
        request.getRequestDispatcher(viewPath).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        if ("/payment/return".equals(request.getServletPath())) {
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }

        Long id = FormUtil.positiveId(request.getParameter("invoiceId"));
        if (id == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        Invoice invoice = invoiceDAO.findByIdWithDetails(id);
        if (invoice == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        ServiceOrder order = invoice.getServiceOrder();
        Account account = (Account) request.getAttribute("account");
        Long userId = account.getUser().getUserId();
        boolean technician = "/technician/payment".equals(request.getServletPath());
        boolean allowed = technician ? order.assignedTo(userId) : order.belongsToCustomer(userId);
        if (!allowed) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        HttpSession session = request.getSession();
        String method = request.getParameter("method");
        String destination = technician ? "/technician/my-orders?orderId=" : "/customer/orders?action=detail&id=";
        try {
            if (technician) {
                boolean paid = paymentService.confirmCodByTechnician(invoice, userId);
                session.setAttribute("message", paid
                        ? "Đã xác nhận thu tiền mặt."
                        : "Hóa đơn này đã được thanh toán.");
            } else if (PaymentService.isPaid(invoice)) {
                session.setAttribute("detailMessage", "Hóa đơn này đã được thanh toán.");
            } else if ("cod".equals(method)) {
                paymentService.requestCodByCustomer(invoice, userId);
                session.setAttribute("detailMessage", "Đã chọn thanh toán tiền mặt.");
            } else if ("cancel_cod".equals(method)) {
                paymentService.cancelCodRequest(invoice, userId);
            } else if ("vnpay".equals(method)) {
                PaymentService.checkCompleted(invoice);
                String payUrl = VnPayUtil.buildPaymentUrl(
                        id, invoice.getTotalAmount(), buildReturnUrl(request), request.getRemoteAddr());
                response.sendRedirect(payUrl);
                return;
            } else {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            session.setAttribute(technician ? "error" : "detailMessage", e.getMessage());
        }
        response.sendRedirect(request.getContextPath() + destination + order.getServiceOrderId());
    }

    // đón kết quả từ VNPay, kiểm tra chữ ký và quay về trang chi tiết đơn hàng
    private void handleVnPayReturn(HttpServletRequest request, HttpServletResponse response,
                                   Account account) throws IOException {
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
            session.setAttribute("listMessage", "Không tìm thấy hóa đơn thanh toán hợp lệ.");
            response.sendRedirect(request.getContextPath() + "/customer/orders?action=list");
            return;
        }
        if (!invoice.getServiceOrder().belongsToCustomer(account.getUser().getUserId())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Long orderId = invoice.getServiceOrder().getServiceOrderId();
        String detailUrl = request.getContextPath() + "/customer/orders?action=detail&id=" + orderId;

        if (!VnPayUtil.isSuccessResponse(params)) {
            session.setAttribute("detailMessage", "Thanh toán không thành công hoặc giao dịch đã bị hủy.");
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
            session.setAttribute("detailMessage", "Thanh toán hóa đơn qua VNPay thành công.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            session.setAttribute("detailMessage", e.getMessage());
        }
        response.sendRedirect(detailUrl);
    }

    private static String buildReturnUrl(HttpServletRequest request) {
        int port = request.getServerPort();
        String portPart = (port == 80 || port == 443) ? "" : ":" + port;
        return request.getScheme() + "://" + request.getServerName() + portPart
                + request.getContextPath() + "/payment/return";
    }
}
