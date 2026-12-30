<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:if test="${empty requestScope.myOrdersPage}">
    <c:redirect url="/technician/my-orders"/>
</c:if>
<fmt:setLocale value="vi_VN"/>
<%-- trang Đơn của tôi cho kỹ thuật viên (UC13):
     PC 4 (Đã nhận đơn), PC 5 (Đang tới nhà khách), ghép parts/quotation_form.jsp của TV 1 và Hoàn thành đơn --%>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Đơn của tôi - HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css">
    <link rel="stylesheet" href="<c:url value='/css/main.css'/>">
    <link rel="stylesheet" href="<c:url value='/css/quotation.css'/>">
    <link rel="stylesheet" href="<c:url value='/css/my_orders.css'/>">
</head>
<body>

<%-- đầu trang thợ cao 80px chuẩn Figma Desktop --%>
<div class="header_bar">
    <header class="tech_header">
        <div class="header_left">
            <a class="logo" href="<c:url value='/'/>">
                <img src="<c:url value='/images/icons/logo.svg'/>" alt="">
                HomeFix
            </a>
            <nav class="tech_nav">
                <a href="<c:url value='/technician/orders'/>">Nhận đơn</a>
                <a class="active" href="<c:url value='/technician/my-orders'/>">Đơn của tôi</a>
                <a href="<c:url value='/technician/wallet'/>">Ví</a>
                <a href="<c:url value='/profile'/>">Hồ sơ</a>
            </nav>
        </div>

        <div class="header_right">
            <form class="ready_form" action="<c:url value='/profile'/>" method="post">
                <input type="hidden" name="action" value="availability">
                <input type="hidden" name="returnTo" value="my-orders">
                <c:if test="${not empty order}">
                    <input type="hidden" name="orderId" value="${order.serviceOrderId}">
                </c:if>
                <span>${technicianReady ? 'Đang sẵn sàng' : 'Đang nghỉ'}</span>
                <button type="submit"
                        class="switch_btn ${technicianReady ? 'on' : ''}"
                        title="Bật hoặc tắt trạng thái sẵn sàng"
                        ${not technicianReady and not canToggleReady ? 'disabled' : ''}>
                    <span class="knob"></span>
                </button>
            </form>

            <a class="wallet_pill" href="<c:url value='/technician/wallet'/>">
                <img src="<c:url value='/images/icons/wallet.svg'/>" alt="">
                <span><fmt:formatNumber value="${walletBalance}" maxFractionDigits="0"/> đ</span>
            </a>

            <a class="tech_avatar" href="<c:url value='/profile'/>" title="Hồ sơ cá nhân">
                <c:out value="${techInitial}"/>
            </a>

            <a class="logout_link" href="<c:url value='/logout'/>">Đăng xuất</a>
        </div>
    </header>
</div>

<%-- thanh chọn nhanh khi thợ có từ 2 đơn trở lên --%>
<c:if test="${fn:length(orders) > 1}">
    <div class="order_switcher">
        <div class="switcher_inner">
            <span class="switcher_label">Đơn của bạn:</span>
            <c:forEach var="item" items="${orders}">
                <c:set var="st" value="${item.processing.processingStatus}"/>
                <c:url var="itemUrl" value="/technician/my-orders">
                    <c:param name="orderId" value="${item.serviceOrderId}"/>
                </c:url>
                <a class="order_pill ${not empty order && order.serviceOrderId == item.serviceOrderId ? 'active' : ''}"
                   href="${itemUrl}">
                    #${item.serviceOrderId} &bull;
                    <c:choose>
                        <c:when test="${st == 'ACCEPTED'}">Đã nhận</c:when>
                        <c:when test="${st == 'ON_THE_WAY'}">Đang tới</c:when>
                        <c:when test="${st == 'IN_PROGRESS'}">Đang sửa</c:when>
                        <c:when test="${st == 'COMPLETED'}">Hoàn thành</c:when>
                        <c:otherwise>Đã hủy</c:otherwise>
                    </c:choose>
                </a>
            </c:forEach>
        </div>
    </div>
</c:if>

