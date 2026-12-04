package edu.school21.cinema.interceptors;

import edu.school21.cinema.services.CsrfTokenService;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

@Component
public class CsrfInterceptor implements HandlerInterceptor {
    private static final Set<String> SAFE_METHODS = new HashSet<String>(
            Arrays.asList("GET", "HEAD", "OPTIONS", "TRACE"));
    private final CsrfTokenService csrfTokens;

    public CsrfInterceptor(CsrfTokenService csrfTokens) {
        this.csrfTokens = csrfTokens;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String method = request.getMethod().toUpperCase(Locale.ROOT);
        if (SAFE_METHODS.contains(method)) {
            return true;
        }
        String submitted = request.getParameter("_csrf");
        if (submitted == null) {
            submitted = request.getHeader("X-CSRF-Token");
        }
        if (!csrfTokens.isValid(request, submitted)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Missing or invalid CSRF token.");
            return false;
        }
        return true;
    }
}
