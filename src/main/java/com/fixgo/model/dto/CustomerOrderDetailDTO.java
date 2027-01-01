package com.fixgo.model.dto;


import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.fixgo.model.entity.identity.Technician;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.entity.order.ServiceOrderDetail;
import com.fixgo.model.enumeration.OrderProcessingStatus;
import com.fixgo.service.CustomerOrderListService;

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
    BigDecimal laborCost
) {
    public record ServiceLine(String serviceName, int quantity, BigDecimal unitPrice){}

    public static CustomerOrderDetailDTO from(ServiceOrder order, DateTimeFormatter timeFormatter) {
        OrderProcessingStatus status = order.getProcessing() == null ? null
                                        : order.getProcessing().getProcessingStatus();

        Technician tech = order.getProcessing() == null ? null
                                        : order.getProcessing().getTechnician();

        List<ServiceOrderDetail> details =
                new ArrayList<>(order.getServiceDetails());
        details.sort(
                Comparator.comparing(
                        ServiceOrderDetail::getDetailId
                )
        );

        List<ServiceLine> lines = new ArrayList<>();
        for (ServiceOrderDetail detail : details) {
            ServiceLine line = new ServiceLine(
                    detail.getService().getServiceName(),
                    detail.getQuantity(),
                    detail.getUnitPriceAtBooking()
            );

            lines.add(line);
        }

        return new CustomerOrderDetailDTO(
                order.getServiceOrderId(),
                CustomerOrderListService.formatOrderCode(order.getServiceOrderId()),
                order.getServiceLocation().getAddress(),
                order.getBookingTime().format(timeFormatter),
                order.getAppointmentTime().format(timeFormatter),
                CustomerOrderListService.statusLabel(status),
                status == OrderProcessingStatus.PENDING_ACCEPTANCE,
                status == OrderProcessingStatus.PENDING_ACCEPTANCE || status == OrderProcessingStatus.ACCEPTED,
                tech == null ? null : tech.getFullName(),
                tech == null ? null : tech.getPhoneNumber(),
                lines,
                order.calculateLaborCost()
        );
    }
}
