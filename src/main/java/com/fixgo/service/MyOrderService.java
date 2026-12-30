package com.fixgo.service;

import com.fixgo.model.dao.InvoiceDAO;
import com.fixgo.model.dao.QuotationDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.dao.ServiceOrderProcessingDAO;
import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.model.enumeration.QuotationStatus;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// xử lý nghiệp vụ trang Đơn của tôi cho kỹ thuật viên (UC13: Bắt đầu đi, Hoàn thành & lập hóa đơn)
public class MyOrderService {

    private static final BigDecimal COMMISSION_RATE = new BigDecimal("0.15");

    private final ServiceOrderDAO orderDAO = new ServiceOrderDAO();
    private final ServiceOrderProcessingDAO processingDAO = new ServiceOrderProcessingDAO();
    private final QuotationDAO quotationDAO = new QuotationDAO();
    private final InvoiceDAO invoiceDAO = new InvoiceDAO();

    // lấy danh sách đơn thợ phụ trách, ưu tiên đơn đang thực hiện lên đầu danh sách
    public List<ServiceOrder> getTechnicianOrders(Long technicianId) {
        List<ServiceOrder> allOrders = orderDAO.findByTechnicianId(technicianId);
        List<ServiceOrder> activeOrders = new ArrayList<>();
        List<ServiceOrder> finishedOrders = new ArrayList<>();

        for (ServiceOrder order : allOrders) {
            OrderProcessingStatus status = order.getProcessing().getProcessingStatus();
            if (status == OrderProcessingStatus.IN_PROGRESS
                    || status == OrderProcessingStatus.ON_THE_WAY
                    || status == OrderProcessingStatus.ACCEPTED) {
                activeOrders.add(order);
            } else {
                finishedOrders.add(order);
            }
        }

        List<ServiceOrder> sorted = new ArrayList<>(activeOrders.size() + finishedOrders.size());
        sorted.addAll(activeOrders);
        sorted.addAll(finishedOrders);
        return sorted;
    }

    // lấy chi tiết đơn kèm dịch vụ; trả về null nếu đơn không tồn tại hoặc không thuộc thợ này
    public ServiceOrder getOwnedOrderWithDetails(Long orderId, Long technicianId) {
        if (orderId == null || technicianId == null) {
            return null;
        }
        ServiceOrder order = orderDAO.findByIdWithDetails(orderId);
        if (order == null || order.getProcessing() == null || order.getProcessing().getTechnician() == null) {
            return null;
        }
        if (!order.getProcessing().getTechnician().getUserId().equals(technicianId)) {
            return null;
        }
        return order;
    }

    public Quotation getQuotationByOrderId(Long orderId) {
        return quotationDAO.findByOrderId(orderId);
    }

    public Invoice getInvoiceByOrderId(Long orderId) {
        return invoiceDAO.findByOrderId(orderId);
    }

    // ghép tóm tắt danh sách dịch vụ của đơn (ví dụ "Vệ sinh máy lạnh x2, Nạp gas x1")
    public String buildServiceSummary(ServiceOrder order) {
        if (order == null || order.getServiceDetails() == null || order.getServiceDetails().isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < order.getServiceDetails().size(); i++) {
            ServiceOrderDetail detail = order.getServiceDetails().get(i);
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(detail.getService().getServiceName())
              .append(" x")
              .append(detail.getQuantity());
        }
        return sb.toString();
    }

    // định dạng khoảng cách giữa vị trí của thợ và nhà khách (ví dụ "2,1 km")
    public String formatDistanceKm(Location techLocation, Location customerLocation) {
        if (techLocation == null || customerLocation == null
                || techLocation.getLatitude() == null || techLocation.getLongitude() == null
                || customerLocation.getLatitude() == null || customerLocation.getLongitude() == null) {
            return null;
        }
        double km = techLocation.distanceTo(customerLocation);
        return String.format(Locale.forLanguageTag("vi-VN"), "%.1f km", km);
    }

