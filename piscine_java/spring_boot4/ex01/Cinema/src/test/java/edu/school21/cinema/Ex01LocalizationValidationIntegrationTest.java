package edu.school21.cinema;

import edu.school21.cinema.models.AccountStatus;
import edu.school21.cinema.models.User;
import edu.school21.cinema.models.UserRole;
import edu.school21.cinema.repositories.UserRepository;
import edu.school21.cinema.services.CinemaUserDetails;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Paths;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = Ex01Application.class)
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class Ex01LocalizationValidationIntegrationTest {
    private static final String DATABASE_URL = "jdbc:h2:mem:boot4-ex01-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
    private static final String STORAGE_PATH = Paths.get(System.getProperty("java.io.tmpdir"),
            "boot4-ex01-" + UUID.randomUUID()).toAbsolutePath().toString();

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @DynamicPropertySource
    static void testProperties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> DATABASE_URL);
        properties.add("cinema.storage.path", () -> STORAGE_PATH);
        properties.add("cinema.admin.initial-password", () -> "");
    }

    @Test
    void switchingLocaleSetsAnHttpOnlyPreferenceCookieAndPersistsAcrossPages() throws Exception {
        MvcResult frenchLogin = mockMvc.perform(get("/signIn").param("lang", "fr"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Connexion")))
                .andReturn();
        javax.servlet.http.Cookie cookie = frenchLogin.getResponse().getCookie("cinema-locale");
        assertNotNull(cookie);
        assertEquals("fr", cookie.getValue());
        assertEquals(true, cookie.isHttpOnly());

        mockMvc.perform(get("/signUp").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Créer un compte")));

        User member = confirmedUser();
        mockMvc.perform(get("/profile").cookie(cookie).with(user(new CinemaUserDetails(member))))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Votre profil")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Bienvenue")));
    }

    @Test
    void localizationIsAvailableOnSignInSignUpAndProfileInEnglishAndFrench() throws Exception {
        mockMvc.perform(get("/signIn").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Sign in")));
        mockMvc.perform(get("/signUp").param("lang", "fr"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Adresse e-mail")));
        mockMvc.perform(get("/profile").param("lang", "fr")
                        .with(user(new CinemaUserDetails(confirmedUser()))))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Rôle")));
    }

    @Test
    void invalidRegistrationUsesTheSelectedLanguageForValidationErrors() throws Exception {
        mockMvc.perform(post("/signUp").with(csrf()).param("lang", "fr")
                        .param("firstName", "")
                        .param("lastName", "Lovelace")
                        .param("email", "not-an-email")
                        .param("phone", "555-1234")
                        .param("password", "weak")
                        .param("passwordConfirmation", "different"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Ce champ est obligatoire.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Saisissez une adresse e-mail valide.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Saisissez un numéro au format")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Les mots de passe ne correspondent pas.")));
    }

    @Test
    void unsupportedLocalesAreRejectedRatherThanPersisted() throws Exception {
        mockMvc.perform(get("/signIn").param("lang", "es"))
                .andExpect(status().isBadRequest());
    }

    private User confirmedUser() {
        String email = "locale-" + UUID.randomUUID().toString().replace("-", "") + "@example.com";
        User user = new User("Jeanne", "Martin", email, "+33(6)12345678",
                passwordEncoder.encode("Cinema!2026"), UserRole.USER, AccountStatus.CONFIRMED, null, null);
        return users.saveAndFlush(user);
    }
}
