<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>

<link rel="stylesheet" href="<c:url value='/assets/css/review.css'/>">

<c:if test="${not empty review or (not empty order.processing and order.processing.processingStatus.name() eq 'COMPLETED')}">
    <section class="review-card" aria-labelledby="review-title-${order.serviceOrderId}">
        <h2 id="review-title-${order.serviceOrderId}">
            Đánh giá thợ<c:if test="${not empty order.processing.technician.fullName}"> <c:out value="${order.processing.technician.fullName}" /></c:if>
        </h2>
        <c:choose>
            <c:when test="${not empty review}">
                <p class="review-result">Bạn đã đánh giá <strong>${review.rating}/5 sao</strong>.</p>
                <c:if test="${not empty review.comment}">
                    <p class="review-comment"><c:out value="${review.comment}" /></p>
                </c:if>
            </c:when>
            <c:otherwise>
                <form action="<c:url value='/customer/review'/>" method="post">
                    <input type="hidden" name="orderId" value="${order.serviceOrderId}">
                    <fieldset class="review-rating">
                        <legend>Chọn số sao đánh giá</legend>
                        <div class="review-stars">
                            <img src="<c:url value='/assets/images/icons/review-stars-figma.svg'/>" alt="" width="164" height="28">
                            <div class="review-stars-options">
                                <c:forEach var="star" begin="1" end="5">
                                    <input type="radio" name="rating" id="review-${order.serviceOrderId}-${star}" value="${star}" required>
                                    <label for="review-${order.serviceOrderId}-${star}"><span>${star} sao</span></label>
                                </c:forEach>
                            </div>
                        </div>
                    </fieldset>
                    <label class="review-label" for="review-comment-${order.serviceOrderId}">Nhận xét</label>
                    <textarea id="review-comment-${order.serviceOrderId}" name="comment" rows="4" maxlength="1000" placeholder="Chia sẻ trải nghiệm của bạn"></textarea>
                    <button class="review-submit" type="submit">Gửi đánh giá</button>
                </form>
            </c:otherwise>
        </c:choose>
    </section>
</c:if>
