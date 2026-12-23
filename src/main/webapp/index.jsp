<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>HomeFix - Đặt thợ sửa chữa tại nhà</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="<c:url value='/css/main.css'/>">
    <link rel="stylesheet" href="<c:url value='/css/home.css'/>">
    <script src="<c:url value='/js/main.js'/>"></script>
</head>
<body>
<%-- Dùng menu khách hàng khi đã đăng nhập bằng tài khoản khách. --%>
<c:choose>
    <c:when test="${sessionScope.account.role eq 'CUSTOMER'}">
        <jsp:include page="/includes/customer-header.jsp" />
    </c:when>
    <c:otherwise>
        <jsp:include page="/includes/header.jsp" />
    </c:otherwise>
</c:choose>

<main>
    <!-- mở đầu: ảnh căn phòng có gắn giá -->
    <section class="section hero">
        <h1>Nhà có gì hỏng,<br>HomeFix có thợ sửa</h1>

        <div class="room">
            <img class="only-pc" src="<c:url value='/images/hero.jpg'/>"
                 alt="Phòng khách có máy lạnh, đèn trần và ổ cắm">
            <img class="only-mobile" src="<c:url value='/images/hero-mobile.jpg'/>"
                 alt="Phòng khách có máy lạnh và đèn trần">
            <!-- đường nối từ món đồ tới nhãn giá -->
            <img class="lines only-pc" src="<c:url value='/images/hero-lines.svg'/>" alt="">
            <img class="lines only-mobile" src="<c:url value='/images/hero-lines-mobile.svg'/>" alt="">

            <p class="price_tag tag_air">Vệ sinh máy lạnh <b>150.000 đ</b></p>
            <p class="price_tag tag_lamp">Lắp đèn <b>100.000 đ</b></p>
            <p class="price_tag tag_socket only-pc">Thay ổ cắm, công tắc <b>80.000 đ</b></p>
        </div>

        <%-- OrderServlet mở order_form.jsp khi action=new. --%>
        <c:url var="bookingUrl" value="/login">
            <c:param name="next" value="order" />
        </c:url>

        <c:if test="${not empty sessionScope.account
        and sessionScope.account.role eq 'CUSTOMER'}">
            <c:url var="bookingUrl" value="/customer/orders">
                <c:param name="action" value="new" />
            </c:url>
        </c:if>
        <div class="booking">
            <a class="booking_link" href="${bookingUrl}">
                <img src="<c:url value='/images/icons/search.svg'/>" alt="">
                Cần sửa gì?
                <b>Chọn dịch vụ</b>
            </a>
            <a class="booking_link" href="${bookingUrl}">
                <img src="<c:url value='/images/icons/pin.svg'/>" alt="">
                Ở đâu?
                <b>Chọn địa chỉ</b>
            </a>
            <a class="booking_link" href="${bookingUrl}">
                <img src="<c:url value='/images/icons/clock.svg'/>" alt="">
                Khi nào?
                <b>Chọn thời gian</b>
            </a>
            <a class="button blue" href="${bookingUrl}">Tìm thợ</a>
        </div>
    </section>

    <!-- Các nhóm dịch vụ -->
    <section class="section" id="gia-cong">
        <h2>Dịch vụ tại nhà</h2>

        <c:if test="${empty categories}">
            <p class="note">Hiện chưa có nhóm dịch vụ nào.</p>
        </c:if>

        <div class="service_list">
            <button type="button" id="previous_group" hidden></button>
            <div class="groups" id="groups">
                <c:forEach var="category" items="${categories}">
                    <c:url var="serviceUrl" value="/services">
                        <c:param name="categoryId" value="${category.categoryId}" />
                    </c:url>

                    <a class="group" href="${serviceUrl}">
                        <c:if test="${not empty category.imageName}">
                            <c:url var="imageUrl" value="/images/${category.imageName}" />
                            <img src="<c:out value='${imageUrl}'/>" alt="">
                        </c:if>

                        <h3><c:out value="${category.categoryName}" /></h3>
                        <p><c:out value="${category.description}" /></p>
                        <span>Tìm hiểu thêm</span>
                    </a>
                </c:forEach>
            </div>
            <button type="button" id="next_group" hidden></button>
        </div>
    </section>

    <!-- ví dụ một báo giá, hai nút chỉ để minh họa -->
    <section class="section">
        <h2>Bạn đồng ý giá,<br>thợ mới bắt đầu sửa</h2>
        <p class="note only-mobile">Thợ gửi báo giá ngay trên đơn của bạn. Thấy không hợp lý thì từ chối, đơn được hủy.</p>

        <div class="quote">
            <img src="<c:url value='/images/tho-khoan.jpg'/>" alt="Thợ điện đang khoan tường">
            <div class="quote_card">
                <h3>Báo giá vật tư</h3>
                <small>Thay ổ cắm, công tắc</small>
                <ul>
                    <li><b>80.000 đ</b>Tiền công</li>
                    <li><b>65.000 đ</b>Ổ cắm đôi, 1 cái</li>
                    <li class="total"><b>145.000 đ</b>Tổng cộng</li>
                </ul>
                <span class="button light">Từ chối</span>
                <span class="button blue">Duyệt báo giá</span>
            </div>
        </div>
    </section>

    <!-- cam kết -->
    <section class="section" id="cam-ket">
        <div class="promise">
            <h2>HomeFix cam kết <br class="only-mobile">với bạn</h2>
            <div class="promise_item">
                <img src="<c:url value='/images/icons/nhanh-gon.svg'/>" alt="">
                <h3>Đặt thợ nhanh gọn</h3>
                <p>Chọn dịch vụ, ghim vị trí nhà, đặt ngay hoặc hẹn giờ.</p>
            </div>
            <div class="promise_item">
                <img src="<c:url value='/images/icons/minh-bach.svg'/>" alt="">
                <h3>Giá cả minh bạch</h3>
                <p>Giá công chốt khi đặt, vật tư bạn duyệt rồi mới thay.</p>
            </div>
            <div class="promise_item">
                <img src="<c:url value='/images/icons/du-viec.svg'/>" alt="">
                <h3>Sửa đủ việc trong nhà</h3>
                <p>Từ máy lạnh, điện nước đến đồ gia dụng, HomeFix giúp bạn tìm thợ phù hợp.</p>
            </div>
            <div class="promise_item">
                <img src="<c:url value='/images/icons/tho-duyet.svg'/>" alt="">
                <h3>Thợ đã được duyệt</h3>
                <p>Có chứng chỉ, kinh nghiệm đúng nhóm chuyên môn.</p>
            </div>
        </div>
    </section>

    <!-- hỏi đáp -->
    <section class="section faq" id="hoi-dap">
        <img src="<c:url value='/images/khach-hang.jpg'/>" alt="Khách gọi điện đặt thợ tại nhà">
        <div>
            <h2>Lần đầu đặt thợ qua HomeFix?</h2>

            <details name="faq" open>
                <summary>Tôi hẹn thợ sau giờ làm được không?</summary>
                <p>Được chứ. Bạn chọn giờ nào tiện cho mình, HomeFix sẽ tìm thợ rảnh vào giờ đó.</p>
            </details>

            <details name="faq">
                <summary>Tôi xem giá trước khi đặt ở đâu?</summary>
                <p>Bạn vào <a href="<c:url value='/services'/>">bảng giá dịch vụ</a> để xem tiền công.
                    Nếu cần thay linh kiện, thợ sẽ báo riêng khoản này và chỉ thay khi bạn đồng ý.</p>
            </details>

            <details name="faq">
                <summary>Ai sẽ đến nhà sửa cho tôi?</summary>
                <p>Nếu bạn cần sửa máy lạnh, HomeFix sẽ tìm thợ điện lạnh gần nhà bạn.
                    Dù bạn đặt dịch vụ nào, chúng tôi cũng kiểm tra chứng chỉ và kinh nghiệm của thợ trước khi mời họ nhận việc.</p>
            </details>

            <details name="faq">
                <summary>Lỡ bận, tôi hủy lịch được không?</summary>
                <p>Nếu thợ chưa lên đường, bạn vẫn có thể hủy đơn và đặt lại vào hôm khác.</p>
            </details>

            <details name="faq">
                <summary>Nếu thợ trễ hẹn thì sao?</summary>
                <p>Nếu đã quá giờ hẹn 30 phút mà thợ vẫn chưa lên đường, HomeFix sẽ tự hủy đơn.
                    Bạn có thể đặt lại vào lúc thuận tiện.</p>
            </details>
        </div>
    </section>

    <!-- mời thợ đăng ký -->
    <section class="section" id="danh-cho-tho">
        <div class="join">
            <img src="<c:url value='/images/tho-dien.jpg'/>" alt="Thợ điện đang làm việc">
            <div>
                <h2>Bạn muốn nhận thêm việc gần nhà?</h2>
                <p>Tham gia đội thợ HomeFix để chọn việc theo lịch của mình.</p>
                <a class="button white" href="<c:url value='/register'/>">Đăng ký làm thợ <span aria-hidden="true">→</span></a>
            </div>
        </div>
    </section>
</main>

<jsp:include page="/includes/footer.jsp" />
</body>
</html>
