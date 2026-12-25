<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="vi_VN"/>
<c:url var="offersUrl" value="/technician/orders"/>
<c:url var="socketUrl" value="/technician/orders/socket"/>
<c:url var="profileUrl" value="/profile"/>
<c:choose>
    <c:when test="${ready}">
        <c:set var="statusLabel" value="Đang sẵn sàng"/>
        <c:set var="availabilityButtonLabel" value="Tạm nghỉ"/>
        <c:set var="availabilityButtonStyle" value="outline"/>
        <c:set var="emptyTitle" value="Đang chờ đơn"/>
        <c:set var="emptyMessage" value="Đơn phù hợp sẽ được thông báo ngay cho bạn"/>
        <c:url var="emptyIconUrl" value="/images/icons/bell.svg"/>
    </c:when>
    <c:otherwise>
        <c:set var="statusLabel" value="Đang nghỉ"/>
        <c:set var="availabilityButtonLabel" value="Bật sẵn sàng"/>
        <c:set var="availabilityButtonStyle" value="blue"/>
        <c:set var="emptyTitle" value="Bạn đang tạm nghỉ"/>
        <c:set var="emptyMessage" value="Bật sẵn sàng để nhận đơn"/>
        <c:url var="emptyIconUrl" value="/images/icons/power.svg"/>
    </c:otherwise>
</c:choose>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Nhận đơn | HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="<c:url value='/css/main.css'/>">
    <link rel="stylesheet" href="<c:url value='/css/offers.css'/>">
    <script src="<c:url value='/js/offers.js'/>" defer></script>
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
        <img src="<c:url value='/images/icons/logo.svg'/>" alt="">HomeFix
    </a>
    <nav class="offers-desktop-nav" aria-label="Menu kỹ thuật viên">
        <a href="${offersUrl}" aria-current="page">Nhận đơn</a>
        <a href="${profileUrl}">Hồ sơ</a>
    </nav>
    <div class="offers-desktop-status">
        <button class="availability-switch" type="submit" form="offers-availability"
                role="switch" aria-label="Sẵn sàng nhận đơn" aria-checked="${ready}">
            ${statusLabel}
            <span aria-hidden="true"></span>
        </button>
        <span class="wallet-balance" aria-label="Số dư ví">
            <fmt:formatNumber value="${walletBalance}" maxFractionDigits="0"/> đ
        </span>
    </div>
    <a class="offers-profile" href="${profileUrl}" aria-label="Hồ sơ">
        <img src="<c:url value='/images/icons/profile.svg'/>" alt="">
    </a>
</header>

<main class="offers-main">
    <div class="offers-mobile-status">
        <p class="availability-status<c:if test="${ready}"> is-ready</c:if>">
            ${statusLabel}
        </p>
        <button class="button ${availabilityButtonStyle}" type="submit" form="offers-availability">
            ${availabilityButtonLabel}
        </button>
    </div>

    <p id="offers-gps-message" class="offer-error" role="alert" hidden></p>
    <p id="offers-load-error" class="offer-error" role="status" hidden>Chưa tải được lời mời. Đang thử lại…</p>
    <c:if test="${not empty error}">
        <p class="offer-error" role="alert"><c:out value="${error}"/></p>
    </c:if>
    <c:if test="${not empty acceptedOrderId}">
        <p class="offer-message" role="status">Đã nhận đơn #<c:out value="${acceptedOrderId}"/>.</p>
    </c:if>
    <noscript><p class="offer-error">Bật JavaScript để lấy vị trí và tự cập nhật lời mời.</p></noscript>

    <h1 class="offers-title">Đơn mời <span id="offers-count" hidden></span></h1>
    <section id="offers-empty" class="offers-empty"<c:if test="${not empty offers}"> hidden</c:if>>
        <span class="offers-empty-icon" aria-hidden="true">
            <img src="${emptyIconUrl}" alt="">
        </span>
        <h2>${emptyTitle}</h2>
        <p>${emptyMessage}</p>
        <button class="button ${availabilityButtonStyle}" type="submit" form="offers-availability">
            ${availabilityButtonLabel}
        </button>
    </section>

    <div id="offer-cards">
        <jsp:include page="/WEB-INF/views/offer-cards.jsp"/>
    </div>
</main>

<nav class="offers-mobile-nav" aria-label="Menu kỹ thuật viên">
    <a href="${offersUrl}" aria-current="page">
        <img src="<c:url value='/images/icons/bell.svg'/>" alt="">
        Nhận đơn
    </a>
    <a href="${profileUrl}">
        <img src="<c:url value='/images/icons/profile.svg'/>" alt="">
        Hồ sơ
    </a>
</nav>
</body>
</html>
