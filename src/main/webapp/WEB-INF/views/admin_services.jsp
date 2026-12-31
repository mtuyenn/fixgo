<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="vi_VN" />
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Quản lý dịch vụ | HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="<c:url value='/css/admin.css'/>?v=20261226-4">
    <script defer src="<c:url value='/js/admin.js'/>?v=20261224-2"></script>
</head>
<body class="admin-services-page">
<jsp:include page="/includes/admin_nav.jsp">
    <jsp:param name="active" value="services" />
    <jsp:param name="title" value="Dịch vụ" />
</jsp:include>

<main>
    <div class="bar">
        <div>
            <h1>Quản lý dịch vụ</h1>
            <p>Quản lý nhóm dịch vụ, giá công và thời lượng dự kiến.</p>
        </div>
    </div>

    <c:choose>
        <c:when test="${param.error eq 'categoryInUse'}">
            <div class="catalog-notice" role="alert">Không thể xóa nhóm vì nhóm vẫn còn dịch vụ hoặc hồ sơ thợ liên quan.</div>
        </c:when>
        <c:when test="${param.error eq 'serviceInUse'}">
            <div class="catalog-notice" role="alert">Không thể xóa dịch vụ vì dịch vụ đã có trong đơn hàng.</div>
        </c:when>
    </c:choose>

    <div class="layout">
        <section>
            <div class="toolbar">
                <h2>Nhóm dịch vụ</h2>
                <button type="button" id="newGroup" data-open-dialog="add-category">＋ Thêm</button>
            </div>
            <div id="groups">
                <c:forEach var="category" items="${categories}">
                    <a class="category-link ${category.categoryId eq selectedCategory.categoryId ? 'selected' : ''}"
                       href="<c:url value='/admin/services'><c:param name='categoryId' value='${category.categoryId}'/></c:url>">
                        <span><c:out value="${category.categoryName}" /></span>
                        <span>${fn:length(category.services)}</span>
                    </a>
                </c:forEach>
                <c:if test="${empty categories}"><p>Chưa có nhóm dịch vụ nào.</p></c:if>
            </div>
            <c:set var="totalServices" value="0" />
            <c:forEach var="category" items="${categories}">
                <c:set var="totalServices" value="${totalServices + fn:length(category.services)}" />
            </c:forEach>
            <p id="stats">${fn:length(categories)} nhóm &nbsp; • &nbsp; ${totalServices} dịch vụ</p>
        </section>

        <section>
            <div class="toolbar service-toolbar">
                <h2><c:out value="${empty selectedCategory ? 'Chọn nhóm dịch vụ' : selectedCategory.categoryName}" /></h2>
                <c:if test="${not empty selectedCategory}">
                    <div id="tools">
                        <button type="button" class="icon" data-open-dialog="edit-category" title="Sửa nhóm" aria-label="Sửa nhóm">
                            <img src="<c:url value='/images/icons/admin-edit.svg'/>" alt="" width="22" height="22">
                        </button>
                        <form action="<c:url value='/admin/services'/>" method="post" onsubmit="return confirm('Xóa nhóm dịch vụ này?');">
                            <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.adminCsrf}'/>">
                        <input type="hidden" name="action" value="deleteCategory">
                        <input type="hidden" name="categoryId" value="${selectedCategory.categoryId}">
                        <button type="submit" class="icon danger" title="Xóa nhóm" aria-label="Xóa nhóm">
                            <img src="<c:url value='/images/icons/admin-delete.svg'/>" alt="" width="22" height="22">
                        </button>
                        </form>
                    </div>
                </c:if>
                <div class="search-box">
                    <img src="<c:url value='/images/icons/admin-search.svg'/>" alt="" width="22" height="22">
                    <input type="search" id="query" placeholder="Tìm kiếm dịch vụ" aria-label="Tìm kiếm dịch vụ">
                </div>
                <button type="button" class="primary add-service-button" data-open-dialog="add-service"
                        ${empty selectedCategory ? 'disabled' : ''}>＋ Thêm dịch vụ</button>
            </div>
            <div class="scroll">
                <table class="numeric">
                    <thead><tr><th>Tên dịch vụ</th><th>Giá công</th><th>Thời lượng</th><th>Thao tác</th></tr></thead>
                    <tbody>
                    <c:forEach var="service" items="${selectedCategory.services}">
                        <tr data-service-name="<c:out value='${service.serviceName}'/>">
                            <td><c:out value="${service.serviceName}" /></td>
                            <td><fmt:formatNumber value="${service.unitPrice}" maxFractionDigits="2" /> đ</td>
                            <td>${service.estimatedDuration} phút</td>
                            <td class="service-actions">
                                <button type="button" class="icon" data-open-dialog="edit-${service.serviceId}" aria-label="Sửa <c:out value='${service.serviceName}'/>">
                                    <img src="<c:url value='/images/icons/admin-edit.svg'/>" alt="" width="22" height="22">
                                </button>
                                <form action="<c:url value='/admin/services'/>" method="post" onsubmit="return confirm('Xóa dịch vụ này?');">
                                    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.adminCsrf}'/>">
                                <input type="hidden" name="action" value="deleteService">
                                <input type="hidden" name="serviceId" value="${service.serviceId}">
                                <button type="submit" class="icon danger" title="Xóa dịch vụ" aria-label="Xóa dịch vụ">
                                    <img src="<c:url value='/images/icons/admin-delete.svg'/>" alt="" width="22" height="22">
                                </button>
                                </form>
                                <dialog id="edit-${service.serviceId}" aria-labelledby="edit-title-${service.serviceId}">
                                    <form action="<c:url value='/admin/services'/>" method="post">
                                        <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.adminCsrf}'/>">
                                        <input type="hidden" name="action" value="editService">
                                        <input type="hidden" name="serviceId" value="${service.serviceId}">
                                        <div class="dialog-heading"><h2 id="edit-title-${service.serviceId}">Chỉnh sửa dịch vụ</h2><button type="button" class="plain" data-close-dialog aria-label="Đóng">×</button></div>
                                        <div class="fields">
                                            <label>Nhóm dịch vụ<input value="<c:out value='${selectedCategory.categoryName}'/>" disabled></label>
                                            <label>Tên dịch vụ<input name="serviceName" value="<c:out value='${service.serviceName}'/>" maxlength="255" required></label>
                                            <label class="half">Giá công (VNĐ)<input type="number" name="unitPrice" value="${service.unitPrice}" min="0" step="0.01" required></label>
                                            <label class="half">Thời lượng (phút)<input type="number" name="estimatedDuration" value="${service.estimatedDuration}" min="1" required></label>
                                        </div>
                                        <div class="actions"><button type="button" class="plain" data-close-dialog>Hủy</button><button type="submit" class="primary">Lưu thay đổi</button></div>
                                    </form>
                                </dialog>
                            </td>
                        </tr>
                    </c:forEach>
                    <tr id="no-service-results" ${not empty selectedCategory.services ? 'hidden' : ''}><td colspan="4">Không có dịch vụ phù hợp.</td></tr>
                    </tbody>
                </table>
            </div>
            <p id="count">Tổng cộng ${fn:length(selectedCategory.services)} dịch vụ</p>
        </section>
    </div>
