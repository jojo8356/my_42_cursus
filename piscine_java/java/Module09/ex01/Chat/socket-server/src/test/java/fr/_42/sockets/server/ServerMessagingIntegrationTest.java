package fr._42.sockets.server;

import fr._42.sockets.config.TestApplicationConfig;
import fr._42.sockets.models.Message;
import fr._42.sockets.services.MessagesService;
import fr._42.sockets.services.UsersService;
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

class ServerMessagingIntegrationTest {
    @Test
    void authenticatedUsersReceiveBroadcastAndMessagesArePersisted() throws Exception {
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(TestApplicationConfig.class);
             ServerSocket listener = new ServerSocket(0)) {
            UsersService users = context.getBean(UsersService.class);
            users.signUp("Alice", "alice-password");
            users.signUp("Bob", "bob-password");
            Server server = context.getBean(Server.class);
            Future<?> firstHandler = workers.submit(() -> handleNext(server, listener));
            Future<?> secondHandler = workers.submit(() -> handleNext(server, listener));

            try (Client alice = new Client(listener.getLocalPort());
                 Client bob = new Client(listener.getLocalPort())) {
                alice.signIn("Alice", "alice-password");
                bob.signIn("Bob", "bob-password");
                alice.send("Hello, everyone!");
                assertEquals("Alice: Hello, everyone!", alice.readLine());
                assertEquals("Alice: Hello, everyone!", bob.readLine());
                alice.send("Exit");
                assertEquals("You have left the chat.", alice.readLine());
                bob.send("Exit");
                assertEquals("You have left the chat.", bob.readLine());
            }
            firstHandler.get(5, TimeUnit.SECONDS);
            secondHandler.get(5, TimeUnit.SECONDS);
            MessagesService messages = context.getBean(MessagesService.class);
            Message saved = messages.findAll().get(0);
            assertEquals("Alice", saved.senderName());
            assertEquals("Hello, everyone!", saved.text());
        } finally {
            workers.shutdownNow();
        }
    }

    private static void handleNext(Server server, ServerSocket listener) {
        try {
            server.handle(listener.accept());
        } catch (IOException error) {
            throw new RuntimeException(error);
        }
    }

    private static final class Client implements AutoCloseable {
        private final Socket socket;
        private final BufferedReader input;
        private final PrintWriter output;

        private Client(int port) throws IOException {
            socket = new Socket("127.0.0.1", port);
            input = new BufferedReader(new InputStreamReader(
                    socket.getInputStream(), StandardCharsets.UTF_8));
            output = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
            assertEquals("Hello from Server!", readLine());
        }

        private void signIn(String username, String password) throws IOException {
            send("signIn");
            assertEquals("Enter username:", readLine());
            send(username);
            assertEquals("Enter password:", readLine());
            send(password);
            assertEquals("Start messaging", readLine());
        }

        private void send(String text) {
            output.println(text);
        }

        private String readLine() throws IOException {
            return input.readLine();
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }
}
