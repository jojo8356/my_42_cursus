package edu.school21.cinema.servlets;

import edu.school21.cinema.models.User;
import edu.school21.cinema.security.CsrfTokens;
import edu.school21.cinema.services.AuthenticationService;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.context.ApplicationContext;

@WebServlet(name = "SignInServlet", urlPatterns = "/signIn")
public final class SignInServlet extends AbstractSpringServlet {
    private static final long serialVersionUID = 1L;

    private AuthenticationService authenticationService;

    @Override
    protected void initialize(ApplicationContext context) {
        authenticationService = context.getBean(AuthenticationService.class);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("loginError", "1".equals(request.getParameter("error")));
        request.setAttribute("registered", "1".equals(request.getParameter("registered")));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request.getSession()));
        request.getRequestDispatcher("/WEB-INF/jsp/signIn.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        User user = authenticationService.authenticate(
                request.getParameter("email"), request.getParameter("password"),
                request.getRemoteAddr());
        if (user == null) {
            response.sendRedirect(response.encodeRedirectURL(
                    request.getContextPath() + "/signIn?error=1"));
            return;
        }
        HttpSession oldSession = request.getSession(false);
        if (oldSession != null) {
            oldSession.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setAttribute(User.SESSION_ATTRIBUTE, user);
        CsrfTokens.ensureToken(session);
        response.sendRedirect(response.encodeRedirectURL(
                request.getContextPath() + "/profile"));
    }
}
