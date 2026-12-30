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
    <title>Chọn dịch vụ - HomeFix</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;600;700&display=swap">
    <link rel="stylesheet" href="<c:url value='/css/main.css'/>">
    <link rel="stylesheet" href="<c:url value='/css/order-form.css'/>">
    <script src="<c:url value='/js/map.js'/>" defer></script>
    <script src="<c:url value='/js/address-search.js?v=2'/>" defer></script>
    <script src="<c:url value='/js/order-form.js'/>" defer></script>
</head>
<body>
<jsp:include page="/includes/customer-header.jsp" />

<main class="booking-layout">
    <c:if test="${not empty selectedService}">
        <aside class="booking-steps" aria-label="Các bước đặt dịch vụ">
            <h2>Đặt dịch vụ</h2>
            <ol>
                <li id="booking-service-step" aria-current="step"><span aria-hidden="true">1</span> Dịch vụ</li>
                <li id="booking-location-step"><span aria-hidden="true">2</span> Địa điểm</li>
                <li id="booking-time-step"><span aria-hidden="true">3</span> Thời gian</li>
                <li id="booking-review-step"><span aria-hidden="true">4</span> Xác nhận</li>
            </ol>
        </aside>
    </c:if>
    <section id="booking-service-panel" class="order-form" aria-labelledby="booking-title">
    <h1 id="booking-title" tabindex="-1">Chọn dịch vụ</h1>

    <c:choose>
        <c:when test="${not empty serviceError}">
            <div class="order-form__error" role="alert"><c:out value="${serviceError}" /></div>
        </c:when>
        <c:otherwise>
            <p class="order-form__category"><c:out value="${selectedCategoryName}" /></p>
            <div id="booking-services">
                <div class="order-form__columns" aria-hidden="true">
                    <span>Dịch vụ</span>
                    <span>Đơn giá / thiết bị</span>
                    <span>Số lượng</span>
                </div>
                <%-- Chỉ hiện dòng dịch vụ khách chọn từ danh mục khi mở form. --%>
                <c:forEach var="service" items="${groupServices}" varStatus="row">
                    <div class="order-form__selection" data-service-id="${service.serviceId}"
                         data-price="${service.unitPrice}" ${row.first ? '' : 'hidden'}>
                        <strong><c:out value="${service.serviceName}" /></strong>
                        <div class="order-form__price">
                            <span class="order-form__mobile-label">Đơn giá / thiết bị</span>
                            <span><fmt:formatNumber value="${service.unitPrice}" maxFractionDigits="2" /> đ</span>
                        </div>
                        <div class="order-form__quantity-cell">
                            <label class="order-form__mobile-label" for="quantity-${service.serviceId}">Số lượng</label>
                            <div class="order-form__quantity">
                                <div class="order-form__stepper">
                                    <button type="button" data-step="-1" aria-label="Giảm số lượng" disabled>−</button>
                                    <input type="number" id="quantity-${service.serviceId}" name="quantity_${service.serviceId}"
                                           aria-label="Số lượng <c:out value='${service.serviceName}' />"
                                           min="1" max="2147483647" step="1" value="1" required ${row.first ? '' : 'disabled'}>
                                    <button type="button" data-step="1" aria-label="Tăng số lượng" disabled>+</button>
                                </div>
                                <c:if test="${not row.first}">
                                    <button type="button" class="button light order-form__remove" data-remove-service
                                            aria-label="Xóa <c:out value='${service.serviceName}' />">Xóa</button>
                                </c:if>
                            </div>
                        </div>
                    </div>
                </c:forEach>

                <c:if test="${groupServices.size() gt 1}">
                    <button type="button" id="toggle-extra-service" class="button light order-form__add"
                            aria-expanded="false" aria-controls="extra-service-panel" hidden>+ Thêm dịch vụ</button>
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

                <div class="order-form__total">
                    <span>Tiền công tạm tính</span>
                    <output id="labor-total"><fmt:formatNumber value="${selectedService.unitPrice}" maxFractionDigits="2" /> đ</output>
                </div>
                <dialog id="quantity-error" class="order-form__dialog" aria-labelledby="quantity-error-title">
                    <h2 id="quantity-error-title">Số lượng chưa hợp lệ</h2>
                    <p>Mỗi dịch vụ đã chọn cần ít nhất 1 thiết bị. Hãy nhập số nguyên dương.</p>
                    <form method="dialog">
                        <button type="submit" class="button blue">Đã hiểu</button>
                    </form>
                </dialog>
            </div>
            <div class="order-form__actions">
                <button type="button" id="continue-location" class="button blue" disabled>
                    <span class="order-form__desktop-action">Tiếp tục chọn địa điểm</span>
                    <span class="order-form__mobile-action">Tiếp tục</span>
                </button>
                <a class="button light" href="<c:url value='/services'/>">
                    <span class="order-form__desktop-action">Đổi nhóm dịch vụ</span>
                    <span class="order-form__mobile-action">Quay lại</span>
                </a>
            </div>
        </c:otherwise>
    </c:choose>

    <c:if test="${not empty serviceError}">
        <a class="button light" href="<c:url value='/services'/>">Về danh mục dịch vụ</a>
    </c:if>
    </section>

    <c:if test="${not empty selectedService}">
        <section id="booking-location-panel" class="order-form booking-location"
                 aria-labelledby="booking-location-title" hidden>
            <h1 id="booking-location-title" tabindex="-1">Địa điểm sửa chữa</h1>
            <p id="booking-location-help" class="booking-location__help">
                Dùng địa chỉ đã lưu hoặc chọn một điểm khác trên bản đồ.
            </p>

            <c:if test="${not empty savedAddresses}">
                <div id="saved-location-panel" class="booking-location__fields">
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
                        <div id="saved-location-map" class="booking-location__map"
                             aria-label="Bản đồ địa chỉ đã lưu"></div>
                        <p id="saved-map-status" class="booking-location__map-status" role="status" hidden></p>
                    </div>
                    <div class="booking-location__actions">
                        <button type="button" class="button blue" data-use-location="saved">Dùng địa chỉ đã lưu</button>
                        <button type="button" class="button light" id="choose-new-pin">Chọn điểm ghim mới</button>
                    </div>
                </div>
            </c:if>

            <div id="pinned-location-panel" class="booking-location__fields" hidden>
                <label for="pinned-address">Điểm ghim mới</label>
                <input type="text" id="pinned-address" name="pinnedAddress" maxlength="255" enterkeyhint="search"
                       data-geocoder-url="<c:out value="${initParam['fixgo.geocoder.url']}" />"
                       aria-describedby="pin-map-status" placeholder="Nhập địa chỉ cụ thể">
                <input type="hidden" id="booking-latitude" name="latitude">
                <input type="hidden" id="booking-longitude" name="longitude">
                <div id="booking-map" class="booking-location__map"
                     aria-label="Bản đồ chọn vị trí sửa chữa"></div>
                <p id="pin-map-status" class="booking-location__map-status" role="status">
                    Nhấn Enter để tìm địa chỉ hoặc bấm lên bản đồ để đặt ghim.
                </p>
                <c:if test="${not empty savedAddresses}">
                    <p id="saved-address-note" class="booking-location__note"></p>
                </c:if>
                <div class="booking-location__actions">
                    <button type="button" class="button blue" data-use-location="pin">Dùng điểm ghim này</button>
                    <c:if test="${not empty savedAddresses}">
                        <button type="button" class="button light" data-use-location="saved">Dùng địa chỉ đã lưu</button>
                    </c:if>
                </div>
            </div>

            <div id="booking-location-choice" class="booking-location__choice" hidden>
                <p>Địa chỉ sẽ dùng cho đơn</p>
                <output id="booking-chosen-address"></output>
            </div>
            <button type="button" id="back-to-service" class="button light booking-location__back">Quay lại</button>

            <dialog id="location-error" class="order-form__dialog" aria-labelledby="location-error-title">
                <h2 id="location-error-title">Địa điểm chưa hợp lệ</h2>
                <p id="location-error-message"></p>
                <form method="dialog">
                    <button type="submit" class="button blue">Đã hiểu</button>
                </form>
            </dialog>
        </section>

        <section id="booking-time-panel" class="order-form" aria-labelledby="booking-time-title" hidden>
            <h1 id="booking-time-title" tabindex="-1">Chọn thời gian phục vụ</h1>

            <fieldset class="booking-time__choices" aria-label="Hình thức đặt đơn">
                <label><input type="radio" name="bookingType" value="INSTANT_BOOKING" checked> Đặt ngay</label>
                <label><input type="radio" name="bookingType" value="SCHEDULED_BOOKING"> Đặt lịch hẹn</label>
            </fieldset>

            <div id="scheduled-appointment" class="booking-time__fields" hidden>
                <label for="appointment-date">Ngày hẹn</label>
                <input type="date" id="appointment-date" name="appointmentDate" max="9999-12-31" required disabled>
                <label for="appointment-time">Giờ hẹn</label>
                <input type="time" id="appointment-time" name="appointmentTime"
                       min="08:00" max="18:00" step="60" required disabled aria-describedby="appointment-hours">
                <p id="appointment-hours">Giờ hẹn từ 08:00 đến 18:00 theo giờ Việt Nam.</p>
            </div>

            <div class="order-form__actions booking-time__actions">
                <button type="button" id="back-to-location" class="button light">Quay lại</button>
                <button type="button" id="review-booking" class="button blue">Tiếp tục</button>
            </div>

            <dialog id="appointment-error" class="order-form__dialog" aria-labelledby="appointment-error-title">
                <h2 id="appointment-error-title">Lịch hẹn chưa hợp lệ</h2>
                <p id="appointment-error-message"></p>
                <form method="dialog">
                    <button type="submit" class="button blue">Đã hiểu</button>
                </form>
            </dialog>
        </section>

        <section id="booking-review-panel" class="order-form" aria-labelledby="booking-review-title" hidden>
            <h1 id="booking-review-title" tabindex="-1">Kiểm tra và xác nhận</h1>
            <p class="booking-review__intro">Giá công được chốt khi đặt.</p>

            <div class="order-form__columns" aria-hidden="true">
                <span>Dịch vụ</span>
                <span>Đơn giá / thiết bị</span>
                <span>Số lượng</span>
            </div>
            <div id="review-services"></div>
            <template id="review-service-row">
                <div class="order-form__selection">
                    <strong data-review-service></strong>
                    <div class="order-form__price">
                        <span class="order-form__mobile-label">Đơn giá / thiết bị</span>
                        <span data-review-price></span>
                    </div>
                    <div class="order-form__quantity-cell">
                        <span class="order-form__mobile-label">Số lượng</span>
                        <span data-review-quantity></span>
                    </div>
                </div>
            </template>

            <dl class="booking-review__details">
                <div>
                    <dt>Địa chỉ</dt>
                    <dd id="review-address"></dd>
                </div>
                <div>
                    <dt>Ngày hẹn</dt>
                    <dd id="review-date"></dd>
                </div>
                <div>
                    <dt>Giờ hẹn</dt>
                    <dd id="review-time"></dd>
                </div>
            </dl>
            <div class="order-form__total">
                <span>Tiền công tạm tính</span>
                <output id="review-total"></output>
            </div>
            <form id="place-order-form" class="order-form__actions"
                  action="<c:url value='/customer/orders'/>" method="post">
                <input type="hidden" name="action" value="create">
                <input type="hidden" name="bookingToken" value="<c:out value='${bookingToken}'/>">
                <button type="submit" id="place-order" class="button blue" disabled>Đặt đơn</button>
                <button type="button" id="back-to-time" class="button light">Quay lại</button>
            </form>

            <dialog id="booking-submit-error" class="order-form__dialog" aria-labelledby="booking-submit-error-title">
                <h2 id="booking-submit-error-title">Chưa thể đặt đơn</h2>
                <p id="booking-submit-message"></p>
                <form method="dialog">
                    <button type="submit" class="button blue">Đã hiểu</button>
                </form>
            </dialog>
        </section>
    </c:if>
</main>

</body>
</html>
