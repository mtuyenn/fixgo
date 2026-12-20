<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="vi_VN"/>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <title>Đơn chờ nhận</title>
</head>
<body>
<h1>Đơn chờ nhận</h1>

<c:if test="${not empty message}">
    <p><c:out value="${message}"/></p>
</c:if>

<c:if test="${empty offers}">
    <p>Hiện chưa có đơn nào mời bạn.</p>
</c:if>

<c:if test="${not empty offers}">
    <table border="1">
        <tr>
            <th>Mã đơn</th>
            <th>Dịch vụ</th>
            <th>Địa chỉ</th>
            <th>Giờ hẹn</th>
            <th>Mô tả</th>
            <th>Tiền công</th>
            <th></th>
        </tr>
        <c:forEach var="order" items="${offers}">
            <c:set var="laborCost" value="0"/>
            <tr>
                <td>${order.serviceOrderId}</td>
                <td>
                    <c:forEach var="detail" items="${order.serviceDetails}">
                        <c:out value="${detail.service.serviceName}"/> x ${detail.quantity}<br>
                        <c:set var="laborCost" value="${laborCost + detail.quantity * detail.unitPriceAtBooking}"/>
                    </c:forEach>
                </td>
                <td><c:out value="${order.serviceLocation.address}"/></td>
                <td>${order.appointmentTime.format(formatter)}</td>
                <td><c:out value="${order.description}"/></td>
                <td><fmt:formatNumber value="${laborCost}" maxFractionDigits="0"/> đ</td>
                <td>
                    <form action="${pageContext.request.contextPath}/technician/orders" method="post">
                        <input type="hidden" name="action" value="accept">
                        <input type="hidden" name="orderId" value="${order.serviceOrderId}">
                        <button type="submit">Nhận</button>
                    </form>
                </td>
            </tr>
        </c:forEach>
    </table>
</c:if>

<script>
    // tải lại danh sách sau 5 giây
    setTimeout(function () {
        window.location.reload();
    }, 5000);
</script>
</body>
</html>
