<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- Thanh điều hướng dùng chung cho danh mục và các màn đặt dịch vụ. --%>
<header class="customer-header">
    <div class="customer-header__inner">
        <a class="customer-header__brand" href="<c:url value='/'/>" aria-label="HomeFix – Trang chủ">
            <img src="<c:url value='/assets/images/icons/logo.svg'/>" alt="">
            HomeFix
        </a>
        <nav class="customer-header__nav" aria-label="Điều hướng khách hàng">
            <a href="<c:url value='/'/>">Trang chủ</a>
            <a href="<c:url value='/services'/>">Dịch vụ</a>
            <a href="<c:url value='/customer/orders?action=list'/>"
               aria-current="${requestScope.orderListPage ? 'page' : 'false'}">Đơn của tôi</a>
            <c:choose>
                <c:when test="${sessionScope.account.role eq 'CUSTOMER'}">
                    <a href="<c:url value='/profile'/>">Tài khoản</a>
                </c:when>
                <c:otherwise>
                    <a href="<c:url value='/login'/>">Tài khoản</a>
                </c:otherwise>
            </c:choose>
        </nav>
    </div>
</header>
