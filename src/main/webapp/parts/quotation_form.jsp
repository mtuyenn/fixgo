<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%-- phần ghép form lập báo giá tại nhà cho thợ (nhúng vào my_orders.jsp)
     chỉ cho phép nhập và chốt quyết định khi chưa chốt báo giá --%>
<fmt:setLocale value="vi_VN"/>

<c:if test="${empty order}">
    <section class="quotation_card">
        <p class="sub_text">Không tìm thấy thông tin đơn hàng.</p>
    </section>
</c:if>

<%-- báo giá đã chốt rồi thì hiển thị lại thông tin đã lưu, không cho sửa hoặc chốt lại --%>
<c:if test="${not empty order and not empty quotation and quotation.status != 'PENDING_APPROVAL'}">
    <section class="quotation_card">
        <div class="card_head">
            <div>
                <h2>Báo giá vật tư</h2>
                <p class="sub_text">Đơn #${order.serviceOrderId}</p>
            </div>
            <c:choose>
                <c:when test="${quotation.status == 'APPROVED'}">
                    <span class="badge badge_green">Đã duyệt</span>
                </c:when>
                <c:otherwise>
                    <span class="badge badge_red">Đã từ chối</span>
                </c:otherwise>
            </c:choose>
        </div>

        <c:if test="${not empty quotation.inspectionDescription}">
            <div class="info_box">
                <b>Nội dung khảo sát</b>
                <p><c:out value="${quotation.inspectionDescription}"/></p>
            </div>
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

        <ul class="summary_list">
            <li>
                <span class="label">Tiền công dịch vụ</span>
                <span><fmt:formatNumber value="${not empty laborCost ? laborCost : 0}" pattern="#,##0"/> đ</span>
            </li>
            <li>
                <span class="label">Tiền vật tư</span>
                <span><fmt:formatNumber value="${not empty materialCost ? materialCost : 0}" pattern="#,##0"/> đ</span>
            </li>
            <li class="total">
                <span>Tổng báo giá</span>
                <b class="price">
                    <fmt:formatNumber value="${not empty totalAmount ? totalAmount : 0}" pattern="#,##0"/> đ
                </b>
            </li>
        </ul>
    </section>
</c:if>

<%-- chưa chốt báo giá nhưng đơn không còn ở bước khảo sát (ON_THE_WAY) --%>
<c:if test="${not empty order and (empty quotation or quotation.status == 'PENDING_APPROVAL')
              and (empty order.processing or order.processing.processingStatus != 'ON_THE_WAY')}">
    <section class="quotation_card">
        <div class="card_head">
            <div>
                <h2>Báo giá vật tư</h2>
                <p class="sub_text">Đơn #${order.serviceOrderId}</p>
            </div>
        </div>
        <p class="sub_text">Chưa đến bước lập báo giá.</p>
    </section>
</c:if>

