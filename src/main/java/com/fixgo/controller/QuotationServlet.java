package com.fixgo.controller;

import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.Role;
import com.fixgo.service.QuotationService;
import com.fixgo.service.QuotationService.MaterialInput;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

// xử lý báo giá vật tư: thợ lập và chốt quyết định duyệt/từ chối tại nhà, khách xem chi tiết tiến độ
@WebServlet(urlPatterns = {"/technician/quotation", "/customer/quotation"})
public class QuotationServlet extends HttpServlet {

    private final QuotationService quotationService = new QuotationService();
    private final ServiceOrderDAO serviceOrderDAO = new ServiceOrderDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Account account = (session != null) ? (Account) session.getAttribute("account") : null;
        if (account == null || account.getUser() == null) {
            response.sendRedirect(request.getContextPath() + "/login");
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
        boolean customerView = "/customer/quotation".equals(request.getServletPath());
        if (customerView) {
            if (account.getRole() != Role.CUSTOMER
                    || !order.getCustomer().getUserId().equals(userId)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
        } else {
            ServiceOrderProcessing processing = order.getProcessing();
            if (account.getRole() != Role.TECHNICIAN
                    || processing == null
                    || processing.getTechnician() == null
                    || !processing.getTechnician().getUserId().equals(userId)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
        }

        Quotation quotation = quotationService.findByOrderId(orderId);
        BigDecimal laborCost = order.calculateLaborCost();
        BigDecimal materialCost = (quotation != null)
                ? quotation.calculateTotalMaterialCost()
                : BigDecimal.ZERO;

        request.setAttribute("order", order);
        request.setAttribute("quotation", quotation);
        request.setAttribute("laborCost", laborCost);
        request.setAttribute("materialCost", materialCost);
        request.setAttribute("totalAmount", laborCost.add(materialCost));

        String viewPath = customerView ? "/parts/quotation_view.jsp" : "/parts/quotation_form.jsp";
        request.getRequestDispatcher(viewPath).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        if (!"/technician/quotation".equals(request.getServletPath())) {
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }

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

        Long orderId = parseLong(request.getParameter("orderId"));
        if (orderId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        String decision = request.getParameter("decision");
        String description = request.getParameter("inspectionDescription");
        boolean noMaterial = "true".equals(request.getParameter("noMaterial"));
        Long technicianId = account.getUser().getUserId();

        try {
            if ("approve".equals(decision)) {
                List<MaterialInput> materials = noMaterial ? List.of() : parseMaterials(request);
                quotationService.approveQuotation(orderId, technicianId, description, materials);
                session.setAttribute("message", "Đã duyệt báo giá.");
            } else if ("reject".equals(decision)) {
                quotationService.rejectQuotation(orderId, technicianId, description);
                session.setAttribute("message", "Đã từ chối báo giá.");
            } else {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            session.setAttribute("error", e.getMessage());
        }
        response.sendRedirect(request.getContextPath() + "/technician/my-orders?orderId=" + orderId);
    }

    // đọc danh sách vật tư từ các dòng nhập trên form báo giá
    private List<MaterialInput> parseMaterials(HttpServletRequest request) {
        String[] names = request.getParameterValues("materialName");
        String[] units = request.getParameterValues("unit");
        String[] prices = request.getParameterValues("unitPrice");
        String[] quantities = request.getParameterValues("quantity");

        List<MaterialInput> materials = new ArrayList<>();
        if (names == null) {
            return materials;
        }

        for (int i = 0; i < names.length; i++) {
            String name = (names[i] != null) ? names[i].trim() : "";
            BigDecimal price = parseDecimal((prices != null && i < prices.length) ? prices[i] : null);
            if (name.isEmpty()) {
                if (price != null && price.signum() > 0) {
                    throw new IllegalArgumentException("Vui lòng nhập tên vật tư cho dòng đã điền đơn giá.");
                }
                continue;
            }
            String unit = (units != null && i < units.length && units[i] != null && !units[i].isBlank())
                    ? units[i].trim()
                    : "cái";
            if (name.length() > 255 || unit.length() > 255) {
                throw new IllegalArgumentException("Tên vật tư và đơn vị tối đa 255 ký tự.");
            }
            Long quantity = parseLong((quantities != null && i < quantities.length) ? quantities[i] : null);

            if (price == null || price.signum() <= 0
                    || quantity == null || quantity <= 0 || quantity > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Đơn giá và số lượng vật tư phải hợp lệ và lớn hơn 0.");
            }
            materials.add(new MaterialInput(name, unit, price, quantity.intValue()));
        }
        return materials;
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

    // đọc số tiền trực tiếp bằng BigDecimal để giữ đúng phần thập phân (ví dụ 150000.00)
    public static BigDecimal parseDecimal(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
