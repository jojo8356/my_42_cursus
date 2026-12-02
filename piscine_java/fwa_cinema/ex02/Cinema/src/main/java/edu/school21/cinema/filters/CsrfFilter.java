package edu.school21.cinema.filters;

import edu.school21.cinema.security.CsrfTokens;
import java.io.IOException;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

public final class CsrfFilter implements Filter {
    @Override
    public void init(FilterConfig filterConfig) {
    }

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse,
                         FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;
        String method = request.getMethod();
        if ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)
                || "OPTIONS".equalsIgnoreCase(method)) {
            chain.doFilter(servletRequest, servletResponse);
            return;
        }
        request.setCharacterEncoding("UTF-8");
        HttpSession session = request.getSession(false);
        Object expected = session == null ? null
                : session.getAttribute(CsrfTokens.SESSION_ATTRIBUTE);
        String supplied;
        try {
            supplied = request.getParameter("csrfToken");
        } catch (IllegalStateException exception) {
            response.sendError(413, "Request exceeds the configured upload size limit.");
            return;
        }
        if (!CsrfTokens.matches(expected, supplied)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        chain.doFilter(servletRequest, servletResponse);
    }

    @Override
    public void destroy() {
    }
}
