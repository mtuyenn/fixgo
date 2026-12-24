package com.fixgo.service;

import com.fixgo.model.dao.QuotationDAO;
import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.entity.order.Material;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderProcessing;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.model.enumeration.QuotationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// nghiệp vụ báo giá vật tư tại nhà (thợ trao đổi trực tiếp với khách và chốt quyết định một lần)
public class QuotationService {

    private final QuotationDAO quotationDAO = new QuotationDAO();
    private final ServiceOrderDAO serviceOrderDAO = new ServiceOrderDAO();

    public record MaterialInput(String name, String unit, BigDecimal unitPrice, int quantity) {
    }

    // khách đồng ý báo giá -> thợ bấm Duyệt & Sửa, chốt báo giá APPROVED và chuyển đơn sang IN_PROGRESS
    public Quotation approveQuotation(Long orderId, Long technicianId,
                                      String description, List<MaterialInput> materials) {
        findOrderProcessing(orderId, technicianId);
        return saveQuotation(orderId, description, materials,
                QuotationStatus.APPROVED, OrderProcessingStatus.IN_PROGRESS);
    }

    // khách không đồng ý báo giá -> thợ bấm Từ chối, chốt báo giá REJECTED và chuyển đơn sang CANCELLED
    public Quotation rejectQuotation(Long orderId, Long technicianId, String description) {
        findOrderProcessing(orderId, technicianId);
        return saveQuotation(orderId, description, List.of(),
                QuotationStatus.REJECTED, OrderProcessingStatus.CANCELLED);
    }

    public Quotation findByOrderId(Long orderId) {
        return quotationDAO.findByOrderId(orderId);
    }

    // kiểm tra đơn tồn tại, đúng thợ phụ trách, đang ở bước khảo sát (ON_THE_WAY) và chưa chốt báo giá
    private ServiceOrderProcessing findOrderProcessing(Long orderId, Long technicianId) {
        ServiceOrder order = serviceOrderDAO.findByIdWithDetails(orderId);
        if (order == null || order.getProcessing() == null) {
            throw new IllegalArgumentException("Không tìm thấy đơn dịch vụ #" + orderId);
        }
        ServiceOrderProcessing processing = order.getProcessing();
        if (processing.getTechnician() == null
                || !processing.getTechnician().getUserId().equals(technicianId)) {
            throw new IllegalStateException("Thợ không phụ trách đơn dịch vụ này");
        }
        if (processing.getProcessingStatus() != OrderProcessingStatus.ON_THE_WAY) {
            throw new IllegalStateException("Chỉ được chốt báo giá khi đơn đang ở bước khảo sát tại nhà");
        }
        Quotation existing = processing.getQuotation();
        if (existing != null && existing.getStatus() != QuotationStatus.PENDING_APPROVAL) {
            throw new IllegalStateException("Báo giá của đơn này đã được chốt, không thể thay đổi");
        }
        return processing;
    }

    // dựng đối tượng Quotation kèm danh sách vật tư hợp lệ rồi lưu qua QuotationDAO
    private Quotation saveQuotation(Long orderId, String description, List<MaterialInput> materials,
                                    QuotationStatus quotationStatus, OrderProcessingStatus nextOrderStatus) {
        Quotation quotation = new Quotation(description, LocalDateTime.now());
        quotation.setStatus(quotationStatus);

        if (materials != null) {
            for (MaterialInput item : materials) {
                if (item.name() != null && !item.name().isBlank()
                        && item.quantity() > 0
                        && item.unitPrice() != null && item.unitPrice().signum() > 0) {
                    String unit = (item.unit() != null && !item.unit().isBlank())
                            ? item.unit().trim()
                            : "cái";
                    new Material(quotation, item.name().trim(), unit, item.unitPrice(), item.quantity());
                }
            }
        }
        return quotationDAO.saveForOrder(orderId, quotation, nextOrderStatus);
    }
}
