<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- header dùng chung cho các trang của khách
     trang nào cần thì thêm: <jsp:include page="/WEB-INF/views/common/header.jsp" />
     trang đó phải link css/main.css và js/main.js trong <head> --%>
<header>
    <a class="logo" href="<c:url value='/'/>">
        <img src="<c:url value='/assets/images/icons/logo.svg'/>" alt="">
        HomeFix
    </a>

    <nav id="menu">
        <a href="<c:url value='/#gia-cong'/>">Giá công</a>
        <a href="<c:url value='/#cam-ket'/>">Cam kết</a>
        <a href="<c:url value='/services'/>">Dịch vụ</a>
        <a href="<c:url value='/'/>#danh-cho-tho">Dành cho thợ</a>
        <a href="<c:url value='/'/>#hoi-dap">Hỗ trợ</a>
        <div class="account">
            <c:choose>
                <c:when test="${empty sessionScope.account}">
                    <a href="<c:url value='/login'/>">Đăng nhập</a>
                    <a class="button blue book" href="<c:url value='/services'/>">Đặt thợ</a>
                    <a class="button dark register" href="<c:url value='/register'/>">Đăng ký</a>
                </c:when>
                <c:otherwise>
                    <c:choose>
                        <c:when test="${sessionScope.account.role eq 'TECHNICIAN'}">
                            <a href="<c:url value='/technician/offers'/>">Nhận đơn</a>
                        </c:when>
                        <c:otherwise>
                            <a href="<c:url value='/profile'/>">Hồ sơ</a>
                        </c:otherwise>
                    </c:choose>
                    <a href="<c:url value='/logout'/>">Đăng xuất</a>
                </c:otherwise>
            </c:choose>
        </div>
    </nav>

    <%-- hai nút này chỉ hiện trên điện thoại --%>
    <button type="button" id="menu_button" aria-label="Mở menu" aria-controls="menu" aria-expanded="false">
        <img class="icon_open" src="<c:url value='/assets/images/icons/menu.svg'/>" alt="">
        <img class="icon_close" src="<c:url value='/assets/images/icons/close.svg'/>" alt="">
    </button>
    <a class="button blue" id="header_book" href="<c:url value='/services'/>">Đặt thợ</a>
</header>
