package edu.school21.cinema.filters;

import edu.school21.cinema.models.User;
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

public final class AuthenticationFilter implements Filter {
    @Override
    public void init(FilterConfig filterConfig) {
    }

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse,
                         FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;
        String path = request.getServletPath();
        if (path == null || path.isEmpty()) {
            path = "/";
        }
        HttpSession session = request.getSession(false);
        boolean authenticated = session != null
                && session.getAttribute(User.SESSION_ATTRIBUTE) instanceof User;

        if ("/signIn".equals(path) || "/signUp".equals(path)) {
            if (authenticated) {
                redirectToProfile(request, response);
                return;
            }
            chain.doFilter(servletRequest, servletResponse);
            return;
        }
        if ("/".equals(path)) {
            if (authenticated) {
                redirectToProfile(request, response);
                return;
            }
            chain.doFilter(servletRequest, servletResponse);
            return;
        }
        if (!authenticated) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        chain.doFilter(servletRequest, servletResponse);
    }

    @Override
    public void destroy() {
    }

    private static void redirectToProfile(HttpServletRequest request,
                                          HttpServletResponse response) throws IOException {
        String location = request.getContextPath() + "/profile";
        response.sendRedirect(response.encodeRedirectURL(location));
    }
}
