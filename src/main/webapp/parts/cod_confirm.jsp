<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%-- mảnh ghép trạng thái hóa đơn và nút xác nhận thu tiền mặt cho thợ, nhúng vào my_orders.jsp --%>
<fmt:setLocale value="vi_VN"/>

<c:if test="${not empty invoice}">
    <c:set var="isPaid" value="${not empty invoice.payment}"/>

    <section class="invoice_card">
        <div class="card_head">
            <div>
                <h2>Hóa đơn #${invoice.invoiceId}</h2>
                <p class="sub_text">Đơn #${invoice.serviceOrder.serviceOrderId}</p>
            </div>
            <c:choose>
                <c:when test="${isPaid}">
                    <span class="badge badge_green">Đã thanh toán</span>
                </c:when>
                <c:when test="${codWaiting}">
                    <span class="badge badge_amber">Khách trả tiền mặt</span>
                </c:when>
                <c:otherwise>
                    <span class="badge badge_amber">Chờ khách thanh toán</span>
                </c:otherwise>
            </c:choose>
        </div>

        <ul class="summary_list">
            <c:if test="${codWaiting and not empty invoice.serviceOrder.customer}">
                <li>
                    <span class="label">Khách hàng</span>
                    <b><c:out value="${invoice.serviceOrder.customer.fullName}"/></b>
                </li>
            </c:if>
            <c:if test="${isPaid}">
                <li>
                    <span class="label">Phương thức</span>
                    <b>${invoice.payment.paymentMethod == 'COD' ? 'Tiền mặt (COD)' : 'VNPay'}</b>
                </li>
                <li>
                    <span class="label">Mã giao dịch</span>
                    <span><c:out value="${invoice.payment.transactionId}"/></span>
                </li>
            </c:if>
            <c:if test="${not isPaid}">
                <li>
                    <span class="label">Tiền công dịch vụ</span>
                    <span><fmt:formatNumber value="${invoice.laborCost}" pattern="#,##0"/> đ</span>
                </li>
                <li>
                    <span class="label">Tiền vật tư</span>
                    <span><fmt:formatNumber value="${invoice.materialCost}" pattern="#,##0"/> đ</span>
                </li>
            </c:if>
            <li class="total">
                <span>${codWaiting ? 'Số tiền cần thu' : 'Tổng hóa đơn'}</span>
                <b class="${isPaid ? 'text_green' : 'price'}">
                    <fmt:formatNumber value="${invoice.totalAmount}" pattern="#,##0"/> đ
                </b>
            </li>
        </ul>

        <c:if test="${not isPaid and codWaiting}">
            <form action="<c:url value='/technician/payment'/>" method="post">
                <input type="hidden" name="invoiceId" value="${invoice.invoiceId}">
                <button type="submit" class="btn btn_blue btn_full">
                    Xác nhận đã thu tiền mặt
                </button>
            </form>
        </c:if>
    </section>
</c:if>
