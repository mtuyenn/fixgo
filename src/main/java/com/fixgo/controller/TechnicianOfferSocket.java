package com.fixgo.controller;

import com.fixgo.controller.TechnicianOrderServlet.ReadyLocation;
import com.fixgo.model.dao.AccountDAO;
import com.fixgo.model.entity.common.Location;
import com.fixgo.model.entity.identity.Account;
import com.fixgo.model.enumeration.AccountStatus;
import com.fixgo.model.enumeration.Role;
import com.fixgo.util.OfferEvents;
import jakarta.servlet.http.HttpSession;
import jakarta.websocket.CloseReason;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.HandshakeResponse;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.HandshakeRequest;
import jakarta.websocket.server.ServerEndpoint;
import jakarta.websocket.server.ServerEndpointConfig;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;

@ServerEndpoint(value = "/technician/orders/socket", configurator = TechnicianOfferSocket.Handshake.class)
public class TechnicianOfferSocket {
    private static final String HTTP_SESSION = "httpSession";
    private final Runnable offerChanged = () -> {
        sendOffers();
    };
    private final AccountDAO accountDAO = new AccountDAO();

    private Session socket;
    private HttpSession httpSession;
    private Long technicianId;
    private ReadyLocation readyLocation;

    @OnOpen
    public void open(Session socket, EndpointConfig config) {
        this.socket = socket;
        httpSession = (HttpSession) config.getUserProperties().get(HTTP_SESSION);
        Account account = signedInTechnician();
        if (!isActive(account)) {
            close(CloseReason.CloseCodes.VIOLATED_POLICY);
            return;
        }
        technicianId = account.getUser().getUserId();
        readyLocation = sessionLocation();
        if (readyLocation == null) {
            close(CloseReason.CloseCodes.VIOLATED_POLICY);
            return;
        }
        if (readyLocation.current(technicianId) == null) {
            close(CloseReason.CloseCodes.VIOLATED_POLICY);
            return;
        }

        // Một tab mất mạng không được giữ luồng điều phối quá lâu khi gửi tin.
        socket.getUserProperties().put("org.apache.tomcat.websocket.BLOCKING_SEND_TIMEOUT", 1_000L);
        OfferEvents.subscribe(technicianId, offerChanged);
        sendOffers();
    }

    @OnMessage(maxMessageSize = 128)
    public void receiveLocation(String message) {
        Account account = signedInTechnician();
        if (!ownsReadyLocation(account) || !isActive(account)) {
            close(CloseReason.CloseCodes.VIOLATED_POLICY);
            return;
        }

        String[] messageParts = message.split(",", -1);
        if (messageParts.length != 3 || !"gps".equals(messageParts[0])) {
            close(CloseReason.CloseCodes.VIOLATED_POLICY);
            return;
        }

        String latitudeText = messageParts[1];
        String longitudeText = messageParts[2];
        Location location = TechnicianOrderServlet.readLocation(latitudeText, longitudeText);
        if (location == null) {
            close(CloseReason.CloseCodes.VIOLATED_POLICY);
            return;
        }

        if (!readyLocation.update(location)) {
            close(CloseReason.CloseCodes.VIOLATED_POLICY);
        }
    }

    private void sendOffers() {
        if (!ownsReadyLocation(signedInTechnician())) {
            close(CloseReason.CloseCodes.VIOLATED_POLICY);
            return;
        }
        send("offers");
    }

    private boolean ownsReadyLocation(Account account) {
        if (account == null || readyLocation == null) {
            return false;
        }
        if (!account.getUser().getUserId().equals(technicianId)) {
            return false;
        }
        if (readyLocation != sessionLocation()) {
            return false;
        }
        return readyLocation.current(technicianId) != null;
    }

    private Account signedInTechnician() {
        if (httpSession == null) {
            return null;
        }
        try {
            Account account = (Account) httpSession.getAttribute("account");
            if (account != null && account.getRole() == Role.TECHNICIAN
                    && account.getStatus() == AccountStatus.ACTIVE && account.getUser() != null) {
                return account;
            }
        } catch (IllegalStateException ignored) {
            // Phiên đã hết hạn hoặc người dùng vừa đăng xuất.
        }
        return null;
    }

    private boolean isActive(Account account) {
        if (account == null) {
            return false;
        }
        Account savedAccount = accountDAO.findByEmail(account.getEmail());
        if (savedAccount == null || !savedAccount.getAccountId().equals(account.getAccountId())) {
            return false;
        }
        return savedAccount.getStatus() == AccountStatus.ACTIVE && savedAccount.getRole() == Role.TECHNICIAN;
    }

    private ReadyLocation sessionLocation() {
        try {
            return (ReadyLocation) httpSession.getAttribute(TechnicianOrderServlet.GPS_SESSION);
        } catch (IllegalStateException ignored) {
            return null;
        }
    }

    // Nhiều luồng có thể báo thay đổi lời mời cho cùng một kết nối.
    private synchronized void send(String message) {
        try {
            if (socket.isOpen()) {
                socket.getBasicRemote().sendText(message);
            }
        } catch (IOException | IllegalStateException e) {
            close(CloseReason.CloseCodes.UNEXPECTED_CONDITION);
        }
    }

    @OnClose
    public void removeSubscription() {
        if (technicianId != null) {
            OfferEvents.unsubscribe(technicianId, offerChanged);
        }
    }

    @OnError
    public void onError(Session session, Throwable error) {
        close(CloseReason.CloseCodes.UNEXPECTED_CONDITION);
    }

    private void close(CloseReason.CloseCode code) {
        removeSubscription();
        try {
            if (socket != null && socket.isOpen()) {
                socket.close(new CloseReason(code, ""));
            }
        } catch (IOException ignored) {
            // Kết nối đã ngắt.
        }
    }

    public static class Handshake extends ServerEndpointConfig.Configurator {
        @Override
        public void modifyHandshake(ServerEndpointConfig config, HandshakeRequest request, HandshakeResponse response) {
            URI requestUri = request.getRequestURI();
            String requestScheme = requestUri.getScheme();
            String originScheme = "http";
            if ("https".equals(requestScheme) || "wss".equals(requestScheme)) {
                originScheme = "https";
            }
            String expectedOrigin = originScheme + "://" + requestUri.getRawAuthority();

            // Chỉ dùng cookie đăng nhập cho kết nối mở từ chính trang FixGo.
            for (Map.Entry<String, List<String>> header : request.getHeaders().entrySet()) {
                if (!"Origin".equalsIgnoreCase(header.getKey())) {
                    continue;
                }

                List<String> originValues = header.getValue();
                if (originValues.size() == 1 && expectedOrigin.equalsIgnoreCase(originValues.getFirst())) {
                    Object session = request.getHttpSession();
                    if (session != null) {
                        config.getUserProperties().put(HTTP_SESSION, session);
                    }
                    return;
                }
            }
        }
    }
}
