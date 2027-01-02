package com.fixgo.controller;

import com.fixgo.util.FormUtil;
import com.fixgo.model.dao.InvoiceDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.dao.QualificationProfileDAO;
import com.fixgo.model.dao.QuotationDAO;
import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.identity.QualificationProfile;
import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.service.DispatchService;
import com.fixgo.service.MyOrderService;
import com.fixgo.service.ProfileService;
import com.fixgo.service.ScheduleService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.math.BigDecimal;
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
        Account account = (Account) request.getAttribute("account");

        FormUtil.showMessages(request, "message", "error");

        Long technicianId = account.getUser().getUserId();
        Technician technician = (Technician) account.getUser();
        List<QualificationProfile> profiles = new QualificationProfileDAO().findByTechnicianId(technicianId);
        boolean hasApproved = profileService.hasApprovedProfile(profiles);

        Location currentGps = DispatchService.getCurrentLocation(technicianId);
        Location techLocation = (currentGps != null) ? currentGps : technician.getBaseLocation();
        boolean technicianReady = DispatchService.isReady(technician);

        List<ServiceOrder> orders = new ServiceOrderDAO().findByTechnicianId(technicianId);

        // xác định đơn đang chọn (khớp tham số ?orderId=... từ QuotationServlet của TV 1)
        String rawId = request.getParameter("orderId");
        Long selectedId = FormUtil.positiveId(rawId != null ? rawId : request.getParameter("id"));
        if (selectedId == null && !orders.isEmpty()) {
            selectedId = orders.get(0).getServiceOrderId();
        }
        ServiceOrder selectedOrder = null;
        if (selectedId != null) {
            selectedOrder = myOrderService.getOwnedOrderWithDetails(selectedId, technicianId);
            if (selectedOrder == null) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
        }

        request.setAttribute("myOrdersPage", true);
        request.setAttribute("technician", technician);
        request.setAttribute("techLocation", techLocation);
        request.setAttribute("hasApprovedProfile", hasApproved);
        request.setAttribute("technicianReady", technicianReady);
        request.setAttribute("walletBalance", profileService.getWalletBalance(technician));
        request.setAttribute("techInitial", profileService.extractInitial(account.getUser().getFullName()));
        request.setAttribute("orders", orders);

        if (selectedOrder != null) {
            Long orderId = selectedOrder.getServiceOrderId();
            Quotation quotation = new QuotationDAO().findByOrderId(orderId);
            Invoice invoice = new InvoiceDAO().findByOrderId(orderId);

            BigDecimal laborCost = (invoice != null && invoice.getLaborCost() != null)
                    ? invoice.getLaborCost()
                    : selectedOrder.calculateLaborCost();
            BigDecimal materialCost = (invoice != null && invoice.getMaterialCost() != null)
                    ? invoice.getMaterialCost()
                    : ((quotation != null) ? quotation.calculateTotalMaterialCost() : BigDecimal.ZERO);
            BigDecimal totalAmount = laborCost.add(materialCost);

            String startDeadlineText = ScheduleService.startTime(selectedOrder).plusMinutes(30).format(TIME_FORMATTER);
            String quoteTimeText = (quotation != null && quotation.getCreatedAt() != null)
                    ? quotation.getCreatedAt().format(TIME_FORMATTER)
                    : "";

            // mở chế độ báo giá khi bấm "Đã tới nơi" (?view=quote) hoặc vừa nhập báo giá bị lỗi
            String viewParam = request.getParameter("view");
            boolean quoteMode = "quote".equals(viewParam) || request.getAttribute("error") != null;

            // đặt đúng tên thuộc tính khớp với parts/quotation_form.jsp của TV 1
            request.setAttribute("order", selectedOrder);
            request.setAttribute("quotation", quotation);
            request.setAttribute("invoice", invoice);
            request.setAttribute("laborCost", laborCost);
            request.setAttribute("materialCost", materialCost);
            request.setAttribute("totalAmount", totalAmount);

            request.setAttribute("customerInitial",
                    profileService.extractInitial(selectedOrder.getCustomer().getFullName()));
            request.setAttribute("serviceSummary", myOrderService.buildServiceSummary(selectedOrder));
            request.setAttribute("distanceText",
                    myOrderService.formatDistanceKm(techLocation, selectedOrder.getServiceLocation()));
            request.setAttribute("usingReadyGps", currentGps != null);
            request.setAttribute("startDeadlineText", startDeadlineText);
            request.setAttribute("quoteTimeText", quoteTimeText);
            request.setAttribute("quoteMode", quoteMode);
        }

        request.getRequestDispatcher("/WEB-INF/views/technician/my-orders.jsp").forward(request, response);
    }

    // xử lý nút Bắt đầu đi (action=start) và Hoàn thành (action=complete)
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        HttpSession session = request.getSession();
        Account account = (Account) request.getAttribute("account");

        Long orderId = FormUtil.positiveId(request.getParameter("orderId"));
        if (orderId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        String action = request.getParameter("action");
        Long technicianId = account.getUser().getUserId();
        String error;
        String message;
        if ("start".equals(action)) {
            error = myOrderService.startMoving(orderId, technicianId);
            message = "Đã bắt đầu di chuyển tới nhà khách hàng.";
        } else if ("complete".equals(action)) {
            error = myOrderService.completeOrder(orderId, technicianId);
            message = "Đã hoàn thành đơn dịch vụ và lập hóa đơn.";
        } else {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        session.setAttribute(error == null ? "message" : "error", error == null ? message : error);
        response.sendRedirect(request.getContextPath() + "/technician/my-orders?orderId=" + orderId);
    }
}
