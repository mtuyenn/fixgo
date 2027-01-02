package com.fixgo.model.dto;

import com.fixgo.model.entity.billing.Invoice;
import com.fixgo.model.entity.order.Quotation;
import com.fixgo.model.entity.order.ServiceOrder;

import java.math.BigDecimal;
import java.util.List;

public record CustomerOrderDetailDTO(
    long orderId,
    String orderCode,
    String address,
    String bookingTime,
    String appointment,
    String statusLabel,
    boolean pendingAcceptance,
    boolean canCancel,
    String technicianName,
    String technicianPhone,
    List<ServiceLine> services,
    BigDecimal laborCost,
    ServiceOrder order,
    Quotation quotation,
    Invoice invoice,
    BigDecimal materialCost,
    BigDecimal totalAmount,
    boolean codWaiting
) {
    public record ServiceLine(String serviceName, int quantity, BigDecimal unitPrice) {}
}
