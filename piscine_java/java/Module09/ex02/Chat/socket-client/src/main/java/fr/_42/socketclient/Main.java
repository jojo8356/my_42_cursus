package fr._42.socketclient;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public final class Main {
    private static final ObjectMapper MAPPER = new ObjectMapper();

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
            JsonNode welcome = readJson(server);
            System.out.println(welcome.path("message").asText("Connected"));
            String action = prompt(console, "Choose signIn or signUp:");
            if (!action.equals("signIn") && !action.equals("signUp")) {
                System.out.println("Expected signIn or signUp");
                return;
            }
            ObjectNode authentication = MAPPER.createObjectNode();
            authentication.put("action", action);
            authentication.put("username", prompt(console, "Enter username:"));
            authentication.put("password", prompt(console, "Enter password:"));
            sendJson(output, authentication);
            JsonNode result = readJson(server);
            System.out.println(MAPPER.writeValueAsString(result));
            if ("error".equals(result.path("type").asText()) || action.equals("signUp")) {
                return;
            }
            if (!"session".equals(result.path("type").asText())) {
                System.out.println("Unexpected server response");
                return;
            }
            runSession(server, output, console);
        }
    }

    private static void runSession(BufferedReader server, PrintWriter output,
                                   BufferedReader console) throws IOException {
        Thread receiver = new Thread(() -> {
            try {
                String line;
                while ((line = server.readLine()) != null) {
                    JsonNode response = MAPPER.readTree(line);
                    System.out.println(MAPPER.writeValueAsString(response));
                }
            } catch (IOException error) {
                System.err.println("Server connection ended: " + error.getMessage());
            }
        }, "chat-json-receiver");
        receiver.setDaemon(true);
        receiver.start();

        while (true) {
            String command = prompt(console,
                    "Commands: rooms, create, join, message, leave, exit");
            ObjectNode request = MAPPER.createObjectNode();
            switch (command.trim().toLowerCase()) {
                case "rooms", "list" -> request.put("action", "listRooms");
                case "create" -> {
                    request.put("action", "createRoom");
                    request.put("name", prompt(console, "Room name:"));
                }
                case "join" -> {
                    request.put("action", "joinRoom");
                    request.put("roomId", parsePositiveLong(prompt(console, "Room id:")));
                }
                case "message", "send" -> {
                    request.put("action", "sendMessage");
                    request.put("text", prompt(console, "Message:"));
                }
                case "leave" -> request.put("action", "leaveRoom");
                case "exit" -> request.put("action", "exit");
                default -> {
                    System.out.println("Unknown command");
                    continue;
                }
            }
            sendJson(output, request);
            if (command.equalsIgnoreCase("exit")) break;
        }
        try {
            receiver.join(2000);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static String prompt(BufferedReader console, String text) throws IOException {
        System.out.println(text);
        System.out.print("> ");
        String value = console.readLine();
        return value == null ? "exit" : value;
    }

    private static long parsePositiveLong(String value) {
        try {
            long id = Long.parseLong(value);
            if (id > 0) return id;
        } catch (NumberFormatException ignored) {
            // Report a single concise input error below.
        }
        throw new IllegalArgumentException("Room id must be a positive integer");
    }

    private static JsonNode readJson(BufferedReader server) throws IOException {
        String line = server.readLine();
        if (line == null) throw new IOException("Server closed the connection");
        JsonNode response = MAPPER.readTree(line);
        if (response == null || !response.isObject()) {
            throw new IOException("Server sent an invalid JSON object");
        }
        return response;
    }

    private static void sendJson(PrintWriter output, JsonNode request) throws IOException {
        output.println(MAPPER.writeValueAsString(request));
        if (output.checkError()) throw new IOException("Could not send request to server");
    }
}
