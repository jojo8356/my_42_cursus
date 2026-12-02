package edu.school21.cinema.servlets;

import edu.school21.cinema.models.User;
import edu.school21.cinema.security.CsrfTokens;
import edu.school21.cinema.services.ProfileService;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.context.ApplicationContext;

@WebServlet(name = "ProfileServlet", urlPatterns = "/profile")
public final class ProfileServlet extends AbstractSpringServlet {
    private static final long serialVersionUID = 1L;

    private ProfileService profileService;

    @Override
    protected void initialize(ApplicationContext context) {
        profileService = context.getBean(ProfileService.class);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Object sessionUser = session == null ? null
                : session.getAttribute(User.SESSION_ATTRIBUTE);
        if (!(sessionUser instanceof User)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        User user = (User) sessionUser;
        request.setAttribute("user", user);
        request.setAttribute("authentications", profileService.getLoginHistory(user));
        request.setAttribute("images", profileService.getImages(user));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request.getSession()));
        request.setAttribute("uploadError", request.getParameter("uploadError"));
        request.getRequestDispatcher("/WEB-INF/jsp/profile.jsp").forward(request, response);
    }
}
