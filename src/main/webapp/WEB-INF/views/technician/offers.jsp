<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="vi_VN"/>
<c:url var="offersUrl" value="/technician/offers"/>
<c:url var="socketUrl" value="/technician/offers/socket"/>
<c:url var="profileUrl" value="/profile"/>
<c:choose>
    <c:when test="${ready}">
        <c:set var="statusLabel" value="Đang sẵn sàng"/>
        <c:set var="availabilityButtonLabel" value="Tạm nghỉ"/>
        <c:set var="availabilityButtonStyle" value="outline"/>
        <c:set var="emptyTitle" value="Đang chờ đơn"/>
        <c:set var="emptyMessage" value="Đơn phù hợp sẽ được thông báo ngay cho bạn"/>
        <c:url var="emptyIconUrl" value="/assets/images/icons/bell.svg"/>
    </c:when>
    <c:otherwise>
        <c:set var="statusLabel" value="Đang nghỉ"/>
        <c:set var="availabilityButtonLabel" value="Bật sẵn sàng"/>
        <c:set var="availabilityButtonStyle" value="blue"/>
        <c:set var="emptyTitle" value="Bạn đang tạm nghỉ"/>
        <c:set var="emptyMessage" value="Bật sẵn sàng để nhận đơn"/>
        <c:url var="emptyIconUrl" value="/assets/images/icons/power.svg"/>
    </c:otherwise>
</c:choose>
<!DOCTYPE html>
<html lang="vi">

<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Nhận đơn | HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="<c:url value='/assets/css/main.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/offers.css'/>">
    <script src="<c:url value='/assets/js/offers.js'/>" defer></script>
</head>

<body class="offers-page">
<form id="offers-availability" method="post" action="${offersUrl}" data-socket="${socketUrl}" data-ready="${ready}">
    <input type="hidden" name="action" value="availability">
    <input type="hidden" name="ready" value="${not ready}">
    <input type="hidden" name="latitude">
    <input type="hidden" name="longitude">
</form>

<header class="offers-header">
    <a class="logo" href="<c:url value='/'/>">
        <img src="<c:url value='/assets/images/icons/logo.svg'/>" alt="">HomeFix
    </a>
    <nav class="offers-desktop-nav">
        <a class="active" href="${offersUrl}">Nhận đơn</a>
        <a href="${profileUrl}">Hồ sơ</a>
    </nav>
    <div class="offers-desktop-status">
        <button class="availability-switch<c:if test="${ready}"> is-ready</c:if>" type="submit" form="offers-availability">
            ${statusLabel}
            <span></span>
        </button>
        <span class="wallet-balance">
            <fmt:formatNumber value="${walletBalance}" maxFractionDigits="0"/> đ
        </span>
    </div>
    <a class="offers-profile" href="${profileUrl}">
        <img src="<c:url value='/assets/images/icons/profile.svg'/>" alt="">
    </a>
</header>

