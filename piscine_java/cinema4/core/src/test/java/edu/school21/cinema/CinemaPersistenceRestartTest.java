package edu.school21.cinema;

import edu.school21.cinema.dto.ChatMessageView;
import edu.school21.cinema.services.ChatService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockServletContext;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CinemaPersistenceRestartTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void chatMessagesSurviveClosingAndReopeningTheApplicationContext() throws Exception {
        Path database = temporaryDirectory.resolve("cinema-restart").toAbsolutePath();
        Path uploads = temporaryDirectory.resolve("uploads").toAbsolutePath();
        Files.createDirectories(uploads);
        String jdbcUrl = "jdbc:h2:file:" + database + ";DB_CLOSE_ON_EXIT=FALSE";
        String browserId = "aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee";

        try (AnnotationConfigWebApplicationContext first = openApplication(jdbcUrl, uploads)) {
            first.getBean(ChatService.class).send(1L, browserId, "Stored before restart");
        }

        try (AnnotationConfigWebApplicationContext restarted = openApplication(jdbcUrl, uploads)) {
            List<ChatMessageView> history = restarted.getBean(ChatService.class).latest(1L);
            assertEquals(1, history.size());
            assertEquals("Stored before restart", history.get(0).getContent());
        }
    }

    private static AnnotationConfigWebApplicationContext openApplication(String jdbcUrl, Path uploads) {
        AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        Map<String, Object> overrides = new HashMap<String, Object>();
        overrides.put("cinema.database.url", jdbcUrl);
        overrides.put("cinema.storage.path", uploads.toString());
        context.getEnvironment().getPropertySources().addFirst(
                new MapPropertySource("cinema-restart-test", overrides));
        context.register(edu.school21.cinema.config.CinemaApplicationConfig.class);
        context.refresh();
        return context;
    }
}
