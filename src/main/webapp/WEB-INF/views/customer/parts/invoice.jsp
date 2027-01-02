<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%-- mảnh ghép hóa đơn và thanh toán (VNPay / COD) cho khách hàng, nhúng vào order-detail.jsp --%>
<fmt:setLocale value="vi_VN"/>

<c:if test="${empty invoice}">
    <section class="invoice_card">
        <h3>Hóa đơn thanh toán</h3>
        <p class="sub_text">Chưa có hóa đơn.</p>
    </section>
</c:if>

<c:if test="${not empty invoice}">
    <c:set var="isInvoicePaid" value="${not empty invoice.payment}"/>

    <div class="invoice_grid">
        <%@ include file="/WEB-INF/views/common/invoice-card.jspf" %>

        <aside class="invoice_card">
            <c:choose>
                <c:when test="${isInvoicePaid}">
                    <h3>Thông tin giao dịch</h3>
                    <ul class="summary_list">
                        <li>
                            <span class="label">Phương thức</span>
                            <b>${invoice.payment.paymentMethod == 'COD' ? 'Tiền mặt (COD)' : 'VNPay'}</b>
                        </li>
                        <li>
                            <span class="label">Mã giao dịch</span>
                            <span><c:out value="${invoice.payment.transactionId}"/></span>
                        </li>
                        <li>
                            <span class="label">Trạng thái</span>
                            <span class="text_green">Hoàn tất</span>
                        </li>
                    </ul>
                </c:when>

                <c:when test="${codWaiting}">
                    <h3>Thanh toán tiền mặt</h3>
                    <div class="wait_box">
                        <span class="spinner" aria-hidden="true"></span>
                        <div>
                            <b>Chờ xác nhận thu tiền</b>
                            <p class="sub_text">Phương thức: Tiền mặt (COD)</p>
                        </div>
                    </div>

                    <form action="<c:url value='/payment'/>" method="post">
                        <input type="hidden" name="invoiceId" value="${invoice.invoiceId}">
                        <input type="hidden" name="method" value="cancel_cod">
                        <button type="submit" class="btn btn_outline btn_full">
                            Đổi phương thức thanh toán
                        </button>
                    </form>

                    <script>
                        setTimeout(function () {
                            window.location.reload();
                        }, 5000);
                    </script>
                </c:when>

                <c:otherwise>
                    <h3>Phương thức thanh toán</h3>
                    <form action="<c:url value='/payment'/>" method="post" class="pay_form">
                        <input type="hidden" name="invoiceId" value="${invoice.invoiceId}">

                        <div class="method_list">
                            <label class="method_item">
                                <input type="radio" name="method" value="vnpay" checked>
                                <span class="method_tag">VNPAY</span>
                                <div>
                                    <b>Cổng VNPay</b>
                                    <p class="sub_text">QR Pay, thẻ ATM nội địa, thẻ quốc tế</p>
                                </div>
                            </label>

                            <label class="method_item">
                                <input type="radio" name="method" value="cod">
                                <span class="method_tag method_tag_cod">COD</span>
                                <div>
                                    <b>Tiền mặt (COD)</b>
                                    <p class="sub_text">Thanh toán trực tiếp cho kỹ thuật viên</p>
                                </div>
                            </label>
                        </div>

                        <ul class="summary_list">
                            <li class="total">
                                <span>Tổng thanh toán</span>
                                <b class="price">
                                    <fmt:formatNumber value="${invoice.totalAmount}" pattern="#,##0"/> đ
                                </b>
                            </li>
                        </ul>

                        <button type="submit" class="btn btn_blue btn_full">
                            Xác nhận thanh toán
                        </button>
                    </form>
                </c:otherwise>
            </c:choose>
        </aside>
    </div>
</c:if>
