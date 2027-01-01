<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="vi_VN"/>
<header class="tech_header">
    <div class="header_left">
        <a class="logo" href="<c:url value='/'/>">
            <img src="<c:url value='/assets/images/icons/logo.svg'/>" alt="">
            HomeFix
        </a>
        <nav class="tech_nav">
            <a href="<c:url value='/technician/offers'/>">Nhận đơn</a>
            <a class="${myOrdersPage ? 'active' : ''}" href="<c:url value='/technician/my-orders'/>">Đơn của tôi</a>
            <a href="<c:url value='/technician/wallet'/>">Ví</a>
            <a class="${myOrdersPage ? '' : 'active'}" href="<c:url value='/profile'/>">Hồ sơ</a>
        </nav>
    </div>

    <div class="header_right">
        <form class="ready_form" action="<c:url value='/technician/offers'/>" method="post">
            <input type="hidden" name="action" value="availability">
            <input type="hidden" name="returnTo" value="${myOrdersPage ? 'my-orders' : 'profile'}">
            <c:if test="${myOrdersPage and not empty order}">
                <input type="hidden" name="orderId" value="${order.serviceOrderId}">
            </c:if>
            <span>${technicianReady ? 'Đang sẵn sàng' : 'Đang nghỉ'}</span>
            <button type="submit"
                    class="switch_btn ${technicianReady ? 'on' : ''}"
                    title="Bật hoặc tắt trạng thái sẵn sàng"
                    ${not technicianReady and not hasApprovedProfile ? 'disabled' : ''}>
                <span class="knob"></span>
            </button>
        </form>

        <a class="wallet_pill" href="<c:url value='/technician/wallet'/>">
            <img src="<c:url value='/assets/images/icons/wallet.svg'/>" alt="">
            <span><fmt:formatNumber value="${walletBalance}" maxFractionDigits="0"/> đ</span>
        </a>

        <a class="tech_avatar" href="<c:url value='/profile'/>" title="Hồ sơ cá nhân">
            <c:out value="${techInitial}"/>
        </a>

        <a class="logout_link" href="<c:url value='/logout'/>">Đăng xuất</a>
    </div>
</header>
