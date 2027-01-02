<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%-- trang ví của kỹ thuật viên (UC14): xem số dư khả dụng và rút tiền mô phỏng --%>
<c:if test="${empty wallet}">
    <c:redirect url="/technician/wallet"/>
</c:if>
<fmt:setLocale value="vi_VN"/>
<c:set var="acc" value="${sessionScope.account}"/>
<fmt:formatNumber var="balancePlain" value="${wallet.balance}" pattern="0.##" groupingUsed="false"/>
<c:choose>
    <c:when test="${wallet.balance >= 100000}">
        <c:set var="defaultAmount" value="100000"/>
    </c:when>
    <c:when test="${wallet.balance > 0}">
        <c:set var="defaultAmount" value="${balancePlain}"/>
    </c:when>
    <c:otherwise>
        <c:set var="defaultAmount" value=""/>
    </c:otherwise>
</c:choose>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Ví của tôi - HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="<c:url value='/assets/css/main.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/wallet.css'/>">
</head>
<body>

<header>
    <a class="logo" href="<c:url value='/'/>">
        <img src="<c:url value='/assets/images/icons/logo.svg'/>" alt="">
        HomeFix
    </a>
    <nav id="menu">
        <a href="<c:url value='/technician/offers'/>">Nhận đơn</a>
        <a href="<c:url value='/technician/my-orders'/>">Đơn của tôi</a>
        <a class="active" href="<c:url value='/technician/wallet'/>">Ví</a>
        <div class="account">
            <a href="<c:url value='/profile'/>">Hồ sơ</a>
            <a href="<c:url value='/logout'/>">Đăng xuất</a>
        </div>
    </nav>
    <button type="button" id="menu_button" aria-label="Mở menu">
        <img class="icon_open" src="<c:url value='/assets/images/icons/menu.svg'/>" alt="">
        <img class="icon_close" src="<c:url value='/assets/images/icons/close.svg'/>" alt="">
    </button>
</header>

<main class="wallet_main">
    <c:if test="${not empty message}">
        <p class="notice"><c:out value="${message}"/></p>
    </c:if>

    <c:if test="${not empty error}">
        <p class="error_box"><c:out value="${error}"/></p>
    </c:if>

    <%-- khung số dư hiện tại của kỹ thuật viên --%>
    <section class="balance_banner">
        <div>
            <p class="sub_text">
                Ví kỹ thuật viên<c:if test="${not empty acc.user.fullName}"> - <c:out value="${acc.user.fullName}"/></c:if>
            </p>
            <p class="price_big">
                <fmt:formatNumber value="${wallet.balance}" pattern="#,##0"/> đ
            </p>
        </div>
        <span class="badge">Số dư khả dụng</span>
    </section>

    <%-- form rút tiền mô phỏng từ ví về tài khoản ngân hàng --%>
    <form action="<c:url value='/technician/wallet'/>" method="post"
          class="wallet_grid" data-wallet-form data-balance="${balancePlain}">

        <section class="wallet_card">
            <h1>Rút tiền</h1>
            <hr class="divider">

            <div>
                <label class="field_label" for="bankName">Ngân hàng nhận</label>
                <input class="field_input" type="text" id="bankName" name="bankName"
                       maxlength="100" placeholder="Nhập tên ngân hàng" required>
            </div>

            <div>
                <label class="field_label" for="bankAccount">Số tài khoản</label>
                <input class="field_input" type="text" id="bankAccount" name="bankAccount"
                       pattern="[0-9]{6,20}" placeholder="Nhập số tài khoản" required>
            </div>

            <div class="card_head">
                <label class="field_label" for="withdrawAmount">Số tiền rút</label>
                <a class="text_blue" href="#" data-withdraw-all>Rút tất cả</a>
            </div>

            <div class="amount_box">
                <input type="number" id="withdrawAmount" name="amount"
                       value="${defaultAmount}" min="1" step="any" placeholder="0" required>
                <span class="sub_text">đ</span>
            </div>

            <div class="chip_group">
                <button type="button" class="chip_btn" data-amount="100000">100.000 đ</button>
                <button type="button" class="chip_btn" data-amount="200000">200.000 đ</button>
                <button type="button" class="chip_btn" data-amount="500000">500.000 đ</button>
            </div>

            <button type="submit" id="walletSubmitBtn" class="btn btn_blue btn_full">
                Rút tiền
            </button>
        </section>

        <aside class="wallet_card">
            <h2>Chi tiết rút tiền</h2>

            <ul class="summary_list">
                <li>
                    <span class="label">Số dư khả dụng</span>
                    <span>
                        <fmt:formatNumber value="${wallet.balance}" pattern="#,##0"/> đ
                    </span>
                </li>
                <li>
                    <span class="label">Số tiền rút</span>
                    <span id="summaryAmount" class="text_red">0 đ</span>
                </li>
                <li class="total">
                    <span>Số dư còn lại</span>
                    <b id="summaryAfter" class="price">
                        <fmt:formatNumber value="${wallet.balance}" pattern="#,##0"/> đ
                    </b>
                </li>
            </ul>
        </aside>
    </form>
</main>

<jsp:include page="/WEB-INF/views/common/footer.jsp"/>

<script src="<c:url value='/assets/js/main.js'/>"></script>
<script src="<c:url value='/assets/js/wallet.js'/>"></script>
</body>
</html>
