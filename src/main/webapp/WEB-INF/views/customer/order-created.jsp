<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:if test="${empty createdOrder}">
    <c:redirect url="/services" />
</c:if>
<fmt:setLocale value="vi_VN" />
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Đặt đơn thành công - HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="<c:url value='/assets/css/main.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/order-form.css'/>">
</head>
<body>
<jsp:include page="/WEB-INF/views/common/customer-header.jsp" />
<main class="booking-created order-form">
    <h1>Đặt đơn thành công</h1>
    <p>Mã đơn <strong><c:out value="${orderCode}" /></strong></p>
    <c:if test="${createdOrder.processing.processingStatus eq 'PENDING_ACCEPTANCE'}">
        <p>Đơn đã được gửi để tìm kỹ thuật viên.</p>
    </c:if>
    <dl class="booking-review__details">
        <div>
            <dt>Địa chỉ</dt>
            <dd><c:out value="${createdOrder.serviceLocation.address}" /></dd>
        </div>
        <div>
            <dt>Lịch hẹn</dt>
            <dd><c:out value="${appointment}" /></dd>
        </div>
    </dl>
    <div class="order-form__total">
        <span>Tiền công đã chốt</span>
        <strong><fmt:formatNumber value="${laborCost}" maxFractionDigits="2" /> đ</strong>
    </div>
    <div class="order-form__actions booking-created__actions">
        <a href="<c:url value='/customer/orders?action=list'/>" class="button blue">Về đơn của tôi</a>
        <a href="<c:url value='/services'/>" class="button light">Về danh mục dịch vụ</a>
    </div>
</main>
</body>
</html>
