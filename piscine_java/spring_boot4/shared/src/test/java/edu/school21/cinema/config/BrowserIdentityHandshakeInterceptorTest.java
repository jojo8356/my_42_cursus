package edu.school21.cinema.config;

import edu.school21.cinema.services.BrowserIdentityService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BrowserIdentityHandshakeInterceptorTest {
    private final BrowserIdentityHandshakeInterceptor interceptor = new BrowserIdentityHandshakeInterceptor();

    @Test
    void createsSecureHttpOnlyCookieForHttpsHandshake() throws Exception {
        HttpHeaders requestHeaders = new HttpHeaders();
        HttpHeaders responseHeaders = new HttpHeaders();
        ServerHttpRequest request = request("https://cinema.example/ws", requestHeaders);
        ServerHttpResponse response = response(responseHeaders);
        Map<String, Object> attributes = new HashMap<String, Object>();

        assertTrue(interceptor.beforeHandshake(request, response, mock(WebSocketHandler.class), attributes));

        String identity = (String) attributes.get(BrowserIdentityService.REQUEST_ATTRIBUTE);
        assertTrue(BrowserIdentityService.isCanonicalUuid(identity));
        String cookie = responseHeaders.getFirst(HttpHeaders.SET_COOKIE);
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("SameSite=Lax"));
        assertTrue(cookie.contains("; Secure"));
    }

    @Test
    void reusesOnlyAValidCookieAndReplacesMalformedIdentity() throws Exception {
        String existing = UUID.randomUUID().toString();
        HttpHeaders validHeaders = new HttpHeaders();
        validHeaders.add(HttpHeaders.COOKIE, BrowserIdentityService.COOKIE_NAME + "=" + existing);
        HttpHeaders validResponseHeaders = new HttpHeaders();
        Map<String, Object> validAttributes = new HashMap<String, Object>();

        interceptor.beforeHandshake(request("http://cinema.example/ws", validHeaders),
                response(validResponseHeaders), mock(WebSocketHandler.class), validAttributes);

        assertEquals(existing, validAttributes.get(BrowserIdentityService.REQUEST_ATTRIBUTE));
        assertFalse(validResponseHeaders.containsKey(HttpHeaders.SET_COOKIE));

        HttpHeaders invalidHeaders = new HttpHeaders();
        invalidHeaders.add(HttpHeaders.COOKIE, BrowserIdentityService.COOKIE_NAME + "=../../invalid");
        HttpHeaders invalidResponseHeaders = new HttpHeaders();
        Map<String, Object> invalidAttributes = new HashMap<String, Object>();

        interceptor.beforeHandshake(request("http://cinema.example/ws", invalidHeaders),
                response(invalidResponseHeaders), mock(WebSocketHandler.class), invalidAttributes);

        String replacement = (String) invalidAttributes.get(BrowserIdentityService.REQUEST_ATTRIBUTE);
        assertTrue(BrowserIdentityService.isCanonicalUuid(replacement));
        assertTrue(invalidResponseHeaders.containsKey(HttpHeaders.SET_COOKIE));
    }

    private static ServerHttpRequest request(String uri, HttpHeaders headers) {
        ServerHttpRequest request = mock(ServerHttpRequest.class);
        when(request.getURI()).thenReturn(URI.create(uri));
        when(request.getHeaders()).thenReturn(headers);
        return request;
    }

    private static ServerHttpResponse response(HttpHeaders headers) {
        ServerHttpResponse response = mock(ServerHttpResponse.class);
        when(response.getHeaders()).thenReturn(headers);
        return response;
    }
}
