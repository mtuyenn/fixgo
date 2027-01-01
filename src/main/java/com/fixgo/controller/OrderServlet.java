package com.fixgo.controller;

import com.fixgo.model.dao.CustomerDAO;
import com.fixgo.model.dao.InvoiceDAO;
import com.fixgo.model.dao.QuotationDAO;
import com.fixgo.util.FormUtil;
import com.fixgo.model.dao.ServiceDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.dao.ServiceOrderProcessingDAO;
import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.catalog.Service;
import com.fixgo.model.entity.catalog.ServiceCategory;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.identity.Customer;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.service.BookingService.BookingForm;
import com.fixgo.service.BookingService.BookingRequest;
import com.fixgo.service.BookingService.ExpiredForm;
import com.fixgo.service.BookingService.InvalidBooking;
import com.fixgo.service.BookingService;
import com.fixgo.service.CatalogService;
import com.fixgo.service.CustomerOrderListService;
import com.fixgo.service.DispatchService;
import com.fixgo.service.PaymentService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@WebServlet("/customer/orders")
public class OrderServlet extends HttpServlet {
    private static final String BOOKING_FORM = "bookingForm";
    private final BookingService bookingService = new BookingService();
    private final CustomerOrderListService orderListService = new CustomerOrderListService();
    private final ServiceOrderDAO orderDAO = new ServiceOrderDAO();
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm · dd/MM/uuuu");

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Account account = (Account) request.getAttribute("account");
        String action = request.getParameter("action");
        long customerId = account.getUser().getUserId();
        if ("new".equals(action)) {
            showForm(request, response, customerId);
        } else if ("list".equals(action)) {
            showList(request, response, customerId);
        } else if ("created".equals(action) || "detail".equals(action)) {
            showOrder(request, response, customerId, "created".equals(action));
        } else {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void showForm(HttpServletRequest request, HttpServletResponse response, long customerId)
            throws ServletException, IOException {
        String id = request.getParameter("serviceId");
        if (id == null) {
            response.sendRedirect(request.getContextPath() + "/services");
            return;
        }
        Long serviceId = FormUtil.positiveId(id);
        Service selected = serviceId == null ? null : new ServiceDAO().findById(serviceId);
        if (serviceId == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            request.setAttribute("serviceError", "Mã dịch vụ không hợp lệ.");
        } else if (selected == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            request.setAttribute("serviceError", "Dịch vụ này không còn trong danh mục.");
        } else {
            Customer customer = new CustomerDAO().findByIdWithAddresses(customerId);
            ServiceCategory category = selected.getServiceCategory();
            List<Service> services = new ArrayList<>(category.getServices());
            services.remove(selected);
            services.add(0, selected);
            request.setAttribute("selectedService", selected);
            request.setAttribute("savedAddresses", customer.getAddresses());
            request.setAttribute("groupServices", services);
            request.setAttribute("selectedCategoryName", CatalogService.categoryLabel(category));
            BookingForm form = new BookingForm(customerId, serviceId);
            request.getSession().setAttribute(BOOKING_FORM, form);
            request.setAttribute("bookingToken", form.getToken());
        }
        request.getRequestDispatcher("/WEB-INF/views/customer/order-form.jsp").forward(request, response);
    }

    private void showList(HttpServletRequest request, HttpServletResponse response, long customerId)
            throws ServletException, IOException {
        String query = Objects.toString(request.getParameter("q"), "").strip();
        String from = Objects.toString(request.getParameter("from"), "");
        String to = Objects.toString(request.getParameter("to"), "");
        String period = request.getParameter("period");
        if (period == null) period = from.isBlank() && to.isBlank() ? "all" : "custom";
        FormUtil.showMessages(request, "listMessage");
        request.setAttribute("orderListPage", true);
        request.setAttribute("listQuery", query);
        request.setAttribute("listFrom", from);
        request.setAttribute("listTo", to);
        request.setAttribute("listPeriod", period);
        try {
            request.setAttribute("orderRows", orderListService.list(customerId, query, period, from, to));
        } catch (IllegalArgumentException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            request.setAttribute("listError", e.getMessage());
        }
        request.getRequestDispatcher("/WEB-INF/views/customer/order-list.jsp").forward(request, response);
    }

    private void showOrder(HttpServletRequest request, HttpServletResponse response, long customerId,
                           boolean justCreated) throws ServletException, IOException {
        Long id = FormUtil.positiveId(request.getParameter("id"));
        if (id == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        ServiceOrder order = orderDAO.findByIdWithDetails(id);
        if (order == null || !order.belongsToCustomer(customerId)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        BigDecimal laborCost = order.calculateLaborCost();
        request.setAttribute("orderCode", CustomerOrderListService.formatOrderCode(id));
        request.setAttribute("appointment", order.getAppointmentTime().format(TIME));
        request.setAttribute("laborCost", laborCost);
        if (justCreated) {
            request.setAttribute("createdOrder", order);
            request.getRequestDispatcher("/WEB-INF/views/customer/order-created.jsp").forward(request, response);
            return;
        }

        Quotation quotation = new QuotationDAO().findByOrderId(id);
        Invoice invoice = new InvoiceDAO().findByOrderId(id);
        BigDecimal materialCost = quotation == null ? BigDecimal.ZERO : quotation.calculateTotalMaterialCost();
        OrderProcessingStatus status = order.getProcessing() == null ? null : order.getProcessing().getProcessingStatus();
        request.setAttribute("order", order);
        request.setAttribute("bookingTime", order.getBookingTime().format(TIME));
        request.setAttribute("statusLabel", CustomerOrderListService.statusLabel(status));
        request.setAttribute("canCancel", status == OrderProcessingStatus.PENDING_ACCEPTANCE
                || status == OrderProcessingStatus.ACCEPTED);
        request.setAttribute("quotation", quotation);
        request.setAttribute("materialCost", materialCost);
        request.setAttribute("totalAmount", laborCost.add(materialCost));
        request.setAttribute("invoice", invoice);
        if (invoice != null) {
            request.setAttribute("codWaiting", new PaymentService().isCodWaiting(invoice.getInvoiceId()));
        }
        FormUtil.showMessages(request, "detailMessage");
        request.getRequestDispatcher("/WEB-INF/views/customer/order-detail.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        String action = request.getParameter("action");
        if ("cancel".equals(action)) {
            handleCancel(request, response);
            return;
        }
        String error;
        int status;
        Account account = (Account) request.getAttribute("account");
        HttpSession session = request.getSession();
        if (!"create".equals(action)) {
            status = HttpServletResponse.SC_NOT_FOUND;
            error = "Thao tác đặt đơn không hợp lệ.";
        } else {
            BookingRequest booking = new BookingRequest(request.getParameterValues("serviceId"),
                    request.getParameterValues("quantity"), request.getParameterValues("reviewedPrice"),
                    request.getParameter("locationSource"), request.getParameter("address"),
                    request.getParameter("latitude"), request.getParameter("longitude"),
                    request.getParameter("bookingType"), request.getParameter("appointmentDate"),
                    request.getParameter("appointmentTime"));
            try {
                long orderId = bookingService.submit(account.getUser().getUserId(),
                        (BookingForm) session.getAttribute(BOOKING_FORM), request.getParameter("bookingToken"), booking);
                response.setStatus(HttpServletResponse.SC_CREATED);
                response.setHeader("Location", response.encodeRedirectURL(request.getContextPath()
                        + "/customer/orders?action=created&id=" + orderId));
                return;
            } catch (ExpiredForm e) {
                status = HttpServletResponse.SC_FORBIDDEN;
                error = e.getMessage();
            } catch (InvalidBooking e) {
                status = HttpServletResponse.SC_BAD_REQUEST;
                error = e.getMessage();
            } catch (RuntimeException e) {
                log("Không thể lưu đơn sửa chữa", e);
                status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
                error = "Chưa thể đặt đơn. Vui lòng thử lại.";
            }
        }
        response.setStatus(status);
        response.setContentType("text/plain; charset=UTF-8");
        response.getWriter().write(error);
    }

    private void handleCancel(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Account account = (Account) request.getAttribute("account");
        HttpSession session = request.getSession();
        Long orderId = FormUtil.positiveId(request.getParameter("orderId"));
        if (orderId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        ServiceOrder order = orderDAO.findByIdWithDetails(orderId);
        if (order == null || !order.belongsToCustomer(account.getUser().getUserId())) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        boolean cancelled = new ServiceOrderProcessingDAO().cancelByCustomer(orderId);
        if (cancelled) DispatchService.removeQueue(orderId);
        session.setAttribute("detailMessage", cancelled
                ? "Đã hủy đơn thành công."
                : "Không thể hủy đơn vì thợ đã xuất phát hoặc đơn đã kết thúc.");
        response.sendRedirect(request.getContextPath() + "/customer/orders?action=detail&id=" + orderId);
    }
}
