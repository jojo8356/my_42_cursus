package edu.school21.cinema.servlets;

import edu.school21.cinema.listeners.ApplicationContextListener;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import org.springframework.context.ApplicationContext;

public abstract class AbstractSpringServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    public final void init() throws ServletException {
        Object attribute = getServletContext().getAttribute(
                ApplicationContextListener.CONTEXT_ATTRIBUTE);
        if (!(attribute instanceof ApplicationContext)) {
            throw new ServletException("Spring application context is not available.");
        }
        initialize((ApplicationContext) attribute);
    }

    protected abstract void initialize(ApplicationContext context) throws ServletException;
}
