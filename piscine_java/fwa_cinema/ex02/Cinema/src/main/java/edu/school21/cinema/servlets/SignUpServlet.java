package edu.school21.cinema.servlets;

import edu.school21.cinema.security.CsrfTokens;
import edu.school21.cinema.services.AuthenticationService;
import edu.school21.cinema.services.RegistrationException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.ApplicationContext;

@WebServlet(name = "SignUpServlet", urlPatterns = "/signUp")
public final class SignUpServlet extends AbstractSpringServlet {
    private static final long serialVersionUID = 1L;

    private AuthenticationService authenticationService;

    @Override
    protected void initialize(ApplicationContext context) {
        authenticationService = context.getBean(AuthenticationService.class);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request.getSession()));
        request.getRequestDispatcher("/WEB-INF/jsp/signUp.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        try {
            authenticationService.register(
                    request.getParameter("firstName"),
                    request.getParameter("lastName"),
                    request.getParameter("phone"),
                    request.getParameter("email"),
                    request.getParameter("password"));
            response.sendRedirect(response.encodeRedirectURL(
                    request.getContextPath() + "/signIn?registered=1"));
        } catch (RegistrationException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            request.setAttribute("registrationError", exception.getMessage());
            request.setAttribute("csrfToken", CsrfTokens.ensureToken(request.getSession()));
            request.getRequestDispatcher("/WEB-INF/jsp/signUp.jsp").forward(request, response);
        }
    }
}
