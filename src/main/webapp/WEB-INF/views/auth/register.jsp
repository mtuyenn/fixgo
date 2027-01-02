<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- trang đăng ký tài khoản cho khách hàng và kỹ thuật viên
     bố cục 2 cột Desktop đồng bộ với Figma PC. Đăng nhập (login.jsp) --%>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Đăng ký - HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="<c:url value='/assets/css/main.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/auth.css'/>">
    <script src="<c:url value='/assets/js/register.js'/>"></script>
</head>
<body>
<div id="register">
    <a class="logo" href="<c:url value='/'/>">
        <img src="<c:url value='/assets/images/icons/logo.svg'/>" alt="">
        HomeFix
    </a>

    <main>
        <div class="register_form">
            <c:choose>
                <%-- bước 2: nhập mã xác minh 6 số gửi qua email --%>
                <c:when test="${step == 2}">
                    <h1>Xác minh email</h1>
                    <p class="intro">
                        <c:choose>
                            <c:when test="${hasCode}">
                                Mã 6 chữ số đã được gửi tới <b><c:out value="${verifyEmail}"/></b>.
                            </c:when>
                            <c:otherwise>
                                Tài khoản <b><c:out value="${verifyEmail}"/></b> chưa xác minh email. Bấm nút bên dưới để nhận mã 6 số.
                            </c:otherwise>
                        </c:choose>
                    </p>

                    <c:if test="${not empty message}">
                        <p class="notice"><c:out value="${message}"/></p>
                    </c:if>

                    <c:if test="${hasCode}">
                        <form action="<c:url value='/verify'/>" method="post">
                            <label for="code">Mã xác minh</label>
                            <input type="text" id="code" name="code"
                                   class="text_input ${not empty codeError ? 'input_error' : ''}"
                                   placeholder="000000" maxlength="6" pattern="[0-9]{6}" required>

                            <c:if test="${not empty codeError}">
                                <p class="field_error"><c:out value="${codeError}"/></p>
                            </c:if>

                            <p class="countdown">
                                Hiệu lực còn lại:
                                <b id="timer" data-seconds="${remainingSeconds}">05:00</b>
                            </p>

                            <button type="submit" name="action" value="confirm" class="button blue">Xác nhận</button>
                        </form>
                    </c:if>

                    <c:if test="${not hasCode && not empty codeError}">
                        <p class="error"><c:out value="${codeError}"/></p>
                    </c:if>

                    <form action="<c:url value='/verify'/>" method="post">
                        <button type="submit" name="action" value="resend" class="${hasCode ? 'button light' : 'button blue'}">
                            ${hasCode ? 'Gửi lại mã' : 'Gửi mã'}
                        </button>
                    </form>

                    <p class="login_link"><a href="<c:url value='/login'/>">Quay lại đăng nhập</a></p>
                </c:when>

                <%-- bước 1: nhập thông tin tài khoản --%>
                <c:otherwise>
                    <h1>Đăng ký</h1>
                    <p class="intro">Tạo tài khoản cho khách hàng hoặc kỹ thuật viên.</p>

                    <c:if test="${not empty error}">
                        <p class="error"><c:out value="${error}"/></p>
                    </c:if>

                    <form action="<c:url value='/register'/>" method="post">
                        <div class="roles">
                            <label>
                                <input type="radio" name="role" value="CUSTOMER"
                                       ${empty param.role || param.role == 'CUSTOMER' ? 'checked' : ''}>
                                Khách hàng
                            </label>
                            <label>
                                <input type="radio" name="role" value="TECHNICIAN"
                                       ${param.role == 'TECHNICIAN' ? 'checked' : ''}>
                                Kỹ thuật viên
                            </label>
                        </div>

                        <label for="fullName">Họ và tên</label>
                        <input type="text" id="fullName" name="fullName" class="text_input"
                               placeholder="Nhập họ và tên" value="<c:out value='${param.fullName}'/>" required>

                        <div class="two_cols">
                            <div>
                                <label for="phoneNumber">Số điện thoại</label>
                                <input type="tel" id="phoneNumber" name="phoneNumber" class="text_input"
                                       placeholder="10 chữ số" pattern="[0-9]{10}" maxlength="10"
                                       value="<c:out value='${param.phoneNumber}'/>" required>
                            </div>
                            <div>
                                <label for="nationalId">Số CCCD</label>
                                <input type="text" id="nationalId" name="nationalId" class="text_input"
                                       placeholder="12 chữ số" pattern="[0-9]{12}" maxlength="12"
                                       value="<c:out value='${param.nationalId}'/>">
                            </div>
                        </div>

                        <label for="email">Email</label>
                        <input type="email" id="email" name="email" class="text_input icon_mail"
                               placeholder="Nhập email của bạn" value="<c:out value='${param.email}'/>" required>

                        <div class="two_cols">
                            <div>
                                <label for="password">Mật khẩu</label>
                                <input type="password" id="password" name="password" class="text_input icon_lock"
                                       placeholder="Từ 6 ký tự" minlength="6" required>
                            </div>
                            <div>
                                <label for="confirmPassword">Nhập lại mật khẩu</label>
                                <input type="password" id="confirmPassword" name="confirmPassword" class="text_input icon_lock"
                                       placeholder="Nhập lại" minlength="6" required>
                            </div>
                        </div>

                        <input type="submit" class="button blue" value="Đăng ký">
                    </form>

                    <p class="login_link">Đã có tài khoản? <a href="<c:url value='/login'/>">Đăng nhập</a></p>
                </c:otherwise>
            </c:choose>
        </div>

        <img class="register_photo" src="<c:url value='/assets/images/dang-nhap.jpg'/>"
             alt="Thợ HomeFix đang vệ sinh máy lạnh">
    </main>
</div>
</body>
</html>
