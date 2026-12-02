package fr._42.sockets.services;

import fr._42.sockets.config.TestApplicationConfig;
import fr._42.sockets.models.User;
import fr._42.sockets.repositories.UsersRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UsersServiceIntegrationTest {
    @Test
    void signupPersistsOnlyBcryptHashAndRejectsDuplicateAndInvalidCredentials() {
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(TestApplicationConfig.class)) {
            UsersService service = context.getBean(UsersService.class);
            UsersRepository repository = context.getBean(UsersRepository.class);
            PasswordEncoder encoder = context.getBean(PasswordEncoder.class);
            String rawPassword = "qwerty007";

            service.signUp("Marsel", rawPassword);
            User user = repository.findByUsername("Marsel").orElseThrow();
            assertNotEquals(rawPassword, user.passwordHash());
            assertTrue(encoder.matches(rawPassword, user.passwordHash()));
            assertEquals(60, user.passwordHash().length());

            assertThrows(IllegalArgumentException.class,
                    () -> service.signUp("Marsel", "different-pass"));
            assertThrows(IllegalArgumentException.class,
                    () -> service.signUp("ab", "qwerty007"));
            assertThrows(IllegalArgumentException.class,
                    () -> service.signUp("Another", "short"));
            assertThrows(IllegalArgumentException.class,
                    () -> service.signUp("Bad Name", "qwerty007"));
            assertEquals(1, repository.findByUsername("Marsel").stream().count());
            assertEquals(user, service.signIn("Marsel", rawPassword));
            assertThrows(IllegalArgumentException.class,
                    () -> service.signIn("Marsel", "wrong-password"));
            assertThrows(IllegalArgumentException.class,
                    () -> service.signIn("missing-user", rawPassword));
        }
    }
}
