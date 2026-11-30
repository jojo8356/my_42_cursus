package fr._42.application;

import fr._42.config.ApplicationConfig;
import fr._42.services.UsersService;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(ApplicationConfig.class)) {
            UsersService service = context.getBean("usersService", UsersService.class);
            String password = service.signUp("new-user@example.test");
            System.out.println("Temporary password: " + password);
        }
    }
}
