<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- footer dùng chung cho mọi trang: <jsp:include page="/includes/footer.jsp" /> --%>
<footer>
    <div class="footer_inner">
        <div class="footer_about">
            <a class="logo" href="<c:url value='/'/>">
                <img src="<c:url value='/images/icons/logo.svg'/>" alt="">
                HomeFix
            </a>
            <p>Website đặt thợ sửa chữa tại nhà, tự động tìm thợ phù hợp ở gần bạn.<br>
                Công ty TNHH Đầu tư và phát triển 1 thành viên<br>
                Địa chỉ: Số 1 VVN<br>
                Số điện thoại: 0936 363 636<br>
                Email: fixgo36@gmail.com</p>
        </div>

        <div class="footer_links">
            <div>
                <b>Dịch vụ</b>
                <a href="<c:url value='/services'/>">Sửa chữa/lắp đặt Điện lạnh</a>
                <a href="<c:url value='/services'/>">Sửa chữa điện dân dụng</a>
                <a href="<c:url value='/services'/>">Sửa chữa hệ thống nước</a>
                <a href="<c:url value='/services'/>">Sửa chữa đồ gia dụng</a>
                <a href="<c:url value='/services'/>">Sửa chữa đồ gỗ</a>
                <a href="<c:url value='/services'/>">Dọn dẹp vệ sinh</a>
            </div>
            <div>
                <b>HomeFix</b>
                <a href="<c:url value='/#gia-cong'/>">Giá công</a>
                <a href="<c:url value='/#cam-ket'/>">Cam kết</a>
                <a href="<c:url value='/#hoi-dap'/>">Hỏi đáp</a>
            </div>
            <div>
                <b>Tài khoản</b>
                <a href="<c:url value='/login'/>">Đăng nhập</a>
                <a href="<c:url value='/register'/>">Đăng ký</a>
                <a href="<c:url value='/register'/>">Đăng ký làm thợ</a>
            </div>
        </div>

        <div class="social">
            <div>
                <b>Kết nối với chúng tôi</b>
                <%-- thay # bằng link trang thật của nhóm --%>
                <a href="#" aria-label="Facebook"><img src="<c:url value='/images/icons/facebook.svg'/>" alt=""></a>
                <a href="#" aria-label="Instagram"><img src="<c:url value='/images/icons/instagram.svg'/>" alt=""></a>
                <a href="#" aria-label="Twitter"><img src="<c:url value='/images/icons/twitter.svg'/>" alt=""></a>
                <a href="#" aria-label="YouTube"><img src="<c:url value='/images/icons/youtube.svg'/>" alt=""></a>
            </div>
        </div>
    </div>
</footer>
