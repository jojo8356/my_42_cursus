package fr._42.sockets.server;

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
import org.springframework.stereotype.Component;

@Component
public final class Server {
    private final UsersService usersService;

    public Server(UsersService usersService) {
        this.usersService = Objects.requireNonNull(usersService, "Users service is required");
    }

    public void serveOne(int port) throws IOException {
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port must be in the range 1..65535");
        }
        try (ServerSocket listener = new ServerSocket()) {
            listener.setReuseAddress(true);
            listener.bind(new InetSocketAddress(port));
            System.out.println("Socket server listening on port " + port);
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
            if (!"signUp".equals(command)) {
                output.println("Error: expected signUp");
                return;
            }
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
    }
}
