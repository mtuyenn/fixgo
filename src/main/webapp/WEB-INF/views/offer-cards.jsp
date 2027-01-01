<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="vi_VN"/>
<c:url var="offersUrl" value="/technician/orders"/>
<div class="offer-list" aria-label="Danh sách đơn mời">
    <c:forEach var="offer" items="${offers}" varStatus="row">
        <c:set var="order" value="${offer.order()}"/>
        <button type="button" class="offer-summary<c:if test="${row.first}"> selected</c:if>"
                value="${order.serviceOrderId}" aria-pressed="${row.first}">
            <strong><c:out value="${order.serviceDetails[0].service.serviceName}"/></strong>
            <c:if test="${not empty offer.area()}">
                <small><c:out value="${offer.area()}"/></small>
            </c:if>
            <span>
                <small>
                    <c:choose>
                        <c:when test="${order.bookingType == 'INSTANT_BOOKING'}">Đặt ngay · </c:when>
                        <c:when test="${not empty order.appointmentTime}">Hẹn ${order.appointmentTime.format(formatter)} · </c:when>
                    </c:choose>
                    ${offer.repairMinutes} phút
                </small>
                <strong><fmt:formatNumber value="${offer.laborCost()}" maxFractionDigits="0"/> đ</strong>
            </span>
        </button>
    </c:forEach>
</div>
<div class="offer-details">
    <c:forEach var="offer" items="${offers}" varStatus="row">
        <c:set var="order" value="${offer.order()}"/>
        <article class="offer-card<c:if test="${row.first}"> selected</c:if>" data-id="${order.serviceOrderId}"
                 data-remaining-ms="${offer.remainingMillis()}">
            <div class="offer-card-heading">
                <ul class="offer-services" aria-label="Dịch vụ">
                    <c:forEach var="detail" items="${order.serviceDetails}">
                        <li>
                            <strong><c:out value="${detail.service.serviceName}"/></strong>
                            <small>Số lượng ${detail.quantity}</small>
                        </li>
                    </c:forEach>
                </ul>
                <span class="offer-countdown">Còn ${offer.remainingSeconds()} giây</span>
            </div>

            <dl class="offer-facts">
                <div>
                    <img src="<c:url value='/images/icons/pin.svg'/>" alt="">
                    <dt>Khu vực</dt>
                    <dd>
                        <c:choose>
                            <c:when test="${not empty offer.area()}"><c:out value="${offer.area()}"/></c:when>
                            <c:otherwise>Chưa rõ khu vực</c:otherwise>
                        </c:choose>
                    </dd>
                </div>
                <div>
                    <dt>Khách hàng</dt>
                    <dd><c:out value="${order.customer.fullName}"/></dd>
                </div>
                <div>
                    <img src="<c:url value='/images/icons/clock.svg'/>" alt="">
                    <dt>Thời lượng dự kiến</dt>
                    <dd>${offer.repairMinutes} phút</dd>
                </div>
                <div>
                    <dt>Loại lịch</dt>
                    <dd>
                        <c:choose>
                            <c:when test="${order.bookingType == 'INSTANT_BOOKING'}">Đặt ngay</c:when>
                            <c:when test="${not empty order.appointmentTime}">Hẹn ${order.appointmentTime.format(formatter)}</c:when>
                            <c:otherwise>Chưa có giờ hẹn</c:otherwise>
                        </c:choose>
                    </dd>
                </div>
            </dl>

            <c:if test="${not empty order.description}">
                <div class="offer-note">
                    <small>Ghi chú của khách</small>
                    <p><c:out value="${order.description}"/></p>
                </div>
            </c:if>

            <div class="offer-footer">
                <p class="offer-price">
                    <small>Tiền công</small>
                    <strong><fmt:formatNumber value="${offer.laborCost()}" maxFractionDigits="0"/> đ</strong>
                </p>
                <form action="${offersUrl}" method="post">
                    <input type="hidden" name="action" value="accept">
                    <input type="hidden" name="orderId" value="${order.serviceOrderId}">
                    <button class="button blue" type="submit">Nhận đơn</button>
                </form>
            </div>
        </article>
    </c:forEach>
</div>
