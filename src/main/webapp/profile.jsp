<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- trang hồ sơ cá nhân dùng chung cho khách hàng và kỹ thuật viên
     chuyển tab bằng tham số ?tab=... trên URL để code đơn giản, không cần JS ẩn/hiện --%>
<c:set var="acc" value="${sessionScope.account}"/>
<c:set var="tab" value="${empty param.tab ? 'info' : param.tab}"/>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Hồ sơ cá nhân - HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css">
    <link rel="stylesheet" href="<c:url value='/css/main.css'/>">
    <link rel="stylesheet" href="<c:url value='/css/profile.css'/>">
</head>
<body>

<header>
    <a class="logo" href="<c:url value='/'/>">
        <img src="<c:url value='/images/icons/logo.svg'/>" alt="">
        HomeFix
    </a>
    <nav id="menu">
        <c:if test="${acc.role == 'TECHNICIAN'}">
            <a href="<c:url value='/technician/orders'/>">Nhận đơn</a>
            <a href="<c:url value='/technician/my-orders'/>">Đơn của tôi</a>
            <a href="<c:url value='/technician/wallet'/>">Ví</a>
        </c:if>
        <c:if test="${acc.role == 'CUSTOMER'}">
            <a href="<c:url value='/services'/>">Dịch vụ</a>
            <a href="<c:url value='/customer/orders'/>">Đơn của tôi</a>
        </c:if>
        <div class="account">
            <a href="<c:url value='/profile'/>">Hồ sơ</a>
            <a href="<c:url value='/logout'/>">Đăng xuất</a>
        </div>
    </nav>
</header>

