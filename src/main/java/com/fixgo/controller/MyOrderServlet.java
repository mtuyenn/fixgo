package com.fixgo.controller;

import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.identity.QualificationProfile;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.enumeration.AvailabilityStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.service.DispatchService;
import com.fixgo.service.MyOrderService;
import com.fixgo.service.ProfileService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

// điều khiển trang Đơn của tôi cho kỹ thuật viên (UC13):
// PC 4 (Đã nhận đơn), PC 5 (Đang tới nhà khách), ghép form báo giá của TV 1 và Hoàn thành đơn
@WebServlet("/technician/my-orders")
public class MyOrderServlet extends HttpServlet {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private final MyOrderService myOrderService = new MyOrderService();
    private final ProfileService profileService = new ProfileService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        Account account = getAuthenticatedTechnician(session, response);
        if (account == null) {
            if (!response.isCommitted()) {
                response.sendRedirect(request.getContextPath() + "/login");
            }
            return;
        }

        // thông báo một lần (bao gồm cả thông báo sau khi QuotationServlet của TV 1 redirect về)
        Object flashMessage = session.getAttribute("message");
        Object flashError = session.getAttribute("error");
        request.setAttribute("message", flashMessage);
        request.setAttribute("error", flashError);
        session.removeAttribute("message");
        session.removeAttribute("error");

        Long technicianId = account.getUser().getUserId();
        Technician technician = profileService.getTechnician(technicianId);
        List<QualificationProfile> profiles = profileService.getQualifications(technicianId);
        boolean hasApproved = profileService.hasApprovedProfile(profiles);

        Location currentGps = DispatchService.getCurrentLocation(technicianId);
        Location techLocation = (currentGps != null) ? currentGps : technician.getBaseLocation();
        boolean technicianReady = technician.getAvailabilityStatus() == AvailabilityStatus.AVAILABLE
                && currentGps != null;

        List<ServiceOrder> orders = myOrderService.getTechnicianOrders(technicianId);

        // xác định đơn đang chọn (khớp tham số ?orderId=... từ QuotationServlet của TV 1)
        String rawId = request.getParameter("orderId");
        if (rawId == null) {
            rawId = request.getParameter("id");
        }
        Long selectedId = parseLong(rawId);
        ServiceOrder selectedOrder = null;

        if (selectedId != null) {
            selectedOrder = myOrderService.getOwnedOrderWithDetails(selectedId, technicianId);
            if (selectedOrder == null) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
        } else if (!orders.isEmpty()) {
            Long firstOrderId = orders.get(0).getServiceOrderId();
            selectedOrder = myOrderService.getOwnedOrderWithDetails(firstOrderId, technicianId);
        }

        request.setAttribute("myOrdersPage", true);
        request.setAttribute("technician", technician);
        request.setAttribute("techLocation", techLocation);
        request.setAttribute("hasApprovedProfile", hasApproved);
        request.setAttribute("canToggleReady", hasApproved);
        request.setAttribute("technicianReady", technicianReady);
        request.setAttribute("walletBalance", profileService.getWalletBalance(technicianId));
        request.setAttribute("techInitial", profileService.extractInitial(account.getUser().getFullName()));
        request.setAttribute("orders", orders);

