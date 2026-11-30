package fr._42.services;

import fr._42.config.TestApplicationConfig;
import fr._42.models.User;
import fr._42.repositories.UsersRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UsersServiceImplTest {
    @Test
    void signUpReturnsAndPersistsANewTemporaryPassword() {
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(TestApplicationConfig.class)) {
            UsersService service = context.getBean("usersService", UsersService.class);
            UsersRepository repository = context.getBean(
                    "usersRepositoryJdbcTemplate", UsersRepository.class);

            String temporaryPassword = service.signUp("new@example.test");
            assertNotNull(temporaryPassword);
            assertTrue(temporaryPassword.matches("[A-Za-z0-9]{16}"));
            User saved = repository.findByEmail("new@example.test").orElseThrow();
            assertNotNull(saved.getId());
            assertEquals(temporaryPassword, saved.getPassword());
        }
    }

    @Test
    void duplicateOrInvalidEmailIsRejectedWithoutOverwritingExistingAccount() {
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(TestApplicationConfig.class)) {
            UsersService service = context.getBean("usersService", UsersService.class);
            UsersRepository repository = context.getBean(
                    "usersRepositoryJdbcTemplate", UsersRepository.class);
            User before = repository.findByEmail("existing@example.test").orElseThrow();

            assertThrows(IllegalArgumentException.class,
                    () -> service.signUp("existing@example.test"));
            assertThrows(IllegalArgumentException.class, () -> service.signUp("  "));
            assertThrows(IllegalArgumentException.class, () -> service.signUp(null));
            assertEquals(before, repository.findByEmail("existing@example.test").orElseThrow());
        }
    }
}
