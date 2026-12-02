package edu.school21.cinema.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.school21.cinema.TestSupport;
import edu.school21.cinema.models.User;
import edu.school21.cinema.models.UserCredentials;
import edu.school21.cinema.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthenticationServiceTest {
    private JdbcTemplate jdbcTemplate;
    private PasswordEncoder passwordEncoder;
    private UserRepository userRepository;
    private AuthenticationService authenticationService;

    @BeforeEach
    void setUp() {
        jdbcTemplate = TestSupport.newJdbcTemplate();
        passwordEncoder = new BCryptPasswordEncoder(4);
        userRepository = new UserRepository(jdbcTemplate);
        authenticationService = new AuthenticationService(userRepository, passwordEncoder);
    }

    @Test
    void registrationPersistsAnEncodedPasswordAndNormalizesEmail() {
        User user = authenticationService.register(
                "Ada", "Lovelace", "+33 6 00 00 00 42", "ADA@EXAMPLE.COM", "CinemaPass42");

        assertTrue(user.getId() > 0);
        assertEquals("ada@example.com", user.getEmail());
        UserCredentials stored = userRepository.findCredentialsByEmail("ada@example.com");
        assertNotNull(stored);
        assertNotEquals("CinemaPass42", stored.getPasswordHash());
        assertTrue(stored.getPasswordHash().startsWith("$2a$"));
        assertTrue(passwordEncoder.matches("CinemaPass42", stored.getPasswordHash()));
    }

    @Test
    void authenticationReturnsOnlyTheMatchingUser() {
        User registered = authenticationService.register(
                "Ada", "Lovelace", "+33 6 00 00 00 42", "ada@example.com", "CinemaPass42");

        User authenticated = authenticationService.authenticate(" ADA@EXAMPLE.COM ", "CinemaPass42");

        assertNotNull(authenticated);
        assertEquals(registered.getId(), authenticated.getId());
        assertNull(authenticationService.authenticate("ada@example.com", "wrong-password"));
        assertNull(authenticationService.authenticate("missing@example.com", "CinemaPass42"));
        assertNull(authenticationService.authenticate(null, "CinemaPass42"));
    }

    @Test
    void duplicateEmailIsRejectedWithoutCreatingAnotherAccount() {
        authenticationService.register(
                "Ada", "Lovelace", "+33 6 00 00 00 42", "ada@example.com", "CinemaPass42");

        RegistrationException exception = assertThrows(RegistrationException.class,
                () -> authenticationService.register("Grace", "Hopper", "+1 202 555 0101",
                        "ADA@example.com", "AnotherPass42"));

        assertTrue(exception.getMessage().contains("already exists"));
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
    }

    @Test
    void invalidRegistrationFieldsAreRejectedBeforePersistence() {
        assertThrows(RegistrationException.class, () -> authenticationService.register(
                "", "Lovelace", "+33 6 00 00 00 42", "ada@example.com", "CinemaPass42"));
        assertThrows(RegistrationException.class, () -> authenticationService.register(
                "Ada", "Lovelace", "12", "ada@example.com", "CinemaPass42"));
        assertThrows(RegistrationException.class, () -> authenticationService.register(
                "Ada", "Lovelace", "+33 6 00 00 00 42", "not-an-email", "CinemaPass42"));
        assertThrows(RegistrationException.class, () -> authenticationService.register(
                "Ada", "Lovelace", "+33 6 00 00 00 42", "ada@example.com", "short"));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
    }
}