    // phí hoa hồng nền tảng 15% chỉ tính trên tiền công dịch vụ (BR09)
    public BigDecimal calculateCommissionFee(BigDecimal laborCost) {
        if (laborCost == null || laborCost.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        return laborCost.multiply(COMMISSION_RATE).setScale(0, RoundingMode.HALF_UP);
    }

    // số tiền thực nhận của thợ = tổng hóa đơn - 15% tiền công
    public BigDecimal calculateNetEarning(BigDecimal totalAmount, BigDecimal commissionFee) {
        if (totalAmount == null) {
            return BigDecimal.ZERO;
        }
        return totalAmount.subtract(commissionFee != null ? commissionFee : BigDecimal.ZERO);
    }

    // thao tác 1: Bắt đầu đi (ACCEPTED -> ON_THE_WAY), dùng UPDATE có điều kiện (BR12)
    public String startMoving(Long orderId, Long technicianId) {
        ServiceOrder order = getOwnedOrderWithDetails(orderId, technicianId);
        if (order == null) {
            return "Không tìm thấy đơn hàng hoặc bạn không phụ trách đơn này.";
        }

        boolean updated = processingDAO.updateStatusIfMatch(
                orderId,
                technicianId,
                OrderProcessingStatus.ACCEPTED,
                OrderProcessingStatus.ON_THE_WAY
        );

        if (!updated) {
            return "Không thể bắt đầu đi. Đơn có thể vừa bị hủy hoặc đã chuyển sang trạng thái khác.";
        }
        return null;
    }

    // thao tác 2: Hoàn thành (IN_PROGRESS -> COMPLETED), chỉ khi báo giá đã APPROVED (BR08, BR12)
    public String completeOrder(Long orderId, Long technicianId) {
        ServiceOrder order = getOwnedOrderWithDetails(orderId, technicianId);
        if (order == null) {
            return "Không tìm thấy đơn hàng hoặc bạn không phụ trách đơn này.";
        }

        ServiceOrderProcessing processing = order.getProcessing();
        if (processing.getProcessingStatus() != OrderProcessingStatus.IN_PROGRESS) {
            return "Chỉ có thể bấm Hoàn thành khi đơn đang ở trạng thái Đang sửa chữa.";
        }

        Quotation quotation = quotationDAO.findByOrderId(orderId);
        if (quotation == null || quotation.getStatus() != QuotationStatus.APPROVED) {
            return "Báo giá vật tư chưa được khách hàng duyệt nên chưa thể hoàn thành đơn.";
        }

        boolean updated = processingDAO.updateStatusIfMatch(
                orderId,
                technicianId,
                OrderProcessingStatus.IN_PROGRESS,
                OrderProcessingStatus.COMPLETED
        );

        if (!updated) {
            return "Không thể cập nhật hoàn thành. Trạng thái đơn đã thay đổi.";
        }

        createInvoiceForCompletedOrder(order, quotation);
        return null;
    }

    // gọi PaymentService.createInvoiceForOrder(orderId) của TV 1 khi có sẵn;
    // nếu PaymentService chưa merge vào dev thì tự lưu Invoice đúng công thức (tiền công + tiền vật tư)
    private void createInvoiceForCompletedOrder(ServiceOrder order, Quotation quotation) {
        Long orderId = order.getServiceOrderId();
        try {
            Class<?> paymentServiceClass = Class.forName("com.fixgo.service.PaymentService");
            Object paymentService = paymentServiceClass.getDeclaredConstructor().newInstance();
            Method method = paymentServiceClass.getMethod("createInvoiceForOrder", Long.class);
            method.invoke(paymentService, orderId);
            return;
        } catch (ClassNotFoundException ignored) {
            // PaymentService chưa merge vào dev -> dùng bước tạo Invoice qua InvoiceDAO bên dưới
        } catch (Exception e) {
            throw new RuntimeException("Lỗi khi lập hóa đơn cho đơn #" + orderId, e);
        }

        Invoice existing = invoiceDAO.findByOrderId(orderId);
        if (existing == null) {
            BigDecimal laborCost = order.calculateLaborCost();
            BigDecimal materialCost = (quotation != null)
                    ? quotation.calculateTotalMaterialCost()
                    : BigDecimal.ZERO;
            invoiceDAO.save(new Invoice(order, laborCost, materialCost));
        }
    }
}
