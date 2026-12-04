package edu.school21.cinema.interceptors;

import edu.school21.cinema.services.BrowserIdentityService;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Component
public class RequestIdentityInterceptor implements HandlerInterceptor {
    private final BrowserIdentityService identities;

    public RequestIdentityInterceptor(BrowserIdentityService identities) {
        this.identities = identities;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Content-Security-Policy",
                "default-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'; "
                        + "connect-src 'self' ws: wss:; object-src 'none'; base-uri 'self'; "
                        + "frame-ancestors 'none'; form-action 'self'");
        String browserId = identities.ensureIdentity(request, response);
        request.setAttribute(BrowserIdentityService.REQUEST_ATTRIBUTE, browserId);
        return true;
    }
}
