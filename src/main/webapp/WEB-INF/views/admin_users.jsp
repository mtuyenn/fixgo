<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Quản lý người dùng | HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="<c:url value='/css/admin.css'/>?v=20261226-3">
    <script defer src="<c:url value='/js/admin.js'/>?v=20261230-1"></script>
</head>
<body>
<jsp:include page="/includes/admin_nav.jsp">
    <jsp:param name="active" value="users" />
    <jsp:param name="title" value="Người dùng" />
</jsp:include>

<main>
    <div class="bar">
        <div><h1>Quản lý người dùng</h1><p>Xét duyệt hồ sơ thợ và quản lý quyền truy cập tài khoản.</p></div>
    </div>

    <section class="users-section">
        <div class="users-tabs" role="tablist" aria-label="Danh sách người dùng">
            <button type="button" role="tab" id="profiles-tab" data-admin-tab="profiles" aria-controls="profiles-panel" aria-selected="true">Hồ sơ chờ duyệt (${fn:length(pendingProfiles)})</button>
            <button type="button" role="tab" id="accounts-tab" data-admin-tab="accounts" aria-controls="accounts-panel" aria-selected="false">Tài khoản</button>
        </div>

        <div id="profiles-panel" role="tabpanel" aria-labelledby="profiles-tab" data-admin-panel="profiles">
            <div class="scroll">
                <table class="users-table">
                    <thead><tr><th>Thông tin thợ</th><th>Nhóm nghề</th><th>Kinh nghiệm</th><th>Chứng chỉ</th><th>Thao tác</th></tr></thead>
                    <tbody>
                    <c:forEach var="profile" items="${pendingProfiles}">
                        <tr>
                            <td>
                                <div class="profile-person">
                                    <span class="profile-avatar" aria-hidden="true"><c:out value="${fn:substring(profile.technician.fullName, 0, 1)}" /></span>
                                    <div class="profile-identity">
                                        <b><c:out value="${profile.technician.fullName}" /></b>
                                        <c:if test="${not empty technicianEmails[profile.technician.userId]}">
                                            <small><c:out value="${technicianEmails[profile.technician.userId]}" /></small>
                                        </c:if>
                                    </div>
                                </div>
                            </td>
                            <td><c:out value="${profile.serviceCategory.categoryName}" /></td>
                            <td>${profile.experienceYears} năm</td>
                            <td>
                                <button type="button" class="text-button" data-open-dialog="profile-${profile.profileId}">Xem hồ sơ</button>
                                <dialog id="profile-${profile.profileId}" aria-labelledby="profile-title-${profile.profileId}">
                                    <div class="dialog-heading"><h2 id="profile-title-${profile.profileId}">Chi tiết hồ sơ thợ</h2><button type="button" class="plain" data-close-dialog aria-label="Đóng">×</button></div>
                                    <div class="profile-detail">
                                        <p><b>Họ tên:</b> <c:out value="${profile.technician.fullName}" /></p>
                                        <p><b>Nhóm dịch vụ:</b> <c:out value="${profile.serviceCategory.categoryName}" /></p>
                                        <p><b>Kinh nghiệm:</b> ${profile.experienceYears} năm</p>
                                        <p><b>Chứng chỉ:</b>
                                            <c:choose>
                                                <c:when test="${fn:startsWith(profile.certificate, '/uploads/certificates/')}">
                                                    <c:url var="certificateUrl" value="${profile.certificate}" />
                                                    <a href="<c:out value='${certificateUrl}'/>" target="_blank" rel="noopener noreferrer">Mở chứng chỉ</a>
                                                </c:when>
                                                <c:otherwise>Không có file chứng chỉ hợp lệ.</c:otherwise>
                                            </c:choose>
                                        </p>
                                    </div>
                                    <div class="actions"><button type="button" class="plain" data-close-dialog>Đóng</button></div>
                                </dialog>
                            </td>
                            <td>
                                <form class="row-actions" action="<c:url value='/admin/users'/>" method="post">
                                    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.adminCsrf}'/>">
                                    <input type="hidden" name="profileId" value="${profile.profileId}">
                                    <input type="hidden" name="certificate" value="<c:out value='${profile.certificate}'/>">
                                    <input type="hidden" name="experienceYears" value="${profile.experienceYears}">
                                    <button type="submit" class="danger" name="action" value="rejectProfile" onclick="return confirm('Từ chối hồ sơ này?')">Từ chối</button>
                                    <button type="submit" class="primary" name="action" value="approveProfile" onclick="return confirm('Duyệt hồ sơ này?')">Duyệt</button>
                                </form>
                            </td>
                        </tr>
                    </c:forEach>
                    <c:if test="${empty pendingProfiles}"><tr><td colspan="5">Hiện chưa có hồ sơ nào chờ duyệt.</td></tr></c:if>
                    </tbody>
                </table>
            </div>
            <p class="panel-count">Hiển thị ${fn:length(pendingProfiles)} hồ sơ</p>
        </div>

        <div id="accounts-panel" role="tabpanel" aria-labelledby="accounts-tab" data-admin-panel="accounts">
            <form class="account-filters" action="<c:url value='/admin/users'/>" method="get">
                <input type="search" name="email" value="<c:out value='${param.email}'/>" placeholder="Tìm theo email" aria-label="Tìm theo email">
                <select name="role" aria-label="Lọc theo vai trò">
                    <option value="">Tất cả vai trò</option>
                    <option value="CUSTOMER" ${param.role eq 'CUSTOMER' ? 'selected' : ''}>Khách hàng</option>
                    <option value="TECHNICIAN" ${param.role eq 'TECHNICIAN' ? 'selected' : ''}>Thợ</option>
                    <option value="ADMIN" ${param.role eq 'ADMIN' ? 'selected' : ''}>Admin</option>
                </select>
                <button type="submit">Tìm kiếm</button>
                <a class="clear-filter" href="<c:url value='/admin/users'><c:param name='role' value=''/></c:url>">Xóa lọc</a>
            </form>
            <div class="scroll">
                <table class="users-table">
                    <thead><tr><th>Tài khoản</th><th>Vai trò</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
                    <tbody>
                    <c:forEach var="account" items="${accounts}">
                        <tr>
                            <td><c:out value="${account.email}" /></td>
                            <td>
                                <c:choose>
                                    <c:when test="${account.role.name() eq 'CUSTOMER'}">Khách hàng</c:when>
                                    <c:when test="${account.role.name() eq 'TECHNICIAN'}">Thợ</c:when>
                                    <c:otherwise>Quản trị viên</c:otherwise>
                                </c:choose>
                            </td>
                            <td>
                                <c:choose>
                                    <c:when test="${account.status.name() eq 'ACTIVE'}"><span class="tag">Hoạt động</span></c:when>
                                    <c:when test="${account.status.name() eq 'LOCKED'}"><span class="tag off">Đã khóa</span></c:when>
                                    <c:otherwise><span class="tag pending">Chờ xác minh</span></c:otherwise>
                                </c:choose>
                            </td>
                            <td>
                                <c:if test="${account.role.name() ne 'ADMIN'}">
                                    <c:if test="${account.status.name() eq 'ACTIVE'}">
                                        <form action="<c:url value='/admin/users'/>" method="post" onsubmit="return confirm('Khóa tài khoản này?');">
                                            <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.adminCsrf}'/>">
                                            <input type="hidden" name="action" value="lockAccount">
                                            <input type="hidden" name="accountId" value="${account.accountId}">
                                            <input type="hidden" name="email" value="<c:out value='${param.email}'/>">
                                            <input type="hidden" name="role" value="<c:out value='${param.role}'/>">
                                            <button type="submit" class="danger">Khóa</button>
                                        </form>
                                    </c:if>
                                    <c:if test="${account.status.name() eq 'LOCKED'}">
                                        <form action="<c:url value='/admin/users'/>" method="post">
                                            <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.adminCsrf}'/>">
                                            <input type="hidden" name="action" value="unlockAccount">
                                            <input type="hidden" name="accountId" value="${account.accountId}">
                                            <input type="hidden" name="email" value="<c:out value='${param.email}'/>">
                                            <input type="hidden" name="role" value="<c:out value='${param.role}'/>">
                                            <button type="submit">Mở khóa</button>
                                        </form>
                                    </c:if>
                                </c:if>
                            </td>
                        </tr>
                    </c:forEach>
                    <c:if test="${empty accounts}"><tr><td colspan="4">Không tìm thấy tài khoản phù hợp.</td></tr></c:if>
                    </tbody>
                </table>
            </div>
            <p class="panel-count">Hiển thị ${fn:length(accounts)} tài khoản</p>
        </div>
    </section>
</main>
</body>
</html>