<main class="offers-main">
    <div class="offers-mobile-status">
        <p class="availability-status<c:if test="${ready}"> is-ready</c:if>">
            ${statusLabel}
        </p>
            ${availabilityButtonLabel}
        <button class="button ${availabilityButtonStyle}" type="submit" form="offers-availability">
        </button>
    </div>

    <p id="offers-gps-message" class="offer-error" hidden></p>

    <c:if test="${not empty error}">
        <p class="offer-error"><c:out value="${error}"/></p>
    </c:if>

    <c:if test="${not empty acceptedOrderId}">
        <p class="offer-message">Đã nhận đơn #<c:out value="${acceptedOrderId}"/>.</p>
    </c:if>

    <h1 class="offers-title">Đơn mời <span id="offers-count" hidden></span></h1>
    <section id="offers-empty" class="offers-empty"<c:if test="${not empty offers}"> hidden</c:if>>
        <span class="offers-empty-icon">
            <img src="${emptyIconUrl}" alt="">
        </span>
        <h2>${emptyTitle}</h2>
        <p>${emptyMessage}</p>
        <button class="button ${availabilityButtonStyle}" type="submit" form="offers-availability">
            ${availabilityButtonLabel}
        </button>
    </section>

    <div id="offer-cards">
        <div class="offer-list">
            <c:forEach var="offer" items="${offers}" varStatus="row">
                <c:set var="order" value="${offer.order}"/>
                <button type="button" class="offer-summary<c:if test="${row.first}"> selected</c:if>"
                        value="${order.serviceOrderId}">
                    <strong><c:out value="${order.serviceDetails[0].service.serviceName}"/></strong>
                    <c:if test="${not empty offer.area}">
                        <small><c:out value="${offer.area}"/></small>
                    </c:if>
                    <span>
                        <small>
                            <c:choose>
                                <c:when test="${order.bookingType == 'INSTANT_BOOKING'}">Đặt ngay · </c:when>
                                <c:when test="${not empty offer.appointmentText}">Hẹn <c:out value="${offer.appointmentText}"/> · </c:when>
                            </c:choose>
                            ${offer.repairMinutes} phút
                        </small>
                        <strong><fmt:formatNumber value="${offer.laborCost}" maxFractionDigits="0"/> đ</strong>
                    </span>
                </button>
            </c:forEach>
        </div>

        <div class="offer-details">
            <c:forEach var="offer" items="${offers}" varStatus="row">
                <c:set var="order" value="${offer.order}"/>
                <article class="offer-card<c:if test="${row.first}"> selected</c:if>"
                         data-id="${order.serviceOrderId}"
                         data-remaining-seconds="${offer.remainingSeconds}">
                    <div class="offer-card-heading">
                        <ul class="offer-services">
                            <c:forEach var="detail" items="${order.serviceDetails}">
                                <li>
                                    <strong><c:out value="${detail.service.serviceName}"/></strong>
                                    <small>Số lượng ${detail.quantity}</small>
                                </li>
                            </c:forEach>
                        </ul>
                        <span class="offer-countdown">Còn ${offer.remainingSeconds} giây</span>
                    </div>

                    <div class="offer-facts">
                        <div class="fact-full">
                            <img src="<c:url value='/assets/images/icons/pin.svg'/>" alt="">
                            <span class="fact-label">Khu vực</span>
                            <span class="fact-value">
                                <c:choose>
                                    <c:when test="${not empty offer.area}"><c:out value="${offer.area}"/></c:when>
                                    <c:otherwise>Chưa rõ khu vực</c:otherwise>
                                </c:choose>
                            </span>
                        </div>
                        <div class="fact-full fact-customer">
                            <span class="fact-label">Khách hàng</span>
                            <span class="fact-value"><c:out value="${order.customer.fullName}"/></span>
                        </div>
                        <div>
                            <img src="<c:url value='/assets/images/icons/clock.svg'/>" alt="">
                            <span class="fact-label">Thời lượng dự kiến</span>
                            <span class="fact-value">${offer.repairMinutes} phút</span>
                        </div>
                        <div>
                            <span class="fact-label">Loại lịch</span>
                            <span class="fact-value">
                                <c:choose>
                                    <c:when test="${order.bookingType == 'INSTANT_BOOKING'}">Đặt ngay</c:when>
                                    <c:when test="${not empty offer.appointmentText}">Hẹn <c:out value="${offer.appointmentText}"/></c:when>
                                    <c:otherwise>Chưa có giờ hẹn</c:otherwise>
                                </c:choose>
                            </span>
                        </div>
                    </div>

                    <c:if test="${not empty order.description}">
                        <div class="offer-note">
                            <small>Ghi chú của khách</small>
                            <p><c:out value="${order.description}"/></p>
                        </div>
                    </c:if>

                    <div class="offer-footer">
                        <p class="offer-price">
                            <small>Tiền công</small>
                            <strong><fmt:formatNumber value="${offer.laborCost}" maxFractionDigits="0"/> đ</strong>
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
    </div>
</main>

<nav class="offers-mobile-nav">
    <a class="active" href="${offersUrl}">
        <img src="<c:url value='/assets/images/icons/bell.svg'/>" alt="">
        Nhận đơn
    </a>
    <a href="${profileUrl}">
        <img src="<c:url value='/assets/images/icons/profile.svg'/>" alt="">
        Hồ sơ
    </a>
</nav>
</body>
</html>
