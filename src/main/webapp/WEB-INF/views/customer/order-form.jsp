<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:if test="${empty selectedService and empty serviceError}">
    <c:redirect url="/services" />
</c:if>
<fmt:setLocale value="vi_VN" />
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Đặt dịch vụ - HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css">
    <link rel="stylesheet" href="<c:url value='/assets/css/main.css'/>">
    <link rel="stylesheet" href="<c:url value='/assets/css/order-form.css'/>">
    <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js" defer></script>
    <script src="<c:url value='/assets/js/map.js'/>" defer></script>
    <script src="<c:url value='/assets/js/order-form.js'/>" defer></script>
</head>
<body>
<jsp:include page="/WEB-INF/views/common/customer-header.jsp" />

<main class="booking-layout">
    <h1 class="booking-title">Đặt dịch vụ sửa chữa</h1>

    <c:choose>
        <c:when test="${not empty serviceError}">
            <section class="order-form">
                <div class="order-form__error"><c:out value="${serviceError}" /></div>
                <a class="button light" href="<c:url value='/services'/>">Về danh mục dịch vụ</a>
            </section>
        </c:when>
        <c:otherwise>
            <section id="booking-service-panel" class="order-form">
                <h2>Chọn dịch vụ</h2>
                <p class="order-form__category"><c:out value="${selectedCategoryName}" /></p>

                <div id="booking-services">
                    <div class="order-form__columns">
                        <span>Dịch vụ</span>
                        <span>Đơn giá / thiết bị</span>
                        <span>Số lượng</span>
                    </div>
                    <%-- Chỉ hiện dòng dịch vụ khách chọn từ danh mục khi mở form. --%>
                    <c:forEach var="service" items="${groupServices}" varStatus="row">
                        <div class="order-form__selection" data-service-id="${service.serviceId}" ${row.first ? '' : 'hidden'}>
                            <input type="hidden" form="place-order-form" name="serviceId"
                                   value="${service.serviceId}" ${row.first ? '' : 'disabled'}>
                            <input type="hidden" form="place-order-form" name="reviewedPrice"
                                   value="${service.unitPrice}" ${row.first ? '' : 'disabled'}>
                            <strong><c:out value="${service.serviceName}" /></strong>
                            <div class="order-form__price">
                                <span class="order-form__mobile-label">Đơn giá / thiết bị</span>
                                <span><fmt:formatNumber value="${service.unitPrice}" maxFractionDigits="2" /> đ</span>
                            </div>
                            <div class="order-form__quantity-cell">
                                <label class="order-form__mobile-label" for="quantity-${service.serviceId}">Số lượng</label>
                                <div class="order-form__quantity">
                                    <div class="order-form__stepper">
                                        <button type="button" data-step="-1" disabled>−</button>
                                        <input type="number" id="quantity-${service.serviceId}" name="quantity" form="place-order-form"
                                               min="1" max="2147483647" step="1" value="1" required ${row.first ? '' : 'disabled'}>
                                        <button type="button" data-step="1" disabled>+</button>
                                    </div>
                                    <c:if test="${not row.first}">
                                        <button type="button" class="button light order-form__remove" data-remove-service>Xóa</button>
                                    </c:if>
                                </div>
                            </div>
                        </div>
                    </c:forEach>

                    <c:if test="${groupServices.size() gt 1}">
                        <button type="button" id="toggle-extra-service" class="button light order-form__add" hidden>+ Thêm dịch vụ</button>
                        <div id="extra-service-panel" class="order-form__picker" hidden>
                            <div>
                                <label class="order-form__label" for="extra-service">Dịch vụ cùng nhóm</label>
                                <select id="extra-service">
                                    <option value="">Chọn dịch vụ</option>
                                    <c:forEach var="service" items="${groupServices}" varStatus="row">
                                        <c:if test="${not row.first}">
                                            <option value="${service.serviceId}"><c:out value="${service.serviceName}" /></option>
                                        </c:if>
                                    </c:forEach>
                                </select>
                            </div>
                            <button type="button" id="add-service" class="button blue" disabled>Thêm vào đơn</button>
                        </div>
                    </c:if>

                </div>
            </section>

            <section id="booking-location-panel" class="order-form booking-location">
                <h2>Địa điểm sửa chữa</h2>
                <p class="booking-location__help">Dùng địa chỉ đã lưu hoặc chọn một điểm khác trên bản đồ.</p>

                <c:if test="${not empty savedAddresses}">
                    <div class="booking-location__actions">
                        <button type="button" id="mode-pin" class="button blue">Đặt ghim mới</button>
                        <button type="button" id="mode-saved" class="button light">Dùng địa chỉ đã lưu</button>
                    </div>

                    <div id="saved-location-panel" class="booking-location__fields" hidden>
                        <label for="saved-address">Địa chỉ đã lưu</label>
                        <select id="saved-address">
                            <c:forEach var="address" items="${savedAddresses}" varStatus="item">
                                <option value="${item.index}" data-latitude="${address.latitude}"
                                        data-longitude="${address.longitude}">
                                    <c:out value="${address.address}" />
                                </option>
                            </c:forEach>
                        </select>
                        <div class="booking-location__saved-map">
                            <div id="saved-location-map" class="booking-location__map"></div>
                            <p id="saved-map-status" class="booking-location__map-status" hidden></p>
                        </div>
                    </div>
                </c:if>

                <div id="pinned-location-panel" class="booking-location__fields">
                    <label for="pinned-address">Địa chỉ</label>
                    <input type="text" id="pinned-address" name="pinnedAddress" maxlength="255" enterkeyhint="search"
                           placeholder="Nhập địa chỉ cụ thể">
                    <input type="hidden" id="booking-latitude" name="latitude">
                    <input type="hidden" id="booking-longitude" name="longitude">
                    <div id="booking-map" class="booking-location__map"></div>
                    <p id="pin-map-status" class="booking-location__map-status">
                        Nhấn Enter để tìm địa chỉ hoặc bấm lên bản đồ để đặt ghim.
                    </p>
                </div>
            </section>

            <section id="booking-time-panel" class="order-form">
                <h2>Thời gian phục vụ</h2>

                <fieldset class="booking-time__choices">
                    <label><input type="radio" form="place-order-form" name="bookingType" value="INSTANT_BOOKING" checked> Đặt ngay</label>
                    <label><input type="radio" form="place-order-form" name="bookingType" value="SCHEDULED_BOOKING"> Đặt lịch hẹn</label>
                </fieldset>

                <div id="scheduled-appointment" class="booking-time__fields" hidden>
                    <label for="appointment-date">Ngày hẹn</label>
                    <input type="date" id="appointment-date" form="place-order-form" name="appointmentDate" max="9999-12-31" required disabled>
                    <label for="appointment-time">Giờ hẹn</label>
                    <input type="time" id="appointment-time" form="place-order-form" name="appointmentTime"
                           min="08:00" max="18:00" step="60" required disabled>
                    <p id="appointment-hours">Giờ hẹn từ 08:00 đến 18:00 theo giờ Việt Nam.</p>
                </div>
            </section>

            <section id="booking-review-panel" class="order-form">
                <h2>Xác nhận đặt đơn</h2>
                <p class="booking-review__intro">Giá công được chốt khi đặt.</p>

                <div class="order-form__total">
                    <span>Tiền công đã chốt</span>
                    <output id="review-total"><fmt:formatNumber value="${selectedService.unitPrice}" maxFractionDigits="2" /> đ</output>
                </div>
                <form id="place-order-form" class="order-form__actions" novalidate
                      action="<c:url value='/customer/orders'/>" method="post">
                    <input type="hidden" name="action" value="create">
                    <input type="hidden" name="address">
                    <input type="hidden" name="locationSource" value="pin">
                    <input type="hidden" name="latitude">
                    <input type="hidden" name="longitude">
                    <input type="hidden" name="bookingToken" value="<c:out value='${bookingToken}'/>">
                    <button type="submit" id="place-order" class="button blue">Đặt đơn</button>
                    <a class="button light" href="<c:url value='/services'/>">Đổi nhóm dịch vụ</a>
                </form>
            </section>

            <dialog id="booking-error" class="order-form__dialog">
                <h2 id="booking-error-title"></h2>
                <p id="booking-error-message"></p>
                <form method="dialog">
                    <button type="submit" class="button blue">Đã hiểu</button>
                </form>
            </dialog>
        </c:otherwise>
    </c:choose>
</main>

</body>
</html>
