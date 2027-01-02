<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>

<aside class="admin-sidebar admin-sidebar-services">
    <a class="admin-brand" href="<c:url value='/'/>">
        <span class="admin-brand-icon">
            <img src="<c:url value='/assets/images/icons/admin-wrench-figma.svg'/>" alt="" width="22" height="22">
        </span>
        <span>HomeFix</span>
    </a>
    <small>QUẢN TRỊ</small>
    <nav aria-label="Quản trị">
        <a href="<c:url value='/admin/users'/>" ${param.active eq 'users' ? 'aria-current="page"' : ''}>
            <img src="<c:url value='/assets/images/icons/admin-users.svg'/>" alt="" width="22" height="22"> Người dùng
        </a>
        <a href="<c:url value='/admin/services'/>" ${param.active eq 'services' ? 'aria-current="page"' : ''}>
            <img src="<c:url value='/assets/images/icons/admin-services.svg'/>" alt="" width="22" height="22"> Dịch vụ
        </a>
    </nav>
    <footer>HomeFix Admin</footer>
</aside>

<header class="admin-header">
    <span>Quản trị &nbsp; / &nbsp; <b><c:out value="${param.title}" /></b></span>
    <i aria-hidden="true">QT</i>
    <div><b>Quản trị viên</b><br><small><c:out value="${sessionScope.account.email}" /></small></div>
</header>
