package edu.school21.cinema;

import edu.school21.cinema.dto.RegistrationForm;
import edu.school21.cinema.exceptions.EmailDeliveryException;
import edu.school21.cinema.models.AccountStatus;
import edu.school21.cinema.models.User;
import edu.school21.cinema.models.UserRole;
import edu.school21.cinema.repositories.UserRepository;
import edu.school21.cinema.services.ConfirmationEmailSender;
import edu.school21.cinema.services.ConfirmationTokens;
import edu.school21.cinema.services.CinemaUserDetails;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = Ex02Application.class)
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class Ex02EmailConfirmationIntegrationTest {
    private static final String DATABASE_URL = "jdbc:h2:mem:boot4-ex02-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
    private static final String STORAGE_PATH = Paths.get(System.getProperty("java.io.tmpdir"),
            "boot4-ex02-" + UUID.randomUUID()).toAbsolutePath().toString();

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private ConfirmationEmailSender emailSender;

    @DynamicPropertySource
    static void testProperties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> DATABASE_URL);
        properties.add("cinema.storage.path", () -> STORAGE_PATH);
        properties.add("cinema.admin.initial-password", () -> "Admin!2026");
        properties.add("cinema.admin.email", () -> "admin@cinema.local");
        properties.add("cinema.public-base-url", () -> "https://cinema.example.test");
    }

    @Test
    void registrationPersistsAnUnconfirmedUserAndSendsAUuidConfirmationToken() throws Exception {
        String email = uniqueEmail();

        mockMvc.perform(post("/signUp").with(csrf())
                        .param("firstName", "Ada")
                        .param("lastName", "Lovelace")
                        .param("email", email)
                        .param("phone", "+7(777)777777")
                        .param("password", "Cinema!2026")
                        .param("passwordConfirmation", "Cinema!2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/signUp?checkEmail"));

        User created = users.findByEmailIgnoreCase(email).orElseThrow(AssertionError::new);
        assertEquals(AccountStatus.NOT_CONFIRMED, created.getConfirmationStatus());
        assertEquals(UserRole.USER, created.getRole());
        assertTrue(passwordEncoder.matches("Cinema!2026", created.getPasswordHash()));
        assertNotNull(created.getConfirmationTokenHash());
        org.mockito.ArgumentCaptor<String> token = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(email), token.capture(), eq(Locale.ENGLISH));
        assertTrue(ConfirmationTokens.isCanonicalUuid(token.getValue()));
        assertNotEquals(token.getValue(), created.getConfirmationTokenHash());
    }

    @Test
    void pendingAccountsCannotAuthenticateUntilTheLinkIsConfirmedAndTokensAreSingleUse() throws Exception {
        String email = uniqueEmail();
        RegistrationResult registration = register(email);
        User beforeConfirmation = users.findByEmailIgnoreCase(email).orElseThrow(AssertionError::new);
        assertEquals(AccountStatus.NOT_CONFIRMED, beforeConfirmation.getConfirmationStatus());

        mockMvc.perform(formLogin("/signIn").user("username", email)
                        .password("password", "Cinema!2026").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/signIn?error"));

        mockMvc.perform(get("/confirm/" + registration.token))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/signIn?confirmed"));
        User confirmed = users.findByEmailIgnoreCase(email).orElseThrow(AssertionError::new);
        assertEquals(AccountStatus.CONFIRMED, confirmed.getConfirmationStatus());
        assertEquals(null, confirmed.getConfirmationTokenHash());
        assertEquals(null, confirmed.getConfirmationExpiresAt());

        mockMvc.perform(get("/confirm/" + registration.token))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("already been used")));
        mockMvc.perform(formLogin("/signIn").user("username", email)
                        .password("password", "Cinema!2026").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"));
    }

    @Test
    void invalidExpiredAndMalformedLinksNeverActivateAnAccount() throws Exception {
        String expiredEmail = uniqueEmail();
        String expiredToken = ConfirmationTokens.newToken();
        User expired = new User("Test", "Expired", expiredEmail, "+1(555)5551234",
                passwordEncoder.encode("Cinema!2026"), UserRole.USER, AccountStatus.NOT_CONFIRMED,
                ConfirmationTokens.sha256(expiredToken), LocalDateTime.now().minusMinutes(5));
        users.saveAndFlush(expired);

        mockMvc.perform(get("/confirm/" + expiredToken))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("invalid, expired")));
        mockMvc.perform(get("/confirm/not-a-uuid"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("invalid, expired")));
        assertEquals(AccountStatus.NOT_CONFIRMED,
                users.findByEmailIgnoreCase(expiredEmail).orElseThrow(AssertionError::new).getConfirmationStatus());
    }

    @Test
    void administratorIsProvisionedConfirmedByDefaultAndKeepsTheAdminRole() {
        User administrator = users.findByEmailIgnoreCase("admin@cinema.local").orElseThrow(AssertionError::new);
        assertEquals(AccountStatus.CONFIRMED, administrator.getConfirmationStatus());
        assertEquals(UserRole.ADMIN, administrator.getRole());
        assertTrue(passwordEncoder.matches("Admin!2026", administrator.getPasswordHash()));
    }

    @Test
    void bootstrappedConfirmedAdministratorCanSignInToTheManagementArea() throws Exception {
        mockMvc.perform(formLogin("/signIn")
                        .user("username", "admin@cinema.local")
                        .password("password", "Admin!2026")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/panel/halls"));
    }

    @Test
    void smtpFailureDoesNotLeaveAnUnconfirmedOrphanAccount() throws Exception {
        String email = uniqueEmail();
        doThrow(new IllegalStateException("smtp unavailable"))
                .when(emailSender).send(eq(email), any(String.class), any(Locale.class));

        mockMvc.perform(post("/signUp").with(csrf())
                        .param("firstName", "Ada")
                        .param("lastName", "Lovelace")
                        .param("email", email)
                        .param("phone", "+7(777)777777")
                        .param("password", "Cinema!2026")
                        .param("passwordConfirmation", "Cinema!2026"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("could not be delivered")));

        assertFalse(users.existsByEmailIgnoreCase(email));
    }

    private RegistrationResult register(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/signUp").with(csrf())
                        .param("firstName", "Ada")
                        .param("lastName", "Lovelace")
                        .param("email", email)
                        .param("phone", "+7(777)777777")
                        .param("password", "Cinema!2026")
                        .param("passwordConfirmation", "Cinema!2026"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        org.mockito.ArgumentCaptor<String> captor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(email), captor.capture(), eq(Locale.ENGLISH));
        return new RegistrationResult(captor.getValue());
    }

    private static String uniqueEmail() {
        return "verified-" + UUID.randomUUID().toString().replace("-", "") + "@example.com";
    }

    private static final class RegistrationResult {
        private final String token;

        private RegistrationResult(String token) {
            this.token = token;
        }
    }

}
