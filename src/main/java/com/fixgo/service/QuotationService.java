package com.fixgo.service;

import com.fixgo.model.dao.QuotationDAO;
import com.fixgo.model.entity.order.Material;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.model.enumeration.QuotationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// nghiệp vụ báo giá vật tư tại nhà (thợ trao đổi trực tiếp với khách và chốt quyết định một lần)
public class QuotationService {

    private final QuotationDAO quotationDAO = new QuotationDAO();

    public record MaterialInput(String name, String unit, BigDecimal unitPrice, int quantity) {
    }

    // khách đồng ý báo giá -> thợ bấm Duyệt & Sửa, chốt báo giá APPROVED và chuyển đơn sang IN_PROGRESS
    public Quotation approveQuotation(Long orderId, Long technicianId,
                                      String description, List<MaterialInput> materials) {
        return saveQuotation(orderId, technicianId, description, materials,
                QuotationStatus.APPROVED, OrderProcessingStatus.IN_PROGRESS);
    }

    // khách không đồng ý báo giá -> thợ bấm Từ chối, chốt báo giá REJECTED và chuyển đơn sang CANCELLED
    public Quotation rejectQuotation(Long orderId, Long technicianId, String description) {
        return saveQuotation(orderId, technicianId, description, List.of(),
                QuotationStatus.REJECTED, OrderProcessingStatus.CANCELLED);
    }

    // QuotationDAO kiểm tra thợ và trạng thái khi đã khóa đơn trong giao dịch.
    // dựng đối tượng Quotation kèm danh sách vật tư hợp lệ rồi lưu qua QuotationDAO
    private Quotation saveQuotation(Long orderId, Long technicianId, String description,
                                    List<MaterialInput> materials,
                                    QuotationStatus quotationStatus, OrderProcessingStatus nextOrderStatus) {
        String cleanDesc = (description != null && !description.isBlank()) ? description.trim() : null;
        if (cleanDesc != null && cleanDesc.length() > 1000) {
            throw new IllegalArgumentException("Mô tả khảo sát tối đa 1000 ký tự.");
        }

        Quotation quotation = new Quotation(cleanDesc, LocalDateTime.now());
        quotation.setStatus(quotationStatus);

        if (materials != null) {
            for (MaterialInput item : materials) {
                if (item.name() == null || item.name().isBlank()) {
                    continue;
                }
                if (item.quantity() <= 0 || item.unitPrice() == null || item.unitPrice().signum() <= 0) {
                    throw new IllegalArgumentException("Đơn giá và số lượng vật tư phải lớn hơn 0.");
                }
                String cleanName = item.name().trim();
                String cleanUnit = (item.unit() != null && !item.unit().isBlank())
                        ? item.unit().trim()
                        : "cái";
                if (cleanName.length() > 255 || cleanUnit.length() > 255) {
                    throw new IllegalArgumentException("Tên vật tư và đơn vị tối đa 255 ký tự.");
                }
                new Material(quotation, cleanName, cleanUnit, item.unitPrice(), item.quantity());
            }
        }
        return quotationDAO.saveForOrder(orderId, technicianId, quotation, nextOrderStatus);
    }
}
