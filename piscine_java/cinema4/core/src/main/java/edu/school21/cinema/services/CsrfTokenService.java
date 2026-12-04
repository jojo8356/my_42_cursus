package edu.school21.cinema.services;

import org.springframework.stereotype.Component;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class CsrfTokenService {
    public static final String SESSION_ATTRIBUTE = "cinemaCsrfToken";
    private final SecureRandom random = new SecureRandom();

    public String token(HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        Object existing = session.getAttribute(SESSION_ATTRIBUTE);
        if (existing instanceof String && ((String) existing).length() >= 40) {
            return (String) existing;
        }
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String created = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        session.setAttribute(SESSION_ATTRIBUTE, created);
        return created;
    }

    public boolean isValid(HttpServletRequest request, String submitted) {
        if (submitted == null || submitted.isEmpty()) {
            return false;
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return false;
        }
        Object expected = session.getAttribute(SESSION_ATTRIBUTE);
        if (!(expected instanceof String)) {
            return false;
        }
        return MessageDigest.isEqual(((String) expected).getBytes(java.nio.charset.StandardCharsets.UTF_8),
                submitted.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
