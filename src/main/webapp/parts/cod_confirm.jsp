<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%-- phần ghép trạng thái hóa đơn và nút xác nhận thu tiền mặt cho thợ (nhúng vào my_orders.jsp) --%>
<fmt:setLocale value="vi_VN"/>

<c:if test="${not empty invoice}">
    <c:set var="isInvoicePaid" value="${paid or not empty invoice.payment}"/>

    <%-- trường hợp 1: hóa đơn đã thanh toán xong --%>
    <c:if test="${isInvoicePaid}">
        <section class="invoice_card">
            <div class="card_head">
                <div>
                    <h2>Hóa đơn #${invoice.invoiceId}</h2>
                    <p class="sub_text">Đơn #${invoice.serviceOrder.serviceOrderId}</p>
                </div>
                <span class="badge badge_green">Đã thanh toán</span>
            </div>

            <ul class="summary_list">
                <li>
                    <span class="label">Phương thức</span>
                    <c:choose>
                        <c:when test="${not empty invoice.payment and invoice.payment.paymentMethod == 'COD'}">
                            <b>Tiền mặt (COD)</b>
                        </c:when>
                        <c:otherwise>
                            <b>VNPay</b>
                        </c:otherwise>
                    </c:choose>
                </li>
                <c:if test="${not empty invoice.payment}">
                    <li>
                        <span class="label">Mã giao dịch</span>
                        <span><c:out value="${invoice.payment.transactionId}"/></span>
                    </li>
                </c:if>
                <li class="total">
                    <span>Tổng hóa đơn</span>
                    <b class="text_green">
                        <fmt:formatNumber value="${invoice.totalAmount}" pattern="#,##0"/> đ
                    </b>
                </li>
            </ul>
        </section>
    </c:if>

    <%-- trường hợp 2: khách đã chọn trả tiền mặt, kỹ thuật viên bấm xác nhận đã thu đủ --%>
    <c:if test="${not isInvoicePaid and codWaiting}">
        <section class="invoice_card">
            <div class="card_head">
                <div>
                    <h2>Hóa đơn #${invoice.invoiceId}</h2>
                    <p class="sub_text">Đơn #${invoice.serviceOrder.serviceOrderId}</p>
                </div>
                <span class="badge badge_amber">Khách trả tiền mặt</span>
            </div>

            <div class="info_box">
                <ul class="summary_list">
                    <c:if test="${not empty invoice.serviceOrder.customer}">
                        <li>
                            <span class="label">Khách hàng</span>
                            <b><c:out value="${invoice.serviceOrder.customer.fullName}"/></b>
                        </li>
                    </c:if>
                    <li>
                        <span class="label">Tiền công dịch vụ</span>
                        <span><fmt:formatNumber value="${invoice.laborCost}" pattern="#,##0"/> đ</span>
                    </li>
                    <li>
                        <span class="label">Tiền vật tư</span>
                        <span><fmt:formatNumber value="${invoice.materialCost}" pattern="#,##0"/> đ</span>
                    </li>
                    <li class="total">
                        <span>Số tiền cần thu</span>
                        <b class="price">
                            <fmt:formatNumber value="${invoice.totalAmount}" pattern="#,##0"/> đ
                        </b>
                    </li>
                </ul>
            </div>

            <form action="<c:url value='/technician/payment'/>" method="post">
                <input type="hidden" name="invoiceId" value="${invoice.invoiceId}">
                <button type="submit" class="btn btn_blue btn_full">
                    Xác nhận đã thu tiền mặt
                </button>
            </form>
        </section>
    </c:if>

    <%-- trường hợp 3: đã lập hóa đơn, đang chờ khách thanh toán --%>
    <c:if test="${not isInvoicePaid and not codWaiting}">
        <section class="invoice_card">
            <div class="card_head">
                <div>
                    <h2>Hóa đơn #${invoice.invoiceId}</h2>
                    <p class="sub_text">Đơn #${invoice.serviceOrder.serviceOrderId}</p>
                </div>
                <span class="badge badge_amber">Chờ khách thanh toán</span>
            </div>

            <ul class="summary_list">
                <li>
                    <span class="label">Tiền công dịch vụ</span>
                    <span><fmt:formatNumber value="${invoice.laborCost}" pattern="#,##0"/> đ</span>
                </li>
                <li>
                    <span class="label">Tiền vật tư</span>
                    <span><fmt:formatNumber value="${invoice.materialCost}" pattern="#,##0"/> đ</span>
                </li>
                <li class="total">
                    <span>Tổng hóa đơn</span>
                    <b class="price">
                        <fmt:formatNumber value="${invoice.totalAmount}" pattern="#,##0"/> đ
                    </b>
                </li>
            </ul>
        </section>
    </c:if>
</c:if>
