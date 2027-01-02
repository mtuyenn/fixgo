<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="acc" value="${not empty requestScope.account ? requestScope.account : sessionScope.account}" />
<%-- Thanh điều hướng dùng chung cho trang chủ, danh mục và các màn đặt dịch vụ. --%>
<header class="customer-header">
    <div class="customer-header__inner">
        <div class="customer-header__left">
            <a class="customer-header__brand" href="<c:url value='/'/>">
                <img src="<c:url value='/assets/images/icons/logo.svg'/>" alt="">
                HomeFix
            </a>
            <nav class="customer-header__nav">
                <a href="<c:url value='/'/>">Trang chủ</a>
                <a href="<c:url value='/services'/>">Dịch vụ</a>
                <a class="${requestScope.orderListPage ? 'active' : ''}"
                   href="<c:url value='/customer/orders?action=list'/>">Đơn của tôi</a>
                <c:if test="${not empty acc and acc.role eq 'CUSTOMER'}">
                    <a href="<c:url value='/profile'/>">Hồ sơ</a>
                </c:if>
            </nav>
        </div>

        <div class="customer-header__right">
            <c:choose>
                <c:when test="${not empty acc and acc.role eq 'CUSTOMER'}">
                    <c:set var="nameParts" value="${fn:split(fn:trim(acc.user.fullName), ' ')}" />
                    <c:set var="lastWord" value="${nameParts[fn:length(nameParts) - 1]}" />
                    <c:set var="custInitial" value="${empty lastWord ? 'U' : fn:toUpperCase(fn:substring(lastWord, 0, 1))}" />
                    <a class="customer-header__avatar" href="<c:url value='/profile'/>" title="Hồ sơ cá nhân">
                        <c:out value="${custInitial}" />
                    </a>
                    <a class="customer-header__logout" href="<c:url value='/logout'/>">Đăng xuất</a>
                </c:when>
                <c:otherwise>
                    <a class="customer-header__login" href="<c:url value='/login'/>">Đăng nhập</a>
                </c:otherwise>
            </c:choose>
        </div>
    </div>
</header>
