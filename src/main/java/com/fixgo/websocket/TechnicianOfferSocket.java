package com.fixgo.websocket;

import com.fixgo.model.dao.AccountDAO;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.util.ReadyLocation;
import jakarta.servlet.http.HttpSession;
import jakarta.websocket.CloseReason;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@ServerEndpoint(value = "/technician/orders/socket", configurator = HttpSessionConfigurator.class)
public class TechnicianOfferSocket {
    // Mỗi tab có một kết nối riêng. Một thợ có thể mở nhiều tab.
    private static final Set<TechnicianOfferSocket> connections = ConcurrentHashMap.newKeySet();
    private Session socket;
    private HttpSession httpSession;
    private Long technicianId;

    @OnOpen
    public void open(Session socket, EndpointConfig config) {
        this.socket = socket;
        httpSession = (HttpSession) config.getUserProperties().get(HttpSessionConfigurator.HTTP_SESSION_KEY);
        Account account = readyAccount();
        if (account == null || !new AccountDAO().isActiveTechnician(account)) {
            close();
            return;
        }
        subscribe(account.getUser().getUserId());
        sendOffers();
    }

    protected void subscribe(Long id) {
        technicianId = id;
        connections.add(this);
    }

    public static void offersChanged(Long id) {
        if (id == null) return;
        for (TechnicianOfferSocket connection : connections) {
            if (id.equals(connection.technicianId)) connection.sendOffers();
        }
    }

    // WebSocket có thể còn mở khi thợ đăng xuất, đổi tài khoản hoặc tắt GPS.
    private Account readyAccount() {
        if (httpSession == null) return null;
        try {
            Account account = (Account) httpSession.getAttribute("account");
            Object gps = httpSession.getAttribute(ReadyLocation.KEY);
            if (account != null && account.getRole() == Role.TECHNICIAN
                    && account.getStatus() == AccountStatus.ACTIVE && account.getUser() != null
                    && gps instanceof ReadyLocation ready && ready.belongsTo(account.getUser().getUserId())) {
                return account;
            }
        } catch (IllegalStateException ignored) {
            // Phiên đã hết hạn.
        }
        return null;
    }

    protected void sendOffers() {
        Account account = readyAccount();
        if (account == null || !technicianId.equals(account.getUser().getUserId())) {
            close();
            return;
        }
        try {
            socket.getAsyncRemote().sendText("offers");
        } catch (IllegalStateException e) {
            close();
        }
    }

    @OnClose
    public void removeSubscription() {
        connections.remove(this);
    }

    @OnError
    public void onError(Session session, Throwable error) {
        close();
    }

    private void close() {
        removeSubscription();
        try {
            if (socket != null && socket.isOpen()) {
                socket.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, ""));
            }
        } catch (IOException ignored) {
            // Kết nối đã ngắt.
        }
    }
}
