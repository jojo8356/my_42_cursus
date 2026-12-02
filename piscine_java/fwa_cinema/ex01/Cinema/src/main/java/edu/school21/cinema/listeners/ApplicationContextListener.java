package edu.school21.cinema.listeners;

import edu.school21.cinema.config.ApplicationConfig;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;

public final class ApplicationContextListener implements ServletContextListener {
    public static final String CONTEXT_ATTRIBUTE = "springContext";

    private ConfigurableApplicationContext applicationContext;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.register(ApplicationConfig.class);
        context.refresh();
        applicationContext = context;
        event.getServletContext().setAttribute(CONTEXT_ATTRIBUTE, context);
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        event.getServletContext().removeAttribute(CONTEXT_ATTRIBUTE);
        if (applicationContext != null) {
            applicationContext.close();
            applicationContext = null;
        }
    }
}
