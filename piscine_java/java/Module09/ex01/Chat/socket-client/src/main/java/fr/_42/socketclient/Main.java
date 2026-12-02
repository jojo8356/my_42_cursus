package fr._42.socketclient;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) throws IOException {
        String host = "127.0.0.1";
        int port = 8081;
        for (String arg : args) {
            if (arg.startsWith("--server-host=")) {
                host = arg.substring("--server-host=".length());
            } else if (arg.startsWith("--server-port=")) {
                port = Integer.parseInt(arg.substring("--server-port=".length()));
            } else {
                throw new IllegalArgumentException(
                        "Usage: --server-host=127.0.0.1 --server-port=8081");
            }
        }
        if (host.isBlank() || port < 1 || port > 65535) {
            throw new IllegalArgumentException("Invalid server address");
        }
        runClient(host, port);
    }

    private static void runClient(String host, int port) throws IOException {
        try (Socket socket = new Socket(host, port);
             BufferedReader server = new BufferedReader(new InputStreamReader(
                     socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter output = new PrintWriter(socket.getOutputStream(), true,
                     StandardCharsets.UTF_8);
             BufferedReader console = new BufferedReader(new InputStreamReader(
                     System.in, StandardCharsets.UTF_8))) {
            String greeting = server.readLine();
            if (greeting == null) return;
            System.out.println(greeting);
            System.out.print("> ");
            String command = console.readLine();
            if (command == null) return;
            output.println(command);

            String response;
            while ((response = server.readLine()) != null) {
                System.out.println(response);
                if (response.equals("Enter username:") || response.equals("Enter password:")) {
                    System.out.print("> ");
                    String value = console.readLine();
                    if (value == null) return;
                    output.println(value);
                } else if (response.equals("Start messaging")) {
                    runMessagingSession(server, output, console);
                    return;
                } else if (response.equals("Successful!") || response.startsWith("Error:")) {
                    return;
                }
            }
        }
    }

    private static void runMessagingSession(BufferedReader server, PrintWriter output,
                                            BufferedReader console) throws IOException {
        Thread receiver = new Thread(() -> {
            try {
                String message;
                while ((message = server.readLine()) != null) {
                    System.out.println(message);
                }
            } catch (IOException error) {
                System.err.println("Server connection ended: " + error.getMessage());
            }
        }, "chat-message-receiver");
        receiver.setDaemon(true);
        receiver.start();
        String message;
        while (true) {
            System.out.print("> ");
            message = console.readLine();
            if (message == null) message = "Exit";
            output.println(message);
            if ("Exit".equalsIgnoreCase(message.trim())) break;
        }
        try {
            receiver.join(2000);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