<c:choose>
    <%-- chưa nhận đơn nào --%>
    <c:when test="${empty orders || empty order}">
        <main class="workspace">
            <c:if test="${not empty message}">
                <p class="notice"><c:out value="${message}"/></p>
            </c:if>
            <c:if test="${not empty error}">
                <p class="error"><c:out value="${error}"/></p>
            </c:if>

            <section class="empty_card">
                <h2>Bạn chưa nhận đơn dịch vụ nào</h2>
                <p>Hãy sang trang Nhận đơn để bật Sẵn sàng và nhận các đơn dịch vụ quanh vị trí của bạn.</p>
                <a class="button blue" href="<c:url value='/technician/orders'/>">Sang trang Nhận đơn</a>
            </section>
        </main>
    </c:when>

    <c:otherwise>
        <c:set var="status" value="${order.processing.processingStatus}"/>
        <c:set var="showMapStage" value="${status == 'ACCEPTED' || (status == 'ON_THE_WAY' && not quoteMode && empty quotation)}"/>

        <c:choose>
            <%-- PC 4. Đã nhận đơn & PC 5. Đang tới nhà khách: bản đồ toàn màn hình + thẻ nổi 440px bên trái --%>
            <c:when test="${showMapStage}">
                <section class="map_stage">
                    <div id="customer_map"
                         data-lat="${order.serviceLocation.latitude}"
                         data-lng="${order.serviceLocation.longitude}"
                         data-address="<c:out value='${order.serviceLocation.address}'/>"
                         data-base-lat="${not empty techLocation ? techLocation.latitude : ''}"
                         data-base-lng="${not empty techLocation ? techLocation.longitude : ''}"
                         data-distance="<c:out value='${distanceText}'/>"></div>

                    <c:if test="${not empty message || not empty error}">
                        <div class="toast_wrap">
                            <c:if test="${not empty message}">
                                <p class="notice"><c:out value="${message}"/></p>
                            </c:if>
                            <c:if test="${not empty error}">
                                <p class="error"><c:out value="${error}"/></p>
                            </c:if>
                        </div>
                    </c:if>

                    <div class="floating_card">
                        <%-- thanh tiến độ 4 vạch: Nhận | Đi | Báo giá | Sửa --%>
                        <div class="step_bars">
                            <div class="step_col done ${status == 'ACCEPTED' ? 'current' : ''}">
                                <span class="bar"></span>
                                <small>Nhận</small>
                            </div>
                            <div class="step_col ${status == 'ON_THE_WAY' ? 'done current' : ''}">
                                <span class="bar"></span>
                                <small>Đi</small>
                            </div>
                            <div class="step_col">
                                <span class="bar"></span>
                                <small>Báo giá</small>
                            </div>
                            <div class="step_col">
                                <span class="bar"></span>
                                <small>Sửa</small>
                            </div>
                        </div>

                        <c:choose>
                            <%-- PC 4: Đã nhận đơn --%>
                            <c:when test="${status == 'ACCEPTED'}">
                                <div class="card_heading">
                                    <h2>Bạn đã nhận đơn</h2>
                                    <p>
                                        <c:choose>
                                            <c:when test="${not empty startDeadlineText}">
                                                Đi trước ${startDeadlineText}, quá giờ đơn tự hủy.
                                            </c:when>
                                            <c:otherwise>
                                                Hãy xuất phát đúng giờ hẹn để tránh đơn tự hủy.
                                            </c:otherwise>
                                        </c:choose>
                                    </p>
                                </div>

                                <hr class="divider">

                                <div class="customer_row">
                                    <div class="avatar_circle"><c:out value="${customerInitial}"/></div>
                                    <div class="customer_info">
                                        <b><c:out value="${order.customer.fullName}"/></b>
                                        <small>Khách hàng</small>
                                    </div>
                                    <a class="call_btn" href="tel:${order.customer.phoneNumber}" title="Gọi khách hàng">
                                        <img src="<c:url value='/images/icons/phone.svg'/>" alt="Gọi">
                                    </a>
                                </div>

                                <div class="meta_row">
                                    <img src="<c:url value='/images/icons/pin.svg'/>" alt="">
                                    <div>
                                        <b><c:out value="${order.serviceLocation.address}"/></b>
                                        <small>
                                            <c:choose>
                                                <c:when test="${not empty distanceText}">
                                                    Cách ${usingLiveGps ? 'vị trí' : 'cơ sở'} của bạn ${distanceText}
                                                </c:when>
                                                <c:otherwise>Địa chỉ sửa chữa tại nhà</c:otherwise>
                                            </c:choose>
                                        </small>
                                    </div>
                                </div>

                                <div class="meta_row">
                                    <img src="<c:url value='/images/icons/wrench.svg'/>" alt="">
                                    <div>
                                        <b><c:out value="${serviceSummary}"/></b>
                                        <small>Tiền công <fmt:formatNumber value="${laborCost}" maxFractionDigits="0"/> đ</small>
                                    </div>
                                </div>

                                <c:if test="${not empty order.description}">
                                    <p class="issue_box"><c:out value="${order.description}"/></p>
                                </c:if>

                                <form action="<c:url value='/technician/my-orders'/>" method="post">
                                    <input type="hidden" name="action" value="start">
                                    <input type="hidden" name="orderId" value="${order.serviceOrderId}">
                                    <button type="submit" class="button blue action_btn">
                                        <img src="<c:url value='/images/icons/nav-white.svg'/>" alt="">
                                        <span>Bắt đầu đi</span>
                                    </button>
                                </form>
                            </c:when>

                            <%-- PC 5: Đang tới nhà khách --%>
                            <c:otherwise>
                                <div class="card_heading">
                                    <h2><c:out value="${order.serviceLocation.address}"/></h2>
                                    <p>Khách đã biết bạn đang tới.</p>
                                </div>

                                <hr class="divider">

                                <div class="customer_row">
                                    <div class="avatar_circle"><c:out value="${customerInitial}"/></div>
                                    <div class="customer_info">
                                        <b><c:out value="${order.customer.fullName}"/></b>
                                        <small>Khách hàng</small>
                                    </div>
                                    <a class="call_btn" href="tel:${order.customer.phoneNumber}" title="Gọi khách hàng">
                                        <img src="<c:url value='/images/icons/phone.svg'/>" alt="Gọi">
                                    </a>
                                </div>

                                <%-- bấm Đã tới nơi mở phần ghép parts/quotation_form.jsp của TV 1 ngay trong trang --%>
                                <c:url var="arriveUrl" value="/technician/my-orders">
                                    <c:param name="orderId" value="${order.serviceOrderId}"/>
                                    <c:param name="view" value="quote"/>
                                </c:url>
                                <div class="dual_actions">
                                    <a class="button light icon_btn"
                                       target="_blank"
                                       rel="noopener noreferrer"
                                       href="https://www.google.com/maps/dir/?api=1&destination=${order.serviceLocation.latitude},${order.serviceLocation.longitude}">
                                        <img src="<c:url value='/images/icons/nav-blue.svg'/>" alt="">
                                        <span>Chỉ đường</span>
                                    </a>
                                    <a class="button blue icon_btn" href="${arriveUrl}">Đã tới nơi</a>
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </section>
            </c:when>

            <%-- PC 9. Hoàn thành: nền xanh đậm #0B1F44 + thẻ Chi tiết tiền bên phải --%>
            <c:when test="${status == 'COMPLETED'}">
                <c:if test="${not empty message || not empty error}">
                    <div class="flash_bar">
                        <c:if test="${not empty message}">
                            <p class="notice"><c:out value="${message}"/></p>
                        </c:if>
                        <c:if test="${not empty error}">
                            <p class="error"><c:out value="${error}"/></p>
                        </c:if>
                    </div>
                </c:if>

                <section class="completed_stage">
                    <div class="completed_inner">
                        <div class="completed_hero">
                            <div class="done_circle">
                                <img src="<c:url value='/images/icons/check.svg'/>" alt="">
                            </div>
                            <p class="hero_label">Bạn nhận được</p>
                            <h1 class="hero_amount">
                                <fmt:formatNumber value="${netEarning}" maxFractionDigits="0"/> đ
                            </h1>
                            <p class="hero_note">
                                <c:choose>
                                    <c:when test="${not empty invoice && not empty invoice.onlinePayment}">
                                        Khách đã thanh toán xong qua VNPay.
                                    </c:when>
                                    <c:otherwise>
                                        Tiền vào ví khi khách trả xong qua VNPay.
                                    </c:otherwise>
                                </c:choose>
                            </p>
                        </div>

                        <aside class="payout_card">
                            <div class="price_row">
                                <span>Tiền công</span>
                                <b><fmt:formatNumber value="${laborCost}" maxFractionDigits="0"/> đ</b>
                            </div>
                            <div class="price_row">
                                <span>Vật tư</span>
                                <b><fmt:formatNumber value="${materialCost}" maxFractionDigits="0"/> đ</b>
                            </div>
                            <div class="price_row">
                                <span>Hoa hồng 15% tiền công</span>
                                <b>-<fmt:formatNumber value="${commissionFee}" maxFractionDigits="0"/> đ</b>
                            </div>

                            <hr class="divider">

                            <div class="total_row">
                                <b>Bạn nhận</b>
                                <span class="big_total">
                                    <fmt:formatNumber value="${netEarning}" maxFractionDigits="0"/> đ
                                </span>
                            </div>

                            <a class="button blue action_btn" href="<c:url value='/technician/orders'/>">
                                Nhận đơn tiếp
                            </a>
                        </aside>
                    </div>
                </section>
            </c:when>

            <%-- đơn bị hủy hoặc khách từ chối báo giá --%>
            <c:when test="${status == 'CANCELLED'}">
                <main class="workspace">
                    <c:if test="${not empty message}">
                        <p class="notice"><c:out value="${message}"/></p>
                    </c:if>
                    <c:if test="${not empty error}">
                        <p class="error"><c:out value="${error}"/></p>
                    </c:if>

                    <section class="result_card">
                        <h2>
                            ${not empty quotation && quotation.status == 'REJECTED'
                                    ? 'Khách hàng đã từ chối báo giá'
                                    : 'Đơn dịch vụ đã hủy'}
                        </h2>
                        <p class="result_sub">Đơn này đã kết thúc và không phát sinh hóa đơn.</p>

                        <div class="result_box">
                            <div class="price_row">
                                <b>Mã đơn</b>
                                <b>#${order.serviceOrderId}</b>
                            </div>
                            <div class="price_row">
                                <span>Khách hàng</span>
                                <span><c:out value="${order.customer.fullName}"/></span>
                            </div>
                            <div class="price_row">
                                <b>Trạng thái</b>
                                <b class="text_red">
                                    ${not empty quotation && quotation.status == 'REJECTED' ? 'Đã từ chối báo giá' : 'Đã hủy'}
                                </b>
                            </div>
                            <div class="price_row">
                                <span>Hóa đơn</span>
                                <span>Không phát sinh</span>
                            </div>
                        </div>

                        <a class="button blue action_btn" href="<c:url value='/technician/orders'/>">
                            Nhận đơn tiếp
                        </a>
                    </section>
                </main>
            </c:when>

            <%-- Lập báo giá tại nhà (ON_THE_WAY + view=quote) & Đang sửa chữa (IN_PROGRESS):
                 nhúng trực tiếp parts/quotation_form.jsp của TV 1 --%>
            <c:otherwise>
                <main class="workspace">
                    <c:if test="${not empty message}">
                        <p class="notice"><c:out value="${message}"/></p>
                    </c:if>
                    <c:if test="${not empty error}">
                        <p class="error"><c:out value="${error}"/></p>
                    </c:if>

                    <c:choose>
                        <%-- bước khảo sát & lập báo giá (ON_THE_WAY): parts/quotation_form.jsp tự vẽ đủ 2 cột --%>
                        <c:when test="${status == 'ON_THE_WAY'}">
                            <c:url var="backMapUrl" value="/technician/my-orders">
                                <c:param name="orderId" value="${order.serviceOrderId}"/>
                            </c:url>
                            <a class="back_map_link" href="${backMapUrl}">&larr; Quay lại bản đồ đường đi</a>
                            <jsp:include page="/parts/quotation_form.jsp"/>
                        </c:when>

                        <%-- PC 7 & PC 8: bố cục 2 cột chuẩn Figma (cột trái Nội dung 880px + cột phải Tổng tiền 440px) --%>
                        <c:otherwise>
                            <c:set var="isApproved" value="${status == 'IN_PROGRESS' && not empty quotation && quotation.status == 'APPROVED'}"/>

                            <div class="two_col_stage">
                                <section class="main_card">
                                    <div class="main_card_head">
                                        <h2>${isApproved ? 'Khách đã duyệt báo giá' : 'Chờ khách duyệt báo giá'}</h2>
                                        <small><c:out value="${serviceSummary}"/></small>
                                    </div>

                                    <%-- thanh tiến độ 4 vạch: Nhận | Đi | Báo giá | Sửa --%>
                                    <div class="step_bars wide_bars">
                                        <div class="step_col done">
                                            <span class="bar"></span>
                                            <small>Nhận</small>
                                        </div>
                                        <div class="step_col done">
                                            <span class="bar"></span>
                                            <small>Đi</small>
                                        </div>
                                        <div class="step_col done ${not isApproved ? 'current' : ''}">
                                            <span class="bar"></span>
                                            <small>Báo giá</small>
                                        </div>
                                        <div class="step_col ${isApproved ? 'done current' : ''}">
                                            <span class="bar"></span>
                                            <small>Sửa</small>
                                        </div>
                                    </div>

                                    <c:choose>
                                        <c:when test="${isApproved}">
                                            <div class="status_banner approved">
                                                <img src="<c:url value='/images/icons/check.svg'/>" alt="">
                                                <div>
                                                    <b>Bạn có thể bắt đầu sửa</b>
                                                    <p>Sửa xong thì bấm Hoàn thành.</p>
                                                </div>
                                            </div>
                                        </c:when>
                                        <c:otherwise>
                                            <div class="status_banner waiting">
                                                <img src="<c:url value='/images/icons/clock.svg'/>" alt="">
                                                <div>
                                                    <b>
                                                        Đã gửi báo giá
                                                        <c:if test="${not empty quoteTimeText}">lúc ${quoteTimeText}</c:if>
                                                    </b>
                                                    <p>Khách đồng ý thì bạn mới bắt đầu sửa.</p>
                                                </div>
                                            </div>
                                        </c:otherwise>
                                    </c:choose>

                                    <div class="embedded_quote">
                                        <jsp:include page="/parts/quotation_form.jsp"/>
                                    </div>
                                </section>

                                <aside class="summary_card">
                                    <div class="customer_row">
                                        <div class="avatar_circle"><c:out value="${customerInitial}"/></div>
                                        <div class="customer_info">
                                            <b><c:out value="${order.customer.fullName}"/></b>
                                            <small>Khách hàng</small>
                                        </div>
                                        <a class="call_btn" href="tel:${order.customer.phoneNumber}" title="Gọi khách hàng">
                                            <img src="<c:url value='/images/icons/phone.svg'/>" alt="Gọi">
                                        </a>
                                    </div>

                                    <div class="meta_row">
                                        <img src="<c:url value='/images/icons/pin.svg'/>" alt="">
                                        <div>
                                            <b><c:out value="${order.serviceLocation.address}"/></b>
                                            <small>
                                                <c:if test="${not empty distanceText}">
                                                    Cách ${usingLiveGps ? 'vị trí' : 'cơ sở'} của bạn ${distanceText} &bull;
                                                </c:if>
                                                <a class="map_link"
                                                   target="_blank"
                                                   rel="noopener noreferrer"
                                                   href="https://www.google.com/maps/dir/?api=1&destination=${order.serviceLocation.latitude},${order.serviceLocation.longitude}">
                                                    Chỉ đường
                                                </a>
                                            </small>
                                        </div>
                                    </div>

                                    <hr class="divider">

                                    <div class="price_row">
                                        <span>Tiền công đã chốt</span>
                                        <b><fmt:formatNumber value="${laborCost}" maxFractionDigits="0"/> đ</b>
                                    </div>
                                    <div class="price_row">
                                        <span>Vật tư</span>
                                        <b><fmt:formatNumber value="${materialCost}" maxFractionDigits="0"/> đ</b>
                                    </div>
                                    <div class="total_row">
                                        <b>Khách trả</b>
                                        <span class="big_total">
                                            <fmt:formatNumber value="${totalAmount}" maxFractionDigits="0"/> đ
                                        </span>
                                    </div>

                                    <c:choose>
                                        <c:when test="${isApproved}">
                                            <form action="<c:url value='/technician/my-orders'/>" method="post">
                                                <input type="hidden" name="action" value="complete">
                                                <input type="hidden" name="orderId" value="${order.serviceOrderId}">
                                                <button type="submit" class="button blue action_btn">Hoàn thành</button>
                                            </form>
                                        </c:when>
                                        <c:otherwise>
                                            <button type="button" class="button action_btn btn_disabled" disabled>
                                                Hoàn thành
                                            </button>
                                        </c:otherwise>
                                    </c:choose>
                                </aside>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </main>
            </c:otherwise>
        </c:choose>
    </c:otherwise>
</c:choose>

<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<script src="<c:url value='/js/map.js'/>"></script>
<script src="<c:url value='/js/my_orders.js'/>"></script>
</body>
</html>
