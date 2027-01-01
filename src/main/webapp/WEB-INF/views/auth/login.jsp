<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- trang đăng nhập dùng chung cho khách, thợ và admin
     LoginServlet gửi về 2 thuộc tính khi đăng nhập sai:
     message: câu báo lỗi, email: email người dùng vừa nhập --%>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Đăng nhập - HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="<c:url value='/assets/css/main.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/auth.css'/>">
    <script src="<c:url value='/assets/js/login.js'/>" defer></script>
</head>
<body>
<div id="login">
    <a class="logo" href="<c:url value='/'/>">
        <img src="<c:url value='/assets/images/icons/logo.svg'/>" alt="">
        HomeFix
    </a>

    <main>
        <div class="login_form">
            <h1>Đăng nhập</h1>

            <%-- chỉ hiện khi đăng nhập sai --%>
            <c:if test="${not empty message}">
                <p class="error"><c:out value="${message}"/></p>
            </c:if>

            <form action="<c:url value='/login'/>" method="post">
                <c:if test="${param.next eq 'order' or param.next eq 'orders'}">
                    <input type="hidden" name="next" value="<c:out value='${param.next}'/>">
                </c:if>
                <c:if test="${param.next eq 'order' and not empty param.serviceId}">
                    <input type="hidden" name="serviceId" value="<c:out value='${param.serviceId}'/>">
                </c:if>
                <label for="email">Email</label>
                <input type="email" id="email" class="text_input icon_mail" name="email" placeholder="Nhập email của bạn"
                        value="<c:out value='${email}'/>" required autofocus>

                <label for="password">Mật khẩu</label>
                <div class="password_box">
                    <input type="password" id="password" class="text_input icon_lock" name="password" placeholder="Nhập mật khẩu" required>
                    <button type="button" id="show_password" title="Hiện mật khẩu">
                        <img src="<c:url value='/assets/images/icons/eye.svg'/>" alt="">
                    </button>
                </div>

                <input type="submit" class="button blue" value="Đăng nhập">
            </form>

            <p class="register">Chưa có tài khoản? <a href="<c:url value='/register'/>">Đăng ký</a></p>
        </div>

        <img class="login_photo" src="<c:url value='/assets/images/dang-nhap.jpg'/>"
             alt="Thợ HomeFix đang vệ sinh máy lạnh">
    </main>
</div>
</body>
</html>
