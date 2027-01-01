package com.fixgo.websocket;

import com.fixgo.model.dao.AccountDAO;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.Role;
import jakarta.servlet.http.HttpSession;
import jakarta.websocket.CloseReason;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Kênh WebSocket báo cho thợ biết khi danh sách đơn mời thay đổi.
@ServerEndpoint(value = "/technician/offers/socket", configurator = HttpSessionConfigurator.class)
public class TechnicianOfferSocket {
    private static final Map<Session, Long> sessions = new ConcurrentHashMap<>();

    @OnOpen
    public void onOpen(Session session, EndpointConfig config) throws IOException {
        HttpSession httpSession = (HttpSession) config.getUserProperties()
                .get(HttpSessionConfigurator.HTTP_SESSION_KEY);
        Account account = httpSession == null ? null : (Account) httpSession.getAttribute("account");
        if (account == null || account.getRole() != Role.TECHNICIAN
                || account.getStatus() != AccountStatus.ACTIVE
                || account.getUser() == null
                || !new AccountDAO().isActiveTechnician(account)) {
            session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Chưa đăng nhập tài khoản thợ"));
            return;
        }
        sessions.put(session, account.getUser().getUserId());
    }

    @OnClose
    public void onClose(Session session) {
        sessions.remove(session);
    }

    @OnError
    public void onError(Session session, Throwable error) {
        sessions.remove(session);
    }

    public static void offersChanged(Long technicianId) {
        if (technicianId == null) {
            return;
        }
        for (Map.Entry<Session, Long> entry : sessions.entrySet()) {
            if (!technicianId.equals(entry.getValue())) {
                continue;
            }
            Session session = entry.getKey();
            try {
                session.getAsyncRemote().sendText("offers");
            } catch (IllegalStateException e) {
                sessions.remove(session);
            }
        }
    }
}
