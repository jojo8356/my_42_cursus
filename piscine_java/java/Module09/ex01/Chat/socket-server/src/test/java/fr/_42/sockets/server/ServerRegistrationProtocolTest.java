package fr._42.sockets.server;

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

class ServerRegistrationProtocolTest {
    @Test
    void serverPerformsOneCompleteRegistrationAndClosesTheConnection() throws Exception {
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
            try (Socket client = new Socket("127.0.0.1", listener.getLocalPort());
                 BufferedReader input = new BufferedReader(new InputStreamReader(
                         client.getInputStream(), StandardCharsets.UTF_8));
                 PrintWriter output = new PrintWriter(client.getOutputStream(), true,
                         StandardCharsets.UTF_8)) {
                assertEquals("Hello from Server!", input.readLine());
                output.println("signUp");
                assertEquals("Enter username:", input.readLine());
                output.println("ProtocolUser");
                assertEquals("Enter password:", input.readLine());
                output.println("very-secret-password");
                assertEquals("Successful!", input.readLine());
                assertNull(input.readLine());
            }
            handler.get(5, TimeUnit.SECONDS);
            UsersRepository repository = context.getBean(UsersRepository.class);
            assertEquals("ProtocolUser",
                    repository.findByUsername("ProtocolUser").orElseThrow().username());
        } finally {
            executor.shutdownNow();
        }
    }
}
