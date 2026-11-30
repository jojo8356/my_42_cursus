package fr._42.sockets.server;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fr._42.sockets.config.TestApplicationConfig;
import fr._42.sockets.repositories.UsersRepository;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerRegistrationProtocolTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void everyRegistrationCommandAndResponseIsAJsonLine() throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(TestApplicationConfig.class);
             ServerSocket listener = new ServerSocket(0)) {
            Server server = context.getBean(Server.class);
            Future<?> handler = executor.submit(() -> {
                try {
                    server.handle(listener.accept());
                } catch (IOException error) {
                    throw new RuntimeException(error);
                }
            });
            try (Socket socket = new Socket("127.0.0.1", listener.getLocalPort());
                 BufferedReader input = new BufferedReader(new InputStreamReader(
                         socket.getInputStream(), StandardCharsets.UTF_8));
                 PrintWriter output = new PrintWriter(socket.getOutputStream(), true,
                         StandardCharsets.UTF_8)) {
                JsonNode welcome = mapper.readTree(input.readLine());
                assertEquals("welcome", welcome.path("type").asText());
                output.println("{\"action\":\"signUp\",\"username\":\"JsonUser\","
                        + "\"password\":\"long-enough-password\"}");
                JsonNode response = mapper.readTree(input.readLine());
                assertEquals("ok", response.path("type").asText());
                assertEquals("Successful!", response.path("message").asText());
                assertNull(input.readLine());
            }
            handler.get(5, TimeUnit.SECONDS);
            UsersRepository repository = context.getBean(UsersRepository.class);
            assertTrue(repository.findByUsername("JsonUser").isPresent());
        } finally {
            executor.shutdownNow();
        }
    }
}
