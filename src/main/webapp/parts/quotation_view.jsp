<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%-- phần ghép hiển thị chi tiết báo giá và tiến độ cho khách theo dõi (nhúng vào order_detail.jsp)
     toàn bộ tiền công, tiền vật tư và tổng tiền đã được tính sẵn từ Java truyền xuống --%>
<fmt:setLocale value="vi_VN"/>

<c:if test="${empty quotation}">
    <section class="quotation_card">
        <h3>Báo giá vật tư</h3>
        <p class="sub_text">Chưa có báo giá cho đơn dịch vụ này.</p>
    </section>
</c:if>

<c:if test="${not empty quotation}">
    <div class="quotation_grid">
        <section class="quotation_card">
            <div class="card_head">
                <div>
                    <h2>
                        Báo giá vật tư
                        <c:if test="${not empty order}">&bull; Đơn #${order.serviceOrderId}</c:if>
                    </h2>
                    <c:if test="${not empty order.serviceDetails}">
                        <p class="sub_text">
                            <c:forEach var="detail" items="${order.serviceDetails}" varStatus="st">
                                <c:if test="${not st.first}">, </c:if>
                                <c:out value="${detail.service.serviceName}"/> (x${detail.quantity})
                            </c:forEach>
                        </p>
                    </c:if>
                </div>

                <c:choose>
                    <c:when test="${quotation.status == 'APPROVED'}">
                        <span class="badge badge_green">Đã duyệt &bull; Đang sửa</span>
                    </c:when>
                    <c:when test="${quotation.status == 'REJECTED'}">
                        <span class="badge badge_red">Đã từ chối</span>
                    </c:when>
                    <c:otherwise>
                        <span class="badge badge_amber">Đang khảo sát</span>
                    </c:otherwise>
                </c:choose>
            </div>

            <ol class="steps">
                <li class="done">Đặt đơn</li>
                <li class="done">Báo giá</li>
                <li class="${quotation.status == 'APPROVED' ? 'active' : ''}">Sửa chữa</li>
                <li>Hoàn tất</li>
            </ol>

            <%-- thông tin kỹ thuật viên thực tế từ đơn hàng --%>
            <c:if test="${not empty order.processing and not empty order.processing.technician}">
                <div class="info_box">
                    <div class="card_head">
                        <div>
                            <b><c:out value="${order.processing.technician.fullName}"/></b>
                            <p class="sub_text">Kỹ thuật viên phụ trách</p>
                        </div>
                        <c:if test="${not empty order.processing.technician.phoneNumber}">
                            <a class="badge" href="tel:${order.processing.technician.phoneNumber}">
                                <c:out value="${order.processing.technician.phoneNumber}"/>
                            </a>
                        </c:if>
                    </div>
                </div>
            </c:if>

            <%-- mô tả tình trạng khảo sát --%>
            <div class="info_box">
                <b>Tình trạng khảo sát</b>
                <c:choose>
                    <c:when test="${not empty quotation.inspectionDescription}">
                        <p><c:out value="${quotation.inspectionDescription}"/></p>
                    </c:when>
                    <c:otherwise>
                        <p class="sub_text">Không có ghi chú khảo sát.</p>
                    </c:otherwise>
                </c:choose>
            </div>

            <%-- bảng kê vật tư phát sinh --%>
            <c:if test="${empty quotation.materials}">
                <p class="sub_text">Không phát sinh vật tư thay thế.</p>
            </c:if>

            <c:if test="${not empty quotation.materials}">
                <div class="table_wrap">
                    <table class="data_table">
                        <thead>
                            <tr>
                                <th>Tên vật tư</th>
                                <th class="col_mid">Đơn vị</th>
                                <th class="col_mid">Số lượng</th>
                                <th class="col_num">Đơn giá</th>
                            </tr>
                        </thead>
                        <tbody>
                            <c:forEach var="m" items="${quotation.materials}">
                                <tr>
                                    <td><c:out value="${m.materialName}"/></td>
                                    <td class="col_mid"><c:out value="${m.unit}"/></td>
                                    <td class="col_mid">${m.quantity}</td>
                                    <td class="col_num">
                                        <fmt:formatNumber value="${m.unitPrice}" pattern="#,##0"/> đ
                                    </td>
                                </tr>
                            </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:if>
        </section>

        <%-- cột phải: tổng hợp chi phí đã tính sẵn từ Java --%>
        <aside class="quotation_card">
            <h3>Tổng hợp chi phí</h3>

            <ul class="summary_list">
                <c:if test="${not empty laborCost}">
                    <li>
                        <span class="label">Tiền công dịch vụ</span>
                        <span><fmt:formatNumber value="${laborCost}" pattern="#,##0"/> đ</span>
                    </li>
                </c:if>
                <c:if test="${not empty materialCost}">
                    <li>
                        <span class="label">Tiền vật tư</span>
                        <span><fmt:formatNumber value="${materialCost}" pattern="#,##0"/> đ</span>
                    </li>
                </c:if>
                <c:if test="${not empty totalAmount}">
                    <li class="total">
                        <span>Tổng dự kiến</span>
                        <b class="price"><fmt:formatNumber value="${totalAmount}" pattern="#,##0"/> đ</b>
                    </li>
                </c:if>
            </ul>
        </aside>
    </div>
</c:if>
