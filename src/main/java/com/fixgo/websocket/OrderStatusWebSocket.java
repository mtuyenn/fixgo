package com.fixgo.websocket;

import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.enumeration.Role;
import com.fixgo.util.FormUtil;
import jakarta.servlet.http.HttpSession;
import jakarta.websocket.CloseReason;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Kênh WebSocket đẩy thông báo cập nhật trạng thái đơn tới khách hàng đang theo dõi đơn.
 */
@ServerEndpoint(value = "/ws/orders/{orderId}", configurator = HttpSessionConfigurator.class)
public class OrderStatusWebSocket {
    // Mỗi kết nối chỉ theo dõi một đơn hàng.
    private static final Map<Session, Long> orders = new ConcurrentHashMap<>();

    @OnOpen
    public void onOpen(Session session, EndpointConfig config, @PathParam("orderId") String rawOrderId)
            throws IOException {
        HttpSession http = (HttpSession) config.getUserProperties().get(HttpSessionConfigurator.HTTP_SESSION_KEY);
        Account account = http == null ? null : (Account) http.getAttribute("account");
        if (account == null || account.getRole() != Role.CUSTOMER
                || account.getUser() == null || account.getUser().getUserId() == null) {
            session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Chưa đăng nhập tài khoản khách hàng"));
            return;
        }

        Long orderId = FormUtil.positiveId(rawOrderId);
        if (orderId == null) {
            session.close(new CloseReason(CloseReason.CloseCodes.CANNOT_ACCEPT, "Mã đơn không hợp lệ"));
            return;
        }

        ServiceOrder order = new ServiceOrderDAO().findByIdWithDetails(orderId);
        Long customerId = account.getUser().getUserId();
        if (order == null || !order.belongsToCustomer(customerId)) {
            session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Không có quyền theo dõi đơn này"));
            return;
        }

        orders.put(session, orderId);
    }

    @OnClose
    public void onClose(Session session) {
        orders.remove(session);
    }

    @OnError
    public void onError(Session session, Throwable error) {
        orders.remove(session);
    }

    public static void notifyOrder(Long orderId) {
        for (var entry : orders.entrySet()) {
            if (!entry.getValue().equals(orderId)) continue;
            Session session = entry.getKey();
            try {
                session.getAsyncRemote().sendText("ORDER_UPDATED");
            } catch (IllegalStateException e) {
                orders.remove(session);
            }
        }
    }
}