</main>

<dialog id="add-category" aria-labelledby="add-category-title">
    <form action="<c:url value='/admin/services'/>" method="post">
        <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.adminCsrf}'/>">
        <input type="hidden" name="action" value="addCategory">
        <div class="dialog-heading"><h2 id="add-category-title">Thêm nhóm dịch vụ</h2><button type="button" class="plain" data-close-dialog aria-label="Đóng">×</button></div>
        <div class="fields"><label>Tên nhóm dịch vụ<input name="categoryName" maxlength="255" required></label></div>
        <div class="actions"><button type="button" class="plain" data-close-dialog>Hủy</button><button type="submit" class="primary">Thêm nhóm</button></div>
    </form>
</dialog>

<c:if test="${not empty selectedCategory}">
    <dialog id="edit-category" aria-labelledby="edit-category-title">
        <form action="<c:url value='/admin/services'/>" method="post">
            <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.adminCsrf}'/>">
            <input type="hidden" name="action" value="editCategory">
            <input type="hidden" name="categoryId" value="${selectedCategory.categoryId}">
            <div class="dialog-heading"><h2 id="edit-category-title">Sửa nhóm dịch vụ</h2><button type="button" class="plain" data-close-dialog aria-label="Đóng">×</button></div>
            <div class="fields"><label>Tên nhóm dịch vụ<input name="categoryName" value="<c:out value='${selectedCategory.categoryName}'/>" maxlength="255" required></label></div>
            <div class="actions"><button type="button" class="plain" data-close-dialog>Hủy</button><button type="submit" class="primary">Lưu thay đổi</button></div>
        </form>
    </dialog>
    <dialog id="add-service" aria-labelledby="add-service-title">
        <form action="<c:url value='/admin/services'/>" method="post">
            <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.adminCsrf}'/>">
            <input type="hidden" name="action" value="addService">
            <input type="hidden" name="categoryId" value="${selectedCategory.categoryId}">
            <div class="dialog-heading"><h2 id="add-service-title">Thêm dịch vụ</h2><button type="button" class="plain" data-close-dialog aria-label="Đóng">×</button></div>
            <div class="fields">
                <label>Nhóm dịch vụ<input value="<c:out value='${selectedCategory.categoryName}'/>" disabled></label>
                <label>Tên dịch vụ<input name="serviceName" maxlength="255" required></label>
                <label class="half">Giá công (VNĐ)<input type="number" name="unitPrice" min="0" step="0.01" required></label>
                <label class="half">Thời lượng (phút)<input type="number" name="estimatedDuration" min="1" required></label>
            </div>
            <div class="actions"><button type="button" class="plain" data-close-dialog>Hủy</button><button type="submit" class="primary">Thêm dịch vụ</button></div>
        </form>
    </dialog>
</c:if>
</body>
</html>
