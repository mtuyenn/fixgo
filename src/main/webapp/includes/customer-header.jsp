<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- Thanh điều hướng dùng chung cho danh mục và các màn đặt dịch vụ. --%>
<header class="customer-header">
    <div class="customer-header__inner">
        <a class="customer-header__brand" href="<c:url value='/'/>" aria-label="HomeFix – Trang chủ">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true">
                <path d="M2 11.5 12 3l10 8.5M5 9v12h5v-6h4v6h5V9"/>
            </svg>
            HomeFix
        </a>
        <nav class="customer-header__nav" aria-label="Điều hướng khách hàng">
            <a href="<c:url value='/'/>">Trang chủ</a>
            <a href="<c:url value='/services'/>">Dịch vụ</a>
            <a href="<c:url value='/customer/orders?action=list'/>"
               aria-current="${requestScope.orderListPage ? 'page' : 'false'}">Đơn của tôi</a>
            <span aria-disabled="true">Bảo hành</span>
            <c:choose>
                <c:when test="${sessionScope.account.role eq 'CUSTOMER'}">
                    <span aria-disabled="true">Tài khoản</span>
                </c:when>
                <c:otherwise>
                    <a href="<c:url value='/login'/>">Tài khoản</a>
                </c:otherwise>
            </c:choose>
        </nav>
    </div>
</header>
