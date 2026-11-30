package fr._42.sockets.server;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import fr._42.sockets.config.TestApplicationConfig;
import fr._42.sockets.services.UsersService;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ServerMessagingIntegrationTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void roomBroadcastUsesJsonAndLastRoomHistoryIsRestoredOnReentry() throws Exception {
        ExecutorService workers = Executors.newFixedThreadPool(3);
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(TestApplicationConfig.class);
             ServerSocket listener = new ServerSocket(0)) {
            UsersService users = context.getBean(UsersService.class);
            users.signUp("Alice", "alice-password");
            users.signUp("Bob", "bob-password");
            Server server = context.getBean(Server.class);
            List<Future<?>> handlers = new ArrayList<>();
            Future<?> acceptor = workers.submit(() -> {
                try {
                    for (int index = 0; index < 3; index++) {
                        Socket client = listener.accept();
                        handlers.add(workers.submit(() -> handle(server, client)));
                    }
                } catch (IOException error) {
                    throw new RuntimeException(error);
                }
            });

            long roomId;
            try (Client alice = new Client(listener.getLocalPort());
                 Client bob = new Client(listener.getLocalPort())) {
                JsonNode aliceSession = alice.signIn("Alice", "alice-password");
                JsonNode roomCreated = alice.createRoom("Java Room");
                assertEquals("roomCreated", roomCreated.path("type").asText());
                roomId = roomCreated.path("room").path("id").asLong();

                JsonNode bobSession = bob.signIn("Bob", "bob-password");
                assertEquals("session", bobSession.path("type").asText());
                JsonNode history = bob.joinRoom(roomId);
                assertEquals("roomHistory", history.path("type").asText());
                assertEquals(0, history.path("messages").size());

                alice.sendMessage("Hello, room!");
                assertEquals("Alice: Hello, room!", alice.readMessageText());
                assertEquals("Alice: Hello, room!", bob.readMessageText());
                alice.exit();
            }
            try (Client aliceAgain = new Client(listener.getLocalPort())) {
                JsonNode resumed = aliceAgain.signIn("Alice", "alice-password");
                assertEquals(roomId, resumed.path("currentRoom").path("id").asLong());
                assertEquals(1, resumed.path("history").size());
                assertEquals("Hello, room!", resumed.path("history").get(0)
                        .path("text").asText());
                aliceAgain.exit();
            }
            acceptor.get(5, TimeUnit.SECONDS);
            for (Future<?> handler : handlers) {
                handler.get(5, TimeUnit.SECONDS);
            }
        } finally {
            workers.shutdownNow();
        }
    }

    private static void handle(Server server, Socket client) {
        try {
            server.handle(client);
        } catch (IOException error) {
            throw new RuntimeException(error);
        }
    }

    private final class Client implements AutoCloseable {
        private final Socket socket;
        private final BufferedReader input;
        private final PrintWriter output;

        private Client(int port) throws IOException {
            socket = new Socket("127.0.0.1", port);
            input = new BufferedReader(new InputStreamReader(
                    socket.getInputStream(), StandardCharsets.UTF_8));
            output = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
            assertEquals("welcome", readJson().path("type").asText());
        }

        private JsonNode signIn(String username, String password) throws IOException {
            ObjectNode request = mapper.createObjectNode();
            request.put("action", "signIn");
            request.put("username", username);
            request.put("password", password);
            send(request);
            return readJson();
        }

        private JsonNode createRoom(String name) throws IOException {
            ObjectNode request = mapper.createObjectNode();
            request.put("action", "createRoom");
            request.put("name", name);
            send(request);
            return readJson();
        }

        private JsonNode joinRoom(long roomId) throws IOException {
            ObjectNode request = mapper.createObjectNode();
            request.put("action", "joinRoom");
            request.put("roomId", roomId);
            send(request);
            return readJson();
        }

        private void sendMessage(String text) throws IOException {
            ObjectNode request = mapper.createObjectNode();
            request.put("action", "sendMessage");
            request.put("text", text);
            send(request);
        }

        private String readMessageText() throws IOException {
            JsonNode event = readJson();
            return event.path("message").path("senderName").asText() + ": "
                    + event.path("message").path("text").asText();
        }

        private JsonNode readJson() throws IOException {
            String line = input.readLine();
            if (line == null) throw new IOException("Server closed the connection");
            return mapper.readTree(line);
        }

        private void send(JsonNode request) throws IOException {
            output.println(mapper.writeValueAsString(request));
            if (output.checkError()) throw new IOException("Could not send JSON request");
        }

        private void exit() throws IOException {
            ObjectNode request = mapper.createObjectNode();
            request.put("action", "exit");
            send(request);
            assertEquals("ok", readJson().path("type").asText());
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }
}