        if (selectedOrder != null) {
            Long orderId = selectedOrder.getServiceOrderId();
            Quotation quotation = myOrderService.getQuotationByOrderId(orderId);
            Invoice invoice = myOrderService.getInvoiceByOrderId(orderId);

            BigDecimal laborCost = (invoice != null && invoice.getLaborCost() != null)
                    ? invoice.getLaborCost()
                    : selectedOrder.calculateLaborCost();
            BigDecimal materialCost = (invoice != null && invoice.getMaterialCost() != null)
                    ? invoice.getMaterialCost()
                    : ((quotation != null) ? quotation.calculateTotalMaterialCost() : BigDecimal.ZERO);
            BigDecimal totalAmount = laborCost.add(materialCost);
            BigDecimal commissionFee = myOrderService.calculateCommissionFee(laborCost);
            BigDecimal netEarning = myOrderService.calculateNetEarning(totalAmount, commissionFee);

            LocalDateTime baseTime = (selectedOrder.getAppointmentTime() != null)
                    ? selectedOrder.getAppointmentTime()
                    : selectedOrder.getBookingTime();
            String startDeadlineText = (baseTime != null)
                    ? baseTime.plusMinutes(30).format(TIME_FORMATTER)
                    : "";
            String quoteTimeText = (quotation != null && quotation.getCreatedAt() != null)
                    ? quotation.getCreatedAt().format(TIME_FORMATTER)
                    : "";

            // mở chế độ báo giá khi bấm "Đã tới nơi" (?view=quote) hoặc vừa nhập báo giá bị lỗi
            String viewParam = request.getParameter("view");
            boolean quoteMode = (viewParam != null && viewParam.equals("quote")) || flashError != null;

            // đặt đúng tên thuộc tính khớp với parts/quotation_form.jsp của TV 1
            request.setAttribute("order", selectedOrder);
            request.setAttribute("quotation", quotation);
            request.setAttribute("invoice", invoice);
            request.setAttribute("laborCost", laborCost);
            request.setAttribute("materialCost", materialCost);
            request.setAttribute("totalAmount", totalAmount);
            request.setAttribute("commissionFee", commissionFee);
            request.setAttribute("netEarning", netEarning);

            request.setAttribute("customerInitial",
                    profileService.extractInitial(selectedOrder.getCustomer().getFullName()));
            request.setAttribute("serviceSummary", myOrderService.buildServiceSummary(selectedOrder));
            request.setAttribute("distanceText",
                    myOrderService.formatDistanceKm(techLocation, selectedOrder.getServiceLocation()));
            request.setAttribute("usingLiveGps", currentGps != null);
            request.setAttribute("startDeadlineText", startDeadlineText);
            request.setAttribute("quoteTimeText", quoteTimeText);
            request.setAttribute("quoteMode", quoteMode);
        }

        request.getRequestDispatcher("/my_orders.jsp").forward(request, response);
    }

    // xử lý nút Bắt đầu đi (action=start) và Hoàn thành (action=complete)
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        HttpSession session = request.getSession();
        Account account = getAuthenticatedTechnician(session, response);
        if (account == null) {
            if (!response.isCommitted()) {
                response.sendRedirect(request.getContextPath() + "/login");
            }
            return;
        }

        Long orderId = parseLong(request.getParameter("orderId"));
        if (orderId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        String action = request.getParameter("action");
        if (action == null) {
            action = "";
        }

        Long technicianId = account.getUser().getUserId();

        if (action.equals("start")) {
            String error = myOrderService.startMoving(orderId, technicianId);
            if (error != null) {
                session.setAttribute("error", error);
            } else {
                session.setAttribute("message", "Đã bắt đầu di chuyển tới nhà khách hàng.");
            }
        } else if (action.equals("complete")) {
            String error = myOrderService.completeOrder(orderId, technicianId);
            if (error != null) {
                session.setAttribute("error", error);
            } else {
                session.setAttribute("message", "Đã hoàn thành đơn dịch vụ và lập hóa đơn.");
            }
        } else {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        response.sendRedirect(request.getContextPath() + "/technician/my-orders?orderId=" + orderId);
    }

    private Account getAuthenticatedTechnician(HttpSession session, HttpServletResponse response)
            throws IOException {
        Account sessionAcc = (Account) session.getAttribute("account");
        if (sessionAcc == null) {
            return null;
        }
        Account account = profileService.getActiveAccount(sessionAcc.getEmail());
        if (account == null) {
            session.invalidate();
            return null;
        }
        if (account.getRole() != Role.TECHNICIAN) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return null;
        }
        session.setAttribute("account", account);
        return account;
    }

    private Long parseLong(String val) {
        if (val == null || val.isBlank()) {
            return null;
        }
        try {
            long id = Long.parseLong(val.trim());
            return id > 0 ? id : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
