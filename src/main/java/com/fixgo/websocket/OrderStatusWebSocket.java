package com.fixgo.websocket;

import com.fixgo.model.dao.ServiceOrderDAO;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.entity.order.ServiceOrder;
import com.fixgo.model.enumeration.Role;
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
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Kênh WebSocket đẩy thông báo cập nhật trạng thái đơn tới khách hàng đang theo dõi đơn.
 */
@ServerEndpoint(value = "/ws/orders/{orderId}", configurator = HttpSessionConfigurator.class)
public class OrderStatusWebSocket {
    private static final String ORDER_ID_KEY = "orderId";
    private static final Map<Long, Set<Session>> ORDER_SESSIONS = new ConcurrentHashMap<>();

    @OnOpen
    public void onOpen(Session session, EndpointConfig config, @PathParam("orderId") String rawOrderId)
            throws IOException {
        Object rawHttpSession = config.getUserProperties().get(HttpSessionConfigurator.HTTP_SESSION_KEY);
        HttpSession httpSession = rawHttpSession instanceof HttpSession ? (HttpSession) rawHttpSession : null;
        Account account = httpSession != null ? (Account) httpSession.getAttribute("account") : null;

        if (account == null || account.getRole() != Role.CUSTOMER
                || account.getUser() == null || account.getUser().getUserId() == null) {
            session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Chưa đăng nhập tài khoản khách hàng"));
            return;
        }

        Long orderId;
        try {
            orderId = Long.valueOf(rawOrderId);
        } catch (NumberFormatException e) {
            session.close(new CloseReason(CloseReason.CloseCodes.CANNOT_ACCEPT, "Mã đơn không hợp lệ"));
            return;
        }
        if (orderId <= 0) {
            session.close(new CloseReason(CloseReason.CloseCodes.CANNOT_ACCEPT, "Mã đơn không hợp lệ"));
            return;
        }

        ServiceOrder order = new ServiceOrderDAO().findByIdWithDetails(orderId);
        Long customerId = account.getUser().getUserId();
        if (order == null || order.getCustomer() == null || !customerId.equals(order.getCustomer().getUserId())) {
            session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Không có quyền theo dõi đơn này"));
            return;
        }

        session.getUserProperties().put(ORDER_ID_KEY, orderId);
        ORDER_SESSIONS
                .computeIfAbsent(orderId, key -> ConcurrentHashMap.newKeySet())
                .add(session);
    }

    @OnClose
    public void onClose(Session session) {
        removeSession(session);
    }

    @OnError
    public void onError(Session session, Throwable throwable) {
        removeSession(session);
    }

    /**
     * Gửi tín hiệu cập nhật trạng thái tới các tab đang mở của khách hàng theo dõi đơn.
     */
    public static void notifyOrder(Long orderId, String message) {
        if (orderId == null || message == null || message.isBlank()) {
            return;
        }
        Set<Session> sessions = ORDER_SESSIONS.get(orderId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }

        for (Session session : sessions) {
            if (!session.isOpen()) {
                removeSession(session);
                continue;
            }
            try {
                session.getAsyncRemote().sendText(message);
            } catch (RuntimeException ignored) {
                removeSession(session);
            }
        }
    }

    private static void removeSession(Session session) {
        if (session == null) {
            return;
        }
        Object rawOrderId = session.getUserProperties().get(ORDER_ID_KEY);
        if (!(rawOrderId instanceof Long orderId)) {
            return;
        }
        ORDER_SESSIONS.computeIfPresent(orderId, (id, sessions) -> {
            sessions.remove(session);
            return sessions.isEmpty() ? null : sessions;
        });
    }
}
