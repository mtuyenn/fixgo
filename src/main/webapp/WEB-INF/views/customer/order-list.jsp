<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:if test="${not requestScope.orderListPage}">
    <c:redirect url="/customer/orders?action=list" />
</c:if>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Đơn của tôi - HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="<c:url value='/assets/css/main.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/order-list.css'/>">
    <script src="<c:url value='/assets/js/order-list.js'/>" defer></script>
</head>
<body>
<jsp:include page="/WEB-INF/views/common/customer-header.jsp" />
<main class="order-list">
    <h1>Đơn của tôi</h1>
    <p class="order-list__intro">Theo dõi trạng thái từng đơn.</p>

    <c:if test="${not empty listMessage}">
        <p class="order-list__intro" role="alert"><c:out value="${listMessage}" /></p>
    </c:if>
    <form id="order-list-filters" class="order-list__filters" action="<c:url value='/customer/orders'/>"
          method="get" aria-label="Tìm và lọc đơn hàng">
        <input type="hidden" name="action" value="list">
        <div class="order-list__control order-list__search">
            <button type="submit" aria-label="Tìm đơn">
                <img src="<c:url value='/assets/images/icons/search.svg'/>" alt="">
            </button>
            <input type="search" name="q" aria-label="Tìm theo mã đơn hoặc dịch vụ"
                   placeholder="Tìm theo mã đơn hoặc dịch vụ" value="<c:out value='${listQuery}'/>">
        </div>
        <div class="order-list__control order-list__period">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
                <rect x="3" y="5" width="18" height="16" rx="2" />
                <path d="M3 10h18M8 3v4m8-4v4" />
            </svg>
            <select id="order-period" name="period" aria-label="Lọc theo thời gian">
                <option value="all" ${listPeriod eq 'all' ? 'selected' : ''}>Tất cả thời gian</option>
                <option value="7" ${listPeriod eq '7' ? 'selected' : ''}>7 ngày gần đây</option>
                <option value="30" ${listPeriod eq '30' ? 'selected' : ''}>30 ngày gần đây</option>
                <option value="custom" ${listPeriod eq 'custom' ? 'selected' : ''}>Khoảng ngày tùy chọn</option>
            </select>
        </div>
        <fieldset id="order-date-range" class="order-list__date-range"
                  aria-label="Khoảng ngày đặt" ${listPeriod ne 'custom' ? 'hidden disabled' : ''}>
            <label>Từ ngày
                <input type="date" name="from" value="<c:out value='${listFrom}'/>">
            </label>
            <label>Đến ngày
                <input type="date" name="to" value="<c:out value='${listTo}'/>">
            </label>
            <button type="submit" class="button blue">Áp dụng</button>
        </fieldset>
    </form>

    <c:choose>
        <c:when test="${not empty listError}">
            <dialog id="order-filter-error" class="order-list__dialog" aria-labelledby="order-filter-error-title">
                <h2 id="order-filter-error-title">Bộ lọc chưa hợp lệ</h2>
                <p><c:out value="${listError}" /></p>
                <form method="dialog"><button class="button blue">Đã hiểu</button></form>
            </dialog>
            <noscript><p class="order-list__empty"><c:out value="${listError}" /></p></noscript>
        </c:when>
        <c:when test="${empty orderRows}">
            <p class="order-list__empty">
                ${empty listQuery and listPeriod eq 'all' ? 'Bạn chưa có đơn nào.' : 'Không tìm thấy đơn phù hợp.'}
            </p>
        </c:when>
        <c:otherwise>
            <ul class="order-list__rows">
                <c:forEach var="row" items="${orderRows}">
                    <li class="order-list__row">
                        <a class="order-list__link" href="<c:url value='/customer/orders?action=detail&id=${row.orderId()}'/>">
                            <div>
                                <p class="order-list__name">
                                    <c:out value="${row.code()}" /><c:if test="${not empty row.services()}"> · <c:out value="${row.services()}" /></c:if>
                                </p>
                                <time datetime="${row.dateIso()}"><c:out value="${row.date()}" /></time>
                            </div>
                            <p class="order-list__status"><c:out value="${row.status()}" /></p>
                        </a>
                    </li>
                </c:forEach>
            </ul>
        </c:otherwise>
    </c:choose>
</main>
</body>
</html>
