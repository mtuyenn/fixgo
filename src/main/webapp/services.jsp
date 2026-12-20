<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="vi_VN" />
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Giá dịch vụ - HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="<c:url value='/css/main.css'/>">
    <link rel="stylesheet" href="<c:url value='/css/services.css'/>">
    <script src="<c:url value='/js/main.js'/>"></script>
</head>
<body>
<jsp:include page="/includes/header.jsp" />

<main>
    <a href="<c:url value='/'/>#gia-cong">← Quay lại các nhóm dịch vụ</a>
    <h1>Giá dịch vụ</h1>

    <c:if test="${empty categories}">
        <p>Hiện chưa có nhóm dịch vụ nào.</p>
    </c:if>

    <c:forEach var="category" items="${categories}">
        <section>
            <h2><c:out value="${category.categoryName}" /></h2>
            <p><c:out value="${category.description}" /></p>

            <c:if test="${empty category.services}">
                <p>Nhóm này chưa có dịch vụ.</p>
            </c:if>
            <ul>
                <c:forEach var="service" items="${category.services}">
                    <li>
                        <div>
                            <c:out value="${service.serviceName}" />
                            <small>Dự kiến ${service.estimatedDuration} phút</small>
                        </div>
                        <b><fmt:formatNumber value="${service.unitPrice}" maxFractionDigits="0" /> đ</b>
                    </li>
                </c:forEach>
            </ul>
        </section>
    </c:forEach>

    <c:if test="${not empty param.categoryId}">
        <a class="button light" href="<c:url value='/services'/>">Xem tất cả dịch vụ</a>
    </c:if>
</main>

<jsp:include page="/includes/footer.jsp" />
</body>
</html>
