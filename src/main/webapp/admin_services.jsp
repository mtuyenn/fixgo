<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>

<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">

    <title>Quản lý dịch vụ | HomeFix</title>

    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/admin.css">
</head>

<body>

    <%-- Thanh bên --%>
    <aside>
        <strong>
            <svg width="34" height="34" viewBox="0 0 28 28" aria-hidden="true">
                <path fill="white" d="M1 12L14 1L27 12V26H1Z" />
                <path stroke="#1557D6" stroke-width="3"
                      d="M9 11V22M19 11V22M9 16H19" />
            </svg>
            HomeFix
        </strong>

        <small>QUẢN TRỊ</small>

        <nav>
            <a aria-current="page" href="admin_services.jsp">
                <svg viewBox="0 0 24 24" aria-hidden="true">
                    <path d="M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z" />
                </svg>
                Dịch vụ
            </a>

            <a href="admin_users.jsp">
                <svg viewBox="0 0 24 24" aria-hidden="true">
                    <circle cx="9" cy="7" r="4" />
                    <path d="M2 21a7 7 0 0 1 14 0M16 3q8 4 0 8M17 14q5 1 5 7" />
                </svg>
                Người dùng
            </a>
        </nav>

        <footer>
            HomeFix Admin<br>
            <small>Dữ liệu mẫu</small>
        </footer>
    </aside>


    <%-- Thanh phía trên --%>
    <header>
        <span>Quản trị / <b>Dịch vụ</b></span>

        <i>QT</i>

        <div>
            <b>Quản trị viên</b><br>
            admin@homefix.vn
        </div>
    </header>


    <%-- Nội dung trang --%>
    <main>

        <%-- Tiêu đề và nút thêm dịch vụ --%>
        <div class="bar">
            <div>
                <h1>Quản lý dịch vụ</h1>
                <p>Quản lý nhóm dịch vụ, giá công và thời lượng dự kiến.</p>
            </div>

            <c:if test="${not empty selectedCategory}">
                <form action="${pageContext.request.contextPath}/admin/services"
                      method="post">

                    <input type="hidden" name="action" value="addService">

                    <input type="hidden"
                           name="categoryId"
                           value="${selectedCategory.categoryId}">

                    <input type="text"
                           name="serviceName"
                           placeholder="Tên dịch vụ"
                           required>

                    <input type="number"
                           name="unitPrice"
                           placeholder="Giá công"
                           min="0"
                           step="0.01"
                           required>

                    <input type="number"
                           name="estimatedDuration"
                           placeholder="Thời lượng (phút)"
                           min="1"
                           required>

                    <button class="primary" type="submit">
                        ＋ Thêm dịch vụ
                    </button>
                </form>
            </c:if>

        </div>


        <div class="layout">

            <%-- Cột bên trái: nhóm dịch vụ --%>
            <section>
                <div class="toolbar">
                    <h2>Nhóm dịch vụ</h2>

                    <form action="${pageContext.request.contextPath}/admin/services"
                          method="post">

                        <input type="hidden" name="action" value="addCategory">

                        <input type="text"
                               name="categoryName"
                               placeholder="Tên nhóm dịch vụ"
                               required>

                        <button type="submit">
                            ＋ Thêm
                        </button>
                    </form>

                        <input type="text"
                               name="categoryName"
                               placeholder="Tên nhóm dịch vụ"
                               required>

                        <button type="submit">
                            ＋ Thêm
                        </button>
                    </form>
                </div>

                <div id="groups">
                    <c:forEach var="category" items="${categories}">
                        <a class="category-link"
                           href="${pageContext.request.contextPath}/admin/services?categoryId=${category.categoryId}">
                            <c:out value="${category.categoryName}" />
                        </a>
                    </c:forEach>
                </div>

                <p id="stats"></p>
            </section>


            <%-- Cột bên phải: danh sách dịch vụ --%>
            <section>
                <div class="toolbar">
                    <h2 id="selected">
                        <c:out value="${selectedCategory.categoryName}" />
                    </h2>
                    <div id="tools"></div>

                    <input
                        type="search"
                        id="query"
                        placeholder="Tìm kiếm dịch vụ"
                        aria-label="Tìm kiếm dịch vụ"
                    >
                </div>

                <div class="scroll">
                    <table class="numeric">
                        <thead>
                            <tr>
                                <th>Tên dịch vụ</th>
                                <th>Giá công</th>
                                <th>Thời lượng</th>
                                <th>Thao tác</th>
                            </tr>
                        </thead>

                        <tbody id="rows">
                            <c:forEach var="service" items="${selectedCategory.services}">
                                <tr>
                                    <td>
                                        <c:out value="${service.serviceName}" />
                                    </td>

                                    <td>
                                        ${service.unitPrice} đ
                                    </td>

                                    <td>
                                        ${service.estimatedDuration} phút
                                    </td>

                                    <td>
                                        <%-- Nút sửa và xóa sẽ làm sau --%>
                                    </td>
                                </tr>
                            </c:forEach>
                        </tbody>
                    </table>
                </div>

                <p id="count"></p>
            </section>

        </div>
    </main>


    <%-- Hộp thoại thêm, sửa, xóa --%>
    <dialog aria-labelledby="title">
        <form id="form"></form>
    </dialog>

    <%-- Thông báo sau khi thao tác --%>
    <div id="toast" role="status"></div>

</body>
</html>