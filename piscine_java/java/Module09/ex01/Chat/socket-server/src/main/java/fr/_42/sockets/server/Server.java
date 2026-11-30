package fr._42.sockets.server;

import fr._42.sockets.models.Message;
import fr._42.sockets.models.User;
import fr._42.sockets.services.MessagesService;
import fr._42.sockets.services.UsersService;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Component;

@Component
public final class Server {
    private final UsersService usersService;
    private final MessagesService messagesService;
    private final ConcurrentMap<Long, Session> sessions = new ConcurrentHashMap<>();

    public Server(UsersService usersService, MessagesService messagesService) {
        this.usersService = Objects.requireNonNull(usersService, "Users service is required");
        this.messagesService = Objects.requireNonNull(messagesService,
                "Messages service is required");
    }

    public void serve(int port) throws IOException {
        validatePort(port);
        ExecutorService workers = Executors.newCachedThreadPool();
        try (ServerSocket listener = new ServerSocket()) {
            listener.setReuseAddress(true);
            listener.bind(new InetSocketAddress(port));
            System.out.println("Socket server listening on port " + port);
            while (!Thread.currentThread().isInterrupted()) {
                Socket client = listener.accept();
                workers.execute(() -> {
                    try {
                        handle(client);
                    } catch (IOException error) {
                        System.err.println("Client connection failed: " + error.getMessage());
                    }
                });
            }
        } finally {
            workers.shutdownNow();
        }
    }

    public void serveOne(int port) throws IOException {
        validatePort(port);
        try (ServerSocket listener = new ServerSocket()) {
            listener.setReuseAddress(true);
            listener.bind(new InetSocketAddress(port));
            handle(listener.accept());
        }
    }

    void handle(Socket client) throws IOException {
        try (Socket socket = client;
             BufferedReader input = new BufferedReader(new InputStreamReader(
                     socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter output = new PrintWriter(socket.getOutputStream(), true,
                     StandardCharsets.UTF_8)) {
            output.println("Hello from Server!");
            String command = input.readLine();
            if ("signUp".equals(command)) {
                signUp(input, output);
                return;
            }
            if (!"signIn".equals(command)) {
                output.println("Error: expected signUp or signIn");
                return;
            }

            output.println("Enter username:");
            String username = input.readLine();
            if (username == null) return;
            output.println("Enter password:");
            String password = input.readLine();
            if (password == null) return;

            User user;
            try {
                user = usersService.signIn(username, password);
            } catch (IllegalArgumentException error) {
                output.println("Error: " + error.getMessage());
                return;
            }
            Session session = new Session(user, output);
            if (sessions.putIfAbsent(user.id(), session) != null) {
                output.println("Error: this user is already connected");
                return;
            }
            session.send("Start messaging");
            try {
                String text;
                while ((text = input.readLine()) != null) {
                    if ("Exit".equalsIgnoreCase(text.trim())) {
                        session.send("You have left the chat.");
                        return;
                    }
                    try {
                        Message message = messagesService.send(user, text);
                        broadcast(message.senderName() + ": " + message.text());
                    } catch (IllegalArgumentException invalidMessage) {
                        session.send("Error: " + invalidMessage.getMessage());
                    }
                }
            } finally {
                sessions.remove(user.id(), session);
            }
        }
    }

    private void signUp(BufferedReader input, PrintWriter output) throws IOException {
        output.println("Enter username:");
        String username = input.readLine();
        if (username == null) return;
        output.println("Enter password:");
        String password = input.readLine();
        if (password == null) return;
        try {
            usersService.signUp(username, password);
            output.println("Successful!");
        } catch (IllegalArgumentException error) {
            output.println("Error: " + error.getMessage());
        }
    }

    private void broadcast(String line) {
        for (Session session : sessions.values()) {
            session.send(line);
        }
    }

    private static void validatePort(int port) {
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port must be in the range 1..65535");
        }
    }

    private static final class Session {
        private final User user;
        private final PrintWriter output;

        private Session(User user, PrintWriter output) {
            this.user = user;
            this.output = output;
        }

        private synchronized void send(String text) {
            output.println(text);
        }
    }
}
