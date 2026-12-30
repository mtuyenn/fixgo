<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="vi_VN" />
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Danh mục dịch vụ - HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="<c:url value='/css/main.css'/>">
    <link rel="stylesheet" href="<c:url value='/css/services.css'/>">
    <script src="<c:url value='/js/services.js'/>" defer></script>
</head>
<body>
<jsp:include page="/includes/customer-header.jsp" />

<main class="catalog">
    <h1>Danh mục dịch vụ</h1>

    <form class="catalog__search" action="<c:url value='/services'/>" method="get" role="search">
        <button type="submit" aria-label="Tìm dịch vụ">
            <img src="<c:url value='/images/icons/search.svg'/>" alt="">
        </button>
        <input type="search" name="q" aria-label="Tìm dịch vụ" placeholder="Tìm dịch vụ"
               value="<c:out value='${catalogQuery}'/>">
        <c:choose>
            <c:when test="${not empty activeCategoryId}">
                <input type="hidden" name="categoryId" value="${activeCategoryId}">
            </c:when>
            <c:when test="${not empty activeGroup}">
                <input type="hidden" name="group" value="<c:out value='${activeGroup}'/>">
            </c:when>
        </c:choose>
    </form>

    <%-- Chọn bộ lọc sẽ mở toàn bộ dịch vụ của nhóm và xóa từ khóa cũ. --%>
    <nav class="catalog__filters" aria-label="Lọc theo nhóm dịch vụ">
        <a href="<c:url value='/services'/>" class="button ${empty activeGroup ? 'blue' : 'light'}"
           aria-current="${empty activeGroup ? 'true' : 'false'}">Tất cả</a>
        <c:forEach var="filter" items="${catalogFilters}">
            <c:set var="active" value="${activeGroup eq filter}" />
            <c:url var="filterUrl" value="/services">
                <c:param name="group" value="${filter}" />
            </c:url>
            <a href="<c:out value='${filterUrl}'/>" class="button ${active ? 'blue' : 'light'}"
               aria-current="${active ? 'true' : 'false'}"><c:out value="${filter}" /></a>
        </c:forEach>
        <c:if test="${additionalGroup}">
            <span class="button blue" aria-current="true"><c:out value="${activeGroup}" /></span>
        </c:if>
    </nav>

    <c:choose>
        <c:when test="${empty catalogCards}">
            <p class="catalog__empty">Không tìm thấy dịch vụ.</p>
        </c:when>
        <c:otherwise>
            <div class="catalog__grid">
                <c:forEach var="card" items="${catalogCards}">
                    <c:set var="service" value="${card.service()}" />
                    <c:url var="bookingUrl" value="/customer/orders">
                        <c:param name="action" value="new" />
                        <c:param name="serviceId" value="${service.serviceId}" />
                    </c:url>
                    <article class="catalog__card" data-category="<c:out value='${card.categoryLabel()}'/>">
                        <c:if test="${not empty card.photo()}">
                            <c:url var="photoUrl" value="/images/${card.photo()}" />
                            <img class="catalog__photo" src="<c:out value='${photoUrl}'/>" alt="" loading="lazy">
                        </c:if>
                        <div class="catalog__card-body">
                            <small><c:out value="${card.categoryLabel()}" /></small>
                            <h2><c:out value="${service.serviceName}" /></h2>
                            <p><fmt:formatNumber value="${service.unitPrice}" maxFractionDigits="2" /> đ / thiết bị
                                <c:if test="${service.estimatedDuration gt 0}"> · ${service.estimatedDuration} phút</c:if>
                            </p>
                            <a class="button blue" href="<c:out value='${bookingUrl}'/>">Chọn hạng mục</a>
                        </div>
                    </article>
                </c:forEach>
            </div>
        </c:otherwise>
    </c:choose>
</main>

</body>
</html>
