package edu.school21.cinema;

import edu.school21.cinema.models.AccountStatus;
import edu.school21.cinema.models.Film;
import edu.school21.cinema.models.User;
import edu.school21.cinema.models.UserRole;
import edu.school21.cinema.repositories.FilmRepository;
import edu.school21.cinema.repositories.UserRepository;
import edu.school21.cinema.services.CinemaUserDetails;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = Ex00Application.class)
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class Ex00SecurityIntegrationTest {
    private static final String DATABASE_URL = "jdbc:h2:mem:boot4-ex00-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
    private static final String STORAGE_PATH = Paths.get(System.getProperty("java.io.tmpdir"),
            "boot4-ex00-" + UUID.randomUUID()).toAbsolutePath().toString();

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private FilmRepository films;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void testProperties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> DATABASE_URL);
        properties.add("cinema.storage.path", () -> STORAGE_PATH);
        properties.add("cinema.admin.initial-password", () -> "");
    }

    @Test
    void customSignInAndSignUpPagesRenderInsteadOfTheSpringDefaultLoginPage() throws Exception {
        mockMvc.perform(get("/signIn"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Access the screening schedule")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"remember-me\"")));
        mockMvc.perform(get("/signUp"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Create your account")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"_csrf\"")));
    }

    @Test
    void unauthenticatedUsersAreRedirectedFromProtectedRoutesToTheCustomLoginPage() throws Exception {
        mockMvc.perform(get("/admin/panel/halls"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/signIn"));
        mockMvc.perform(get("/sessions/search").param("filmName", "Quiet"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/signIn"));
        mockMvc.perform(get("/films/1/chat"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/signIn"));
        mockMvc.perform(get("/films/1/chat/messages"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/signIn"));
    }

    @Test
    void authenticatedMembersCanSearchAndChatButCannotOpenAdminPages() throws Exception {
        Film film = films.findByNameAndYear("A Quiet Orbit", 2025);
        mockMvc.perform(get("/sessions/search").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("member"))
                        .param("filmName", "QUIET"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessions[0].film.name").value("A Quiet Orbit"));
        mockMvc.perform(get("/films/" + film.getId() + "/chat")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("member")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Film chat")));
        mockMvc.perform(get("/films/" + film.getId() + "/chat/messages")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("member")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
        mockMvc.perform(get("/admin/panel/halls")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("member")))
                .andExpect(status().isForbidden());
    }

    @Test
    void administratorsCanOpenTheManagementPages() throws Exception {
        mockMvc.perform(get("/admin/panel/halls").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Movie halls")));
        mockMvc.perform(get("/admin/panel/films").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/admin/panel/sessions").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void springSecurityCsrfRejectsAnonymousAndAuthenticatedWritesWithoutAToken() throws Exception {
        mockMvc.perform(post("/signUp").param("firstName", "Ada"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/panel/halls").with(user("admin").roles("ADMIN"))
                        .param("name", "No CSRF Hall").param("seatCount", "50"))
                .andExpect(status().isForbidden());
    }

    @Test
    void successfulRegistrationStoresAHashedUserRoleAndConfirmedStatus() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(post("/signUp").with(csrf())
                        .param("firstName", "Ada")
                        .param("lastName", "Lovelace")
                        .param("email", email)
                        .param("phone", "+7(777)777777")
                        .param("password", "Cinema!2026")
                        .param("passwordConfirmation", "Cinema!2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/signIn?registered"));

        User created = users.findByEmailIgnoreCase(email).orElseThrow(AssertionError::new);
        assertEquals(UserRole.USER, created.getRole());
        assertEquals(AccountStatus.CONFIRMED, created.getConfirmationStatus());
        assertTrue(passwordEncoder.matches("Cinema!2026", created.getPasswordHash()));
        assertNotNull(created.getCreatedAt());
    }

    @Test
    void validLoginCreatesPersistentRememberMeTokenAndProfileSession() throws Exception {
        String email = uniqueEmail();
        User account = new User("Ada", "Lovelace", email, "+7(777)777777",
                passwordEncoder.encode("Cinema!2026"), UserRole.USER, AccountStatus.CONFIRMED, null, null);
        users.saveAndFlush(account);

        MvcResult login = mockMvc.perform(formLogin("/signIn")
                        .user("username", email)
                        .password("password", "Cinema!2026")
                        .param("remember-me", "true")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"))
                .andReturn();

        javax.servlet.http.Cookie rememberMe = login.getResponse().getCookie("remember-me");
        assertNotNull(rememberMe);
        assertTrue(rememberMe.isHttpOnly());
        assertEquals(1, jdbcTemplate.queryForObject("select count(*) from persistent_logins", Integer.class));
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        assertNotNull(session);
        mockMvc.perform(get("/profile").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(email)));
        mockMvc.perform(get("/profile").cookie(rememberMe))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(email)));
    }

    @Test
    void administratorLoginRedirectsToTheManagementArea() throws Exception {
        User administrator = storedUser(UserRole.ADMIN);

        MvcResult login = mockMvc.perform(formLogin("/signIn")
                        .user("username", administrator.getEmail())
                        .password("password", "Cinema!2026")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/panel/halls"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        assertNotNull(session);
        mockMvc.perform(get("/admin/panel/halls").session(session))
                .andExpect(status().isOk());
    }

    @Test
    void authorizedVisitorsToSignInAndSignUpAreRedirectedToTheirCorrectLandingPage() throws Exception {
        User member = storedUser(UserRole.USER);
        User administrator = storedUser(UserRole.ADMIN);

        mockMvc.perform(get("/signIn").with(user(new CinemaUserDetails(member))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"));
        mockMvc.perform(get("/signUp").with(user(new CinemaUserDetails(administrator))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/panel/halls"));
    }

    @Test
    void invalidRegistrationShowsLocalizedFieldErrorsWithoutPersisting() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(post("/signUp").with(csrf())
                        .param("firstName", "")
                        .param("lastName", "Lovelace")
                        .param("email", email)
                        .param("phone", "12345")
                        .param("password", "weak")
                        .param("passwordConfirmation", "different"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("This field is required.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Enter a phone number")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("The passwords do not match.")));
        assertTrue(!users.existsByEmailIgnoreCase(email));
    }

    @Test
    void authenticatedMembersCannotCreateAccountsThroughThePublicSignUpForm() throws Exception {
        User member = storedUser(UserRole.USER);
        String attemptedEmail = uniqueEmail();

        mockMvc.perform(post("/signUp").with(user(new CinemaUserDetails(member))).with(csrf())
                        .param("firstName", "Grace")
                        .param("lastName", "Hopper")
                        .param("email", attemptedEmail)
                        .param("phone", "+1(555)5551234")
                        .param("password", "Cinema!2026")
                        .param("passwordConfirmation", "Cinema!2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"));

        assertFalse(users.existsByEmailIgnoreCase(attemptedEmail));
    }

    private User storedUser(UserRole role) {
        String email = uniqueEmail();
        User user = new User("Test", "User", email, "+1(555)5551234",
                passwordEncoder.encode("Cinema!2026"), role, AccountStatus.CONFIRMED, null, null);
        return users.saveAndFlush(user);
    }

    private static String uniqueEmail() {
        return "test-" + UUID.randomUUID().toString().replace("-", "") + "@example.com";
    }
}
