package com.fixgo.websocket;

import jakarta.servlet.http.HttpSession;
import jakarta.websocket.HandshakeResponse;
import jakarta.websocket.server.HandshakeRequest;
import jakarta.websocket.server.ServerEndpointConfig;

import java.net.URI;
import java.util.List;
import java.util.Map;

// Hai kênh chỉ nhận phiên đăng nhập từ chính trang FixGo.
public class HttpSessionConfigurator extends ServerEndpointConfig.Configurator {
    public static final String HTTP_SESSION_KEY = "httpSession";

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
                if (session instanceof HttpSession) {
                    config.getUserProperties().put(HTTP_SESSION_KEY, session);
                }
                return;
            }
        }
    }
}
