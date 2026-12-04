package edu.school21.cinema.services;

import org.springframework.stereotype.Component;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.UUID;

@Component
public class BrowserIdentityService {
    public static final String COOKIE_NAME = "cinema-browser-id";
    public static final String REQUEST_ATTRIBUTE = "cinemaBrowserId";
    private static final int MAX_AGE_SECONDS = 365 * 24 * 60 * 60;

    public String ensureIdentity(HttpServletRequest request, HttpServletResponse response) {
        String current = readCookie(request.getCookies());
        if (current != null) {
            return current;
        }
        String created = UUID.randomUUID().toString();
        StringBuilder header = new StringBuilder(COOKIE_NAME).append('=').append(created)
                .append("; Path=/; Max-Age=").append(MAX_AGE_SECONDS)
                .append("; HttpOnly; SameSite=Lax");
        if (request.isSecure()) {
            header.append("; Secure");
        }
        response.addHeader("Set-Cookie", header.toString());
        return created;
    }

    public static String readCookie(Cookie[] cookies) {
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (COOKIE_NAME.equals(cookie.getName()) && isCanonicalUuid(cookie.getValue())) {
                return UUID.fromString(cookie.getValue()).toString();
            }
        }
        return null;
    }

    public static boolean isCanonicalUuid(String value) {
        return value != null && value.matches(
                "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    }
}