<main>
    <c:if test="${not empty message}">
        <p class="notice"><c:out value="${message}"/></p>
    </c:if>
    <c:if test="${not empty error}">
        <p class="error"><c:out value="${error}"/></p>
    </c:if>

    <%-- khung tên người dùng và nút bật/tắt sẵn sàng của thợ --%>
    <div class="summary">
        <div>
            <h1><c:out value="${acc.user.fullName}"/></h1>
            <p>
                <c:out value="${acc.email}"/> &bull;
                ${acc.role == 'TECHNICIAN' ? 'Kỹ thuật viên' : 'Khách hàng'}
            </p>
        </div>

        <c:if test="${acc.role == 'TECHNICIAN'}">
            <div class="availability">
                <c:choose>
                    <c:when test="${technician.availabilityStatus == 'AVAILABLE'}">
                        <span class="badge ok">Đang sẵn sàng</span>
                    </c:when>
                    <c:otherwise>
                        <span class="badge off">Đang nghỉ</span>
                    </c:otherwise>
                </c:choose>

                <form action="<c:url value='/profile'/>" method="post">
                    <input type="hidden" name="action" value="availability">
                    <button type="submit" class="button dark">
                        ${technician.availabilityStatus == 'AVAILABLE' ? 'Tắt sẵn sàng' : 'Bật sẵn sàng'}
                    </button>
                </form>
            </div>
        </c:if>
    </div>

    <%-- thanh chọn tab --%>
    <nav class="tabs">
        <a class="${tab == 'info' ? 'active' : ''}" href="<c:url value='/profile?tab=info'/>">Thông tin</a>
        <a class="${tab == 'password' ? 'active' : ''}" href="<c:url value='/profile?tab=password'/>">Mật khẩu</a>

        <c:if test="${acc.role == 'CUSTOMER'}">
            <a class="${tab == 'address' ? 'active' : ''}" href="<c:url value='/profile?tab=address'/>">Địa chỉ đã lưu</a>
        </c:if>

        <c:if test="${acc.role == 'TECHNICIAN'}">
            <a class="${tab == 'qualification' ? 'active' : ''}" href="<c:url value='/profile?tab=qualification'/>">Hồ sơ chuyên môn</a>
            <a class="${tab == 'location' ? 'active' : ''}" href="<c:url value='/profile?tab=location'/>">Vị trí cơ sở</a>
        </c:if>
    </nav>

    <c:choose>
        <%-- tab đổi mật khẩu --%>
        <c:when test="${tab == 'password'}">
            <section class="card">
                <h2>Đổi mật khẩu</h2>
                <form action="<c:url value='/profile'/>" method="post">
                    <input type="hidden" name="action" value="password">

                    <label for="oldPassword">Mật khẩu hiện tại</label>
                    <input type="password" id="oldPassword" name="oldPassword" required>

                    <div class="two_cols">
                        <div>
                            <label for="newPassword">Mật khẩu mới</label>
                            <input type="password" id="newPassword" name="newPassword" minlength="6" required>
                        </div>
                        <div>
                            <label for="confirmPassword">Nhập lại mật khẩu mới</label>
                            <input type="password" id="confirmPassword" name="confirmPassword" minlength="6" required>
                        </div>
                    </div>

                    <input type="submit" class="button blue" value="Cập nhật mật khẩu">
                </form>
            </section>
        </c:when>

        <%-- tab địa chỉ đã lưu của khách hàng --%>
        <c:when test="${tab == 'address' && acc.role == 'CUSTOMER'}">
            <section class="card">
                <h2>Địa chỉ đã lưu</h2>

                <c:if test="${not empty customer.addresses}">
                    <table>
                        <tr>
                            <th>Địa chỉ</th>
                            <th>Tọa độ</th>
                            <th></th>
                        </tr>
                        <c:forEach var="addr" items="${customer.addresses}" varStatus="st">
                            <tr>
                                <td><c:out value="${addr.address}"/></td>
                                <td>${addr.latitude}, ${addr.longitude}</td>
                                <td>
                                    <form action="<c:url value='/profile'/>" method="post">
                                        <input type="hidden" name="action" value="address">
                                        <input type="hidden" name="subAction" value="delete">
                                        <input type="hidden" name="index" value="${st.index}">
                                        <button type="submit" class="delete_btn">Xóa</button>
                                    </form>
                                </td>
                            </tr>
                        </c:forEach>
                    </table>
                </c:if>

                <h3>Thêm địa chỉ mới</h3>
                <form action="<c:url value='/profile'/>" method="post">
                    <input type="hidden" name="action" value="address">
                    <input type="hidden" id="latitude" name="latitude">
                    <input type="hidden" id="longitude" name="longitude">

                    <label for="address">Địa chỉ cụ thể</label>
                    <input type="text" id="address" name="address"
                           placeholder="Ví dụ: 12 Lê Lợi, Quận 1, TP.HCM" required>

                    <label>Bấm lên bản đồ để ghim vị trí nhà</label>
                    <div id="map"></div>
                    <small class="hint">Hệ thống dùng tọa độ này để tìm thợ ở gần bạn.</small>

                    <input type="submit" class="button blue" value="Thêm địa chỉ">
                </form>
            </section>
        </c:when>

        <%-- tab hồ sơ chuyên môn của thợ --%>
        <c:when test="${tab == 'qualification' && acc.role == 'TECHNICIAN'}">
            <section class="card">
                <h2>Hồ sơ chuyên môn</h2>

                <c:if test="${not empty profiles}">
                    <table>
                        <tr>
                            <th>Nhóm dịch vụ</th>
                            <th>Chứng chỉ</th>
                            <th>Kinh nghiệm</th>
                            <th>Trạng thái</th>
                        </tr>
                        <c:forEach var="p" items="${profiles}">
                            <tr>
                                <td><b><c:out value="${p.serviceCategory.categoryName}"/></b></td>
                                <td><c:out value="${p.certificate}"/></td>
                                <td>${p.experienceYears} năm</td>
                                <td>
                                    <c:choose>
                                        <c:when test="${p.approvalStatus == 'APPROVED'}">
                                            <span class="badge ok">Đã duyệt</span>
                                        </c:when>
                                        <c:when test="${p.approvalStatus == 'REJECTED'}">
                                            <span class="badge reject">Từ chối</span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="badge wait">Chờ duyệt</span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                            </tr>
                        </c:forEach>
                    </table>
                </c:if>

                <h3>Nộp hoặc cập nhật hồ sơ</h3>
                <form action="<c:url value='/profile'/>" method="post">
                    <input type="hidden" name="action" value="qualification">

                    <div class="two_cols">
                        <div>
                            <label for="categoryId">Nhóm dịch vụ</label>
                            <select id="categoryId" name="categoryId" required>
                                <c:forEach var="cat" items="${categories}">
                                    <option value="${cat.categoryId}"><c:out value="${cat.categoryName}"/></option>
                                </c:forEach>
                            </select>
                        </div>
                        <div>
                            <label for="experienceYears">Số năm kinh nghiệm</label>
                            <input type="number" id="experienceYears" name="experienceYears"
                                   min="0" max="50" value="1" required>
                        </div>
                    </div>

                    <label for="certificate">Giấy chứng nhận chuyên môn</label>
                    <input type="text" id="certificate" name="certificate"
                           placeholder="Ví dụ: Chứng chỉ Điện lạnh bậc 3/7" required>

                    <input type="submit" class="button blue" value="Gửi hồ sơ">
                </form>
            </section>
        </c:when>

        <%-- tab vị trí cơ sở của thợ --%>
        <c:when test="${tab == 'location' && acc.role == 'TECHNICIAN'}">
            <section class="card">
                <h2>Vị trí cơ sở</h2>
                <form action="<c:url value='/profile'/>" method="post">
                    <input type="hidden" name="action" value="location">
                    <input type="hidden" id="latitude" name="latitude" value="${technician.baseLocation.latitude}">
                    <input type="hidden" id="longitude" name="longitude" value="${technician.baseLocation.longitude}">

                    <label for="address">Địa chỉ cơ sở xuất phát</label>
                    <input type="text" id="address" name="address"
                           placeholder="Ví dụ: 45 Nguyễn Thông, Quận 3, TP.HCM"
                           value="<c:out value='${technician.baseLocation.address}'/>" required>

                    <label>Bấm lên bản đồ để ghim vị trí cơ sở</label>
                    <div id="map"></div>
                    <small class="hint">Hệ thống tính khoảng cách từ vị trí này tới nhà khách khi điều phối đơn.</small>

                    <input type="submit" class="button blue" value="Lưu vị trí">
                </form>
            </section>
        </c:when>

        <%-- mặc định: tab thông tin cá nhân --%>
        <c:otherwise>
            <section class="card">
                <h2>Thông tin cá nhân</h2>
                <form action="<c:url value='/profile'/>" method="post">
                    <input type="hidden" name="action" value="info">

                    <label>Email</label>
                    <input type="email" value="<c:out value='${acc.email}'/>" disabled>

                    <label for="fullName">Họ và tên</label>
                    <input type="text" id="fullName" name="fullName"
                           value="<c:out value='${acc.user.fullName}'/>" required>

                    <div class="two_cols">
                        <div>
                            <label for="phoneNumber">Số điện thoại</label>
                            <input type="tel" id="phoneNumber" name="phoneNumber"
                                   pattern="[0-9]{9,11}" value="<c:out value='${acc.user.phoneNumber}'/>" required>
                        </div>
                        <div>
                            <label for="nationalId">Số CCCD</label>
                            <input type="text" id="nationalId" name="nationalId"
                                   pattern="[0-9]{9,12}" value="<c:out value='${acc.user.nationalId}'/>">
                        </div>
                    </div>

                    <input type="submit" class="button blue" value="Lưu thay đổi">
                </form>
            </section>
        </c:otherwise>
    </c:choose>
</main>

<jsp:include page="/includes/footer.jsp" />

<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<script src="<c:url value='/js/map.js'/>"></script>
<script>
    initPickerMap();
</script>
</body>
</html>
