package edu.school21.cinema;

import edu.school21.cinema.dto.VisitorEventView;
import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.models.CinemaSession;
import edu.school21.cinema.models.UploadedImage;
import edu.school21.cinema.repositories.ChatMessageRepository;
import edu.school21.cinema.services.BrowserIdentityService;
import edu.school21.cinema.services.ChatService;
import edu.school21.cinema.services.CinemaSessionService;
import edu.school21.cinema.services.FilmService;
import edu.school21.cinema.services.HallService;
import edu.school21.cinema.services.UploadedImageService;
import edu.school21.cinema.services.VisitorEventService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.http.HttpHeaders;

import javax.imageio.ImageIO;
import javax.servlet.http.Cookie;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.junit.jupiter.api.extension.ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = edu.school21.cinema.config.CinemaApplicationConfig.class)
@WebAppConfiguration
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CinemaWebIntegrationTest {
    private static final String BROWSER_ID = "12345678-1234-4234-8234-123456789abc";
    private static final String DATABASE_URL = "jdbc:h2:mem:cinema4-it-" + UUID.randomUUID()
            + ";DB_CLOSE_DELAY=-1";
    private static final Path STORAGE = Paths.get(System.getProperty("java.io.tmpdir"),
            "cinema4-web-test-" + UUID.randomUUID()).toAbsolutePath();
    private static final Pattern CSRF_PATTERN = Pattern.compile("name=\\\"_csrf\\\" value=\\\"([^\\\"]+)\\\"");

    @Autowired
    private WebApplicationContext webApplicationContext;
    @Autowired
    private HallService halls;
    @Autowired
    private FilmService films;
    @Autowired
    private CinemaSessionService sessions;
    @Autowired
    private ChatService chat;
    @Autowired
    private ChatMessageRepository chatMessages;
    @Autowired
    private VisitorEventService visitorEvents;
    @Autowired
    private UploadedImageService uploadedImages;

    private MockMvc mockMvc;
    private Cookie browserCookie;

    @DynamicPropertySource
    static void applicationProperties(DynamicPropertyRegistry registry) {
        registry.add("cinema.database.url", () -> DATABASE_URL);
        registry.add("cinema.storage.path", () -> STORAGE.toString());
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        browserCookie = new Cookie(BrowserIdentityService.COOKIE_NAME, BROWSER_ID);
    }

    @Test
    void allRequiredFreemarkerPagesRenderWithSeedData() throws Exception {
        mockMvc.perform(get("/admin/panel/halls").cookie(browserCookie))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Grand Hall")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"_csrf\"")));
        mockMvc.perform(get("/admin/panel/films").cookie(browserCookie))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("The Last Signal")));
        mockMvc.perform(get("/admin/panel/sessions").cookie(browserCookie))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Schedule a screening")));
        mockMvc.perform(get("/sessions").cookie(browserCookie))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("A Quiet Orbit")));
    }

    @Test
    void securityHeadersArePresentOnRenderedPages() throws Exception {
        MvcResult result = mockMvc.perform(get("/sessions").cookie(browserCookie))
                .andExpect(status().isOk()).andReturn();
        assertEquals("nosniff", result.getResponse().getHeader("X-Content-Type-Options"));
        assertEquals("DENY", result.getResponse().getHeader("X-Frame-Options"));
        assertTrue(result.getResponse().getHeader("Content-Security-Policy").contains("object-src 'none'"));
    }

    @Test
    void liveSearchReturnsTheSubjectJsonShapeAndUsesCaseInsensitivePartialMatch() throws Exception {
        mockMvc.perform(get("/sessions/search").param("filmName", "QUIET").cookie(browserCookie))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.sessions[0].id").isNumber())
                .andExpect(jsonPath("$.sessions[0].dateTime").isString())
                .andExpect(jsonPath("$.sessions[0].film.name").value("A Quiet Orbit"))
                .andExpect(jsonPath("$.sessions[0].film.posterUrl").isString());
    }

    @Test
    void liveSearchTreatsUserWildcardCharactersAsLiteralText() throws Exception {
        mockMvc.perform(get("/sessions/search").param("filmName", "%").cookie(browserCookie))
                .andExpect(status().isOk()).andExpect(jsonPath("$.sessions").isEmpty());
    }

    @Test
    void sessionDetailIncludesFilmAndHallAndChatLink() throws Exception {
        CinemaSession session = sessions.findAll().get(0);
        mockMvc.perform(get("/sessions/" + session.getId()).cookie(browserCookie))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(session.getFilm().getName())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(session.getHall().getName())))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/films/" + session.getFilm().getId() + "/chat")));
    }

    @Test
    void unknownSessionReturnsNotFoundInsteadOfAnEmptyPage() throws Exception {
        mockMvc.perform(get("/sessions/9223372036854775000").cookie(browserCookie))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminWritesRequireCsrfAndValidTokenAllowsCreate() throws Exception {
        mockMvc.perform(post("/admin/panel/halls").cookie(browserCookie)
                        .param("name", "No token hall").param("seatCount", "50"))
                .andExpect(status().isForbidden());

        CsrfPage page = loadCsrf("/admin/panel/halls");
        mockMvc.perform(post("/admin/panel/halls").cookie(browserCookie).session(page.session)
                        .param("_csrf", page.token + "tampered").param("name", "Tampered Hall")
                        .param("seatCount", "50"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/admin/panel/halls").cookie(browserCookie).session(page.session)
                        .param("_csrf", page.token).param("name", "Secure Hall")
                        .param("seatCount", "50"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/panel/halls"));
        assertTrue(halls.findAll().stream().anyMatch(hall -> "Secure Hall".equals(hall.getName())));
    }

    @Test
    void filmPosterUploadUsesValidatedBytesAndPersistsTheFilm() throws Exception {
        CsrfPage page = loadCsrf("/admin/panel/films");
        byte[] png = png();
        MockMultipartFile poster = new MockMultipartFile("poster", "feature.png", "image/png", png);
        mockMvc.perform(multipart("/admin/panel/films").file(poster).cookie(browserCookie).session(page.session)
                        .param("_csrf", page.token).param("name", "Integration Feature")
                        .param("releaseYear", Integer.toString(java.time.Year.now().getValue()))
                        .param("ageRestriction", "12").param("description", "A test feature."))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/panel/films"));

        edu.school21.cinema.models.Film film = films.findAll().stream()
                .filter(candidate -> "Integration Feature".equals(candidate.getName())).findFirst().get();
        assertNotNull(film.getPosterFilename());
        mockMvc.perform(get(film.getPosterUrl()).cookie(browserCookie))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(png));
    }

    @Test
    void freeMarkerEscapesUserControlledFilmText() throws Exception {
        films.create("Film <script>alert(1)</script>", java.time.Year.now().getValue(), 12,
                "A <b>description</b>.", null, null);

        String html = mockMvc.perform(get("/admin/panel/films").cookie(browserCookie))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(html.contains("Film &lt;script&gt;alert(1)&lt;/script&gt;"));
        assertTrue(html.contains("A &lt;b&gt;description&lt;/b&gt;."));
        assertFalse(html.contains("<script>alert(1)</script>"));
    }

    @Test
    void hallValidationRejectsDuplicateNamesAndImpossibleSeatCounts() {
        assertThrows(ValidationException.class, () -> halls.create("Grand Hall", 20));
        assertThrows(ValidationException.class, () -> halls.create("Tiny", 0));
        assertThrows(ValidationException.class, () -> halls.create("Too large", 10001));
    }

    @Test
    void sessionCreationChecksReferencesFuturePriceAndHallTimeConflicts() {
        long filmId = films.findAll().get(0).getId();
        long hallId = halls.findAll().get(0).getId();
        LocalDateTime start = LocalDateTime.now().plusDays(8).withSecond(0).withNano(0);
        CinemaSession created = sessions.create(filmId, hallId, start, new java.math.BigDecimal("14.50"));
        assertNotNull(created.getId());
        assertThrows(ValidationException.class,
                () -> sessions.create(filmId, hallId, start, new java.math.BigDecimal("14.50")));
        assertThrows(ValidationException.class,
                () -> sessions.create(filmId, hallId, LocalDateTime.now().minusDays(1), new java.math.BigDecimal("1.00")));
        assertThrows(ValidationException.class,
                () -> sessions.create(filmId, hallId, start.plusHours(1), new java.math.BigDecimal("-1.00")));
    }

    @Test
    void chatPageSetsBrowserCookieAndPersistsVisitWithTimeAndIp() throws Exception {
        MvcResult result = mockMvc.perform(get("/films/1/chat").with(request -> {
                    request.setRemoteAddr("203.0.113.17");
                    return request;
                }))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Recent chat visits")))
                .andReturn();
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertTrue(setCookie.contains("HttpOnly"));
        assertTrue(setCookie.contains("SameSite=Lax"));
        List<VisitorEventView> events = visitorEvents.history(1L);
        assertTrue(events.stream().anyMatch(event -> "203.0.113.17".equals(event.getIpAddress())));
    }

    @Test
    void chatHistoryIsPersistentAndBoundedToNewestTwentyMessages() {
        for (int index = 0; index < 22; index++) {
            chat.send(1L, BROWSER_ID, "message-" + index);
        }
        List<edu.school21.cinema.dto.ChatMessageView> history = chat.latest(1L);
        assertEquals(20, history.size());
        assertEquals(20L, chatMessages.countForFilm(1L));
        assertEquals("message-2", history.get(0).getContent());
        assertEquals("message-21", history.get(19).getContent());
    }

    @Test
    void imageUploadIsCsrfProtectedUniqueServedAndListedWithOriginalName() throws Exception {
        CsrfPage page = loadCsrf("/films/1/chat");
        byte[] png = png();
        MockMultipartFile upload = new MockMultipartFile("image", "my-avatar.png", "image/png", png);
        mockMvc.perform(multipart("/images").file(upload).cookie(browserCookie).session(page.session)
                        .param("_csrf", page.token).param("filmId", "1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/films/1/chat"));

        UploadedImage image = uploadedImages.latestForBrowser(BROWSER_ID).get(0);
        assertEquals("my-avatar.png", image.getOriginalName());
        mockMvc.perform(get(image.getUrl()).cookie(browserCookie))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
           .andExpect(content().bytes(png));
        mockMvc.perform(get("/films/1/chat").cookie(browserCookie))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("my-avatar.png")));
    }

    @Test
    void malformedStoredImageNameIsRejectedBeforeFilesystemAccess() throws Exception {
        mockMvc.perform(get("/images/not-a-server-generated-name.png").cookie(browserCookie))
                .andExpect(status().isBadRequest());
    }

    private CsrfPage loadCsrf(String path) throws Exception {
        MvcResult page = mockMvc.perform(get(path).cookie(browserCookie)).andExpect(status().isOk()).andReturn();
        Matcher matcher = CSRF_PATTERN.matcher(page.getResponse().getContentAsString());
        assertTrue(matcher.find(), "page should render a CSRF form token");
        return new CsrfPage(matcher.group(1), (MockHttpSession) page.getRequest().getSession(false));
    }

    private static byte[] png() throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private static final class CsrfPage {
        private final String token;
        private final MockHttpSession session;

        private CsrfPage(String token, MockHttpSession session) {
            this.token = token;
            this.session = session;
        }
    }
}
