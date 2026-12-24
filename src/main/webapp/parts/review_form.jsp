<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>

<section>
    <h2>Đánh giá thợ</h2>

    <c:choose>
        <c:when test="${not empty review}">
            <p>Đánh giá của bạn: ${review.rating}/5 sao</p>
            <p><c:out value="${review.comment}" /></p>
        </c:when>

        <c:when test="${not empty order.processing
                        and order.processing.processingStatus.name() eq 'COMPLETED'}">

    <form action="${pageContext.request.contextPath}/customer/review"
          method="post">

        <input type="hidden"
               name="orderId"
               value="${order.serviceOrderId}">

        <p>Chọn số sao:</p>

        <label>
            <input type="radio" name="rating" value="1" required>
            1 sao
        </label>

        <label>
            <input type="radio" name="rating" value="2">
            2 sao
        </label>

        <label>
            <input type="radio" name="rating" value="3">
            3 sao
        </label>

        <label>
            <input type="radio" name="rating" value="4">
            4 sao
        </label>

        <label>
            <input type="radio" name="rating" value="5">
            5 sao
        </label>

        <p>
            <label for="comment">Nhận xét:</label>
        </p>

        <textarea id="comment"
                  name="comment"
                  rows="4"
                  maxlength="1000"
                  placeholder="Chia sẻ trải nghiệm của bạn"></textarea>

        <button type="submit">Gửi đánh giá</button>
    </form>
            </c:when>
        </c:choose>
</section>