<%-- đơn đang ở bước khảo sát và chưa chốt báo giá --%>
<c:if test="${not empty order and (empty quotation or quotation.status == 'PENDING_APPROVAL')
              and not empty order.processing and order.processing.processingStatus == 'ON_THE_WAY'}">
    <form id="quotationForm" action="<c:url value='/technician/quotation'/>" method="post"
          class="quotation_grid" data-labor="${not empty laborCost ? laborCost : 0}">
        <input type="hidden" name="orderId" value="${order.serviceOrderId}">

        <section class="quotation_card">
            <div class="card_head">
                <div>
                    <h2>Báo giá vật tư</h2>
                    <p class="sub_text">
                        Đơn #${order.serviceOrderId}
                        <c:forEach var="detail" items="${order.serviceDetails}" varStatus="st">
                            <c:out value="${st.first ? ' - ' : ', '}"/><c:out value="${detail.service.serviceName}"/> (x${detail.quantity})
                        </c:forEach>
                    </p>
                </div>
                <span class="badge">Đang khảo sát</span>
            </div>

            <ol class="steps">
                <li class="done">Đặt đơn</li>
                <li class="active">Báo giá</li>
                <li>Sửa chữa</li>
                <li>Hoàn tất</li>
            </ol>

            <div>
                <label class="field_label" for="inspectionDescription">Nội dung khảo sát</label>
                <textarea id="inspectionDescription" class="field_area" name="inspectionDescription"
                          maxlength="1000"
                          placeholder="Nhập tình trạng thiết bị..."><c:out value="${quotation.inspectionDescription}"/></textarea>
            </div>

            <div class="card_head">
                <b>Danh sách vật tư</b>
                <button type="button" id="addMaterialBtn" class="chip_btn">+ Thêm vật tư</button>
            </div>

            <div class="table_wrap">
                <table class="data_table">
                    <thead>
                        <tr>
                            <th>Tên vật tư</th>
                            <th class="col_mid">Đơn vị</th>
                            <th class="col_mid">Số lượng</th>
                            <th class="col_num">Đơn giá (đ)</th>
                            <th class="col_num">Thành tiền</th>
                        </tr>
                    </thead>
                    <tbody id="materialRows">
                        <c:forEach var="m" items="${quotation.materials}">
                            <fmt:formatNumber var="unitPriceVal" value="${m.unitPrice}"
                                              pattern="0.##" groupingUsed="false"/>
                            <tr>
                                <td>
                                    <input class="field_input" type="text" name="materialName"
                                           maxlength="255" value="<c:out value='${m.materialName}'/>">
                                </td>
                                <td class="col_mid">
                                    <input class="field_input unit_input" type="text" name="unit"
                                           maxlength="255" value="<c:out value='${m.unit}'/>">
                                </td>
                                <td class="col_mid">
                                    <input class="field_input qty_input" type="number" name="quantity"
                                           value="${m.quantity}" min="1">
                                </td>
                                <td class="col_num">
                                    <input class="field_input price_input" type="number" name="unitPrice"
                                           value="${unitPriceVal}" min="0" step="any">
                                </td>
                                <td class="col_num">
                                    <span class="row-subtotal">0 đ</span>
                                    <button type="button" class="del_btn">×</button>
                                </td>
                            </tr>
                        </c:forEach>
                    </tbody>
                </table>
            </div>

            <label class="check_box">
                <input type="checkbox" id="noMaterialChk" name="noMaterial" value="true">
                <span class="sub_text">Không phát sinh vật tư</span>
            </label>
        </section>

        <%-- cột phải: tổng hợp chi phí để trao đổi với khách và chốt kết quả duyệt / từ chối --%>
        <aside class="quotation_card">
            <h3>Chi tiết báo giá</h3>

            <ul class="summary_list">
                <c:if test="${not empty order.customer}">
                    <li>
                        <span class="label">Khách hàng</span>
                        <b><c:out value="${order.customer.fullName}"/></b>
                    </li>
                </c:if>
                <li>
                    <span class="label">Tiền công dịch vụ</span>
                    <span>
                        <fmt:formatNumber value="${not empty laborCost ? laborCost : 0}" pattern="#,##0"/> đ
                    </span>
                </li>
                <li>
                    <span class="label">Tiền vật tư</span>
                    <span id="materialTotal">
                        <fmt:formatNumber value="${not empty materialCost ? materialCost : 0}" pattern="#,##0"/> đ
                    </span>
                </li>
                <li class="total">
                    <span>Tổng báo giá</span>
                    <b id="grandTotal" class="price">
                        <fmt:formatNumber value="${not empty totalAmount ? totalAmount : 0}" pattern="#,##0"/> đ
                    </b>
                </li>
            </ul>

            <button type="submit" name="decision" value="approve" class="btn btn_blue btn_full">
                Duyệt báo giá
            </button>

            <button type="submit" name="decision" value="reject" class="btn btn_red btn_full">
                Từ chối báo giá
            </button>
        </aside>
    </form>

    <script src="<c:url value='/js/quotation.js'/>"></script>
</c:if>
