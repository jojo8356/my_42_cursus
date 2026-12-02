package edu.school21.cinema.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import edu.school21.cinema.TestSupport;
import edu.school21.cinema.models.LoginHistoryEntry;
import edu.school21.cinema.models.User;
import edu.school21.cinema.repositories.LoginHistoryRepository;
import edu.school21.cinema.repositories.UserRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class LoginHistoryServiceTest {
    private JdbcTemplate jdbcTemplate;
    private User user;
    private AuthenticationService authenticationService;
    private LoginHistoryRepository historyRepository;

    @BeforeEach
    void setUp() {
        jdbcTemplate = TestSupport.newJdbcTemplate();
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
        UserRepository userRepository = new UserRepository(jdbcTemplate);
        historyRepository = new LoginHistoryRepository(jdbcTemplate);
        authenticationService = new AuthenticationService(userRepository, encoder, historyRepository);
        user = authenticationService.register("Ada", "Lovelace", "+33 6 00 00 00 42",
                "ada@example.com", "CinemaPass42");
    }

    @Test
    void onlySuccessfulAuthenticationIsRecordedWithItsRemoteAddress() {
        assertNull(authenticationService.authenticate(
                "ada@example.com", "incorrect-password", "192.0.2.10"));
        assertEquals(0, historyRepository.findByUserId(user.getId()).size());

        User authenticated = authenticationService.authenticate(
                "ADA@example.com", "CinemaPass42", "192.0.2.11");

        assertNotNull(authenticated);
        List<LoginHistoryEntry> entries = historyRepository.findByUserId(user.getId());
        assertEquals(1, entries.size());
        assertEquals("192.0.2.11", entries.get(0).getIpAddress());
        assertNotNull(entries.get(0).getAuthenticatedAt());
    }

    @Test
    void historyIsScopedToTheAccount() {
        User other = authenticationService.register("Grace", "Hopper", "+1 202 555 0101",
                "grace@example.com", "AnotherPass42");
        authenticationService.authenticate("ada@example.com", "CinemaPass42", "127.0.0.1");

        assertEquals(1, historyRepository.findByUserId(user.getId()).size());
        assertEquals(0, historyRepository.findByUserId(other.getId()).size());
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM login_history", Integer.class));
    }
}
