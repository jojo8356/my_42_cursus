package edu.school21.cinema.config;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.school21.cinema.models.User;
import edu.school21.cinema.services.AuthenticationService;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.security.crypto.password.PasswordEncoder;

class ApplicationConfigTest {
    @Test
    void contextInitializesDatabaseAndPublishesCoreServices() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        Map<String, Object> properties = new HashMap<>();
        properties.put("db.url", "jdbc:h2:mem:context"
                + UUID.randomUUID().toString().replace("-", "")
                + ";DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE");
        context.getEnvironment().getPropertySources().addFirst(
                new MapPropertySource("test", properties));
        context.register(ApplicationConfig.class);
        context.refresh();
        ConfigurableApplicationContext configurableContext = context;
        try {
            AuthenticationService service = configurableContext.getBean(AuthenticationService.class);
            PasswordEncoder encoder = configurableContext.getBean(PasswordEncoder.class);
            User demo = service.authenticate("ada@example.com", "CinemaDemo2026!");
            assertNotNull(demo);
            assertTrue(encoder.matches("CinemaDemo2026!",
                    configurableContext.getBean(org.springframework.jdbc.core.JdbcTemplate.class)
                            .queryForObject("SELECT password_hash FROM users WHERE email = ?",
                                    String.class, "ada@example.com")));
        } finally {
            configurableContext.close();
        }
    }
}
