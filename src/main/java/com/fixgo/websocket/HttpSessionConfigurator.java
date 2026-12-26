package com.fixgo.websocket;

import jakarta.servlet.http.HttpSession;
import jakarta.websocket.HandshakeResponse;
import jakarta.websocket.server.HandshakeRequest;
import jakarta.websocket.server.ServerEndpointConfig;

/**
 * Truyền HttpSession vào thuộc tính kết nối WebSocket khi handshake.
 */
public class HttpSessionConfigurator extends ServerEndpointConfig.Configurator {
    static final String HTTP_SESSION_KEY = "httpSession";

    @Override
    public void modifyHandshake(ServerEndpointConfig sec,
                                HandshakeRequest request,
                                HandshakeResponse response) {
        Object session = request.getHttpSession();
        if (session instanceof HttpSession httpSession) {
            sec.getUserProperties().put(HTTP_SESSION_KEY, httpSession);
        }
    }
}
