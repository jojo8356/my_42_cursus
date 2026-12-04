package edu.school21.cinema.config;

import edu.school21.cinema.services.BrowserIdentityService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;
import java.util.UUID;

@Component
public class BrowserIdentityHandshakeInterceptor implements HandshakeInterceptor {
    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        String browserId = readCookie(request.getHeaders().getFirst(HttpHeaders.COOKIE));
        if (browserId == null) {
            browserId = UUID.randomUUID().toString();
            String cookie = BrowserIdentityService.COOKIE_NAME + "=" + browserId
                    + "; Path=/; Max-Age=31536000; HttpOnly; SameSite=Lax";
            if ("https".equalsIgnoreCase(request.getURI().getScheme())) {
                cookie += "; Secure";
            }
            response.getHeaders().add(HttpHeaders.SET_COOKIE, cookie);
        }
        attributes.put(BrowserIdentityService.REQUEST_ATTRIBUTE, browserId);
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
    }

    private static String readCookie(String header) {
        if (header == null || header.trim().isEmpty()) {
            return null;
        }
        String[] pieces = header.split(";");
        for (String piece : pieces) {
            int separator = piece.indexOf('=');
            if (separator <= 0) {
                continue;
            }
            String name = piece.substring(0, separator).trim();
            String value = piece.substring(separator + 1).trim();
            if (BrowserIdentityService.COOKIE_NAME.equals(name)
                    && BrowserIdentityService.isCanonicalUuid(value)) {
                return UUID.fromString(value).toString();
            }
        }
        return null;
    }
}
