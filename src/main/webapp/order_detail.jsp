<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
    <%@ taglib prefix="c" uri="jakarta.tags.core" %>
        <%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
            <c:if test="${empty orderDetail}">
                <c:redirect url="/customer/orders?action=list" />
            </c:if>
            <fmt:setLocale value="vi_VN" />
            <!DOCTYPE html>
            <html lang="vi">

            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>Chi tiết đơn
                    <c:out value="${orderDetail.orderCode()}" /> - HomeFix
                </title>
                <link rel="stylesheet"
                    href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
                <link rel="stylesheet" href="<c:url value='/css/main.css'/>">
                <link rel="stylesheet" href="<c:url value='/css/order-detail.css'/>">
                <link rel="stylesheet" href="<c:url value='/css/quotation.css'/>">
            </head>

            <body>
                <jsp:include page="/includes/customer-header.jsp" />
                <main class="order-detail">
                    <div class="order-detail__top">
                        <a class="order-detail__back" href="<c:url value='/customer/orders?action=list'/>">← Quay lại
                            đơn của tôi</a>
                        <div class="order-detail__heading">
                            <div>
                                <h1>Đơn
                                    <c:out value="${orderDetail.orderCode()}" />
                                </h1>
                                <p class="order-detail__sub">Đặt lúc
                                    <c:out value="${orderDetail.bookingTime()}" />
                                </p>
                            </div>
                            <span class="order-detail__status">
                                <c:out value="${orderDetail.statusLabel()}" />
                            </span>
                        </div>
                    </div>

                    <c:if test="${not empty detailMessage}">
                        <p class="order-detail__notice" role="status">
                            <c:out value="${detailMessage}" />
                        </p>
                    </c:if>

                    <section class="order-detail__card">
                        <h2>Thông tin đơn sửa chữa</h2>
                        <dl class="order-detail__meta">
                            <div>
                                <dt>Địa chỉ</dt>
                                <dd>
                                    <c:out value="${orderDetail.address()}" />
                                </dd>
                            </div>
                            <div>
                                <dt>Lịch hẹn</dt>
                                <dd>
                                    <c:out value="${orderDetail.appointment()}" />
                                </dd>
                            </div>
                            <c:if test="${not empty orderDetail.technicianName()}">
                                <div>
                                    <dt>Kỹ thuật viên</dt>
                                    <dd>
                                        <c:out value="${orderDetail.technicianName()}" />
                                        <c:if test="${not empty  orderDetail.technicianPhone()}">
                                            · <a href="tel:${orderDetail.technicianPhone()}">
                                                <c:out value="${ orderDetail.technicianPhone()}" />
                                            </a>
                                        </c:if>
                                    </dd>
                                </div>
                            </c:if>
                        </dl>

                        <div class="table_wrap">
                            <table class="data_table">
                                <thead>
                                    <tr>
                                        <th>Dịch vụ</th>
                                        <th class="col_mid">Số lượng</th>
                                        <th class="col_num">Đơn giá công</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <c:forEach var="item" items="${orderDetail.services()}">
                                        <tr>
                                            <td>
                                                <c:out value="${item.serviceName()}" />
                                            </td>
                                            <td class="col_mid">${item.quantity()}</td>
                                            <td class="col_num">
                                                <fmt:formatNumber value="${item.unitPrice()}" pattern="#,##0" /> đ
                                            </td>
                                        </tr>
                                    </c:forEach>
                                </tbody>
                            </table>
                        </div>

                        <div class="order-detail__footer">
                            <div>
                                <span class="sub_text">Tiền công dịch vụ:</span>
                                <strong class="price">
                                    <fmt:formatNumber value="${orderDetail.laborCost()}" pattern="#,##0" /> đ
                                </strong>
                            </div>
                            <c:if test="${orderDetail.canCancel()}">
                                <form action="<c:url value='/customer/orders'/>" method="post"
                                    onsubmit="return confirm('Bạn chắc chắn muốn hủy đơn này?');">
                                    <input type="hidden" name="action" value="cancel">
                                    <input type="hidden" name="orderId" value="${orderDetail.orderId()}">
                                    <button type="submit" class="button order-detail__cancel">Hủy đơn</button>
                                </form>
                            </c:if>
                        </div>
                    </section>

                    <c:if test="${not empty quotation}">
                        <section class="order-detail__section">
                            <jsp:include page="/parts/quotation_view.jsp" />
                        </section>
                    </c:if>

                    <c:if test="${not empty invoice}">
                        <section class="order-detail__section">
                            <jsp:include page="/parts/invoice.jsp" />
                        </section>
                    </c:if>
                </main>
                <c:if test="${orderDetail.pendingAcceptance()}">
                    <script>
                        (function connectOrderStatusWs() {
                            var protocol = window.location.protocol === "https:" ? "wss://" : "ws://";
                            var wsUrl = protocol + window.location.host
                                + "${pageContext.request.contextPath}/ws/orders/${orderDetail.orderId()}";
                            var ws = new WebSocket(wsUrl);

                            ws.onmessage = function (event) {
                                if (event.data === "ORDER_UPDATED") {
                                    window.location.reload();
                                }
                            };

                            ws.onclose = function (event) {
                                // Chỉ thử lại khi mất kết nối, không thử lại nếu mã đơn hoặc quyền xem bị từ chối.
                                if (event.code !== 1000 && event.code !== 1003 && event.code !== 1008) {
                                    setTimeout(connectOrderStatusWs, 3000);
                                }
                            };
                        })();
                    </script>
                </c:if>
            </body>

            </html>