package fr._42.sockets.server;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fr._42.sockets.models.Room;
import fr._42.sockets.models.RoomMessage;
import fr._42.sockets.models.User;
import fr._42.sockets.services.RoomsService;
import fr._42.sockets.services.UsersService;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Component;

@Component
public final class Server {
    private final UsersService usersService;
    private final RoomsService roomsService;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Set<Session> sessions = ConcurrentHashMap.newKeySet();

    public Server(UsersService usersService, RoomsService roomsService) {
        this.usersService = Objects.requireNonNull(usersService, "Users service is required");
        this.roomsService = Objects.requireNonNull(roomsService, "Rooms service is required");
    }

    public void serve(int port) throws IOException {
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port must be in the range 1..65535");
        }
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

    void handle(Socket client) throws IOException {
        Session session = null;
        try (Socket socket = client;
             BufferedReader input = new BufferedReader(new InputStreamReader(
                     socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter output = new PrintWriter(socket.getOutputStream(), true,
                     StandardCharsets.UTF_8)) {
            send(output, object("type", "welcome", "message", "Hello from Server!"));
            String firstLine = input.readLine();
            if (firstLine == null) return;
            JsonNode firstRequest;
            try {
                firstRequest = parseObject(firstLine);
            } catch (IOException | IllegalArgumentException error) {
                sendError(output, "Invalid JSON request");
                return;
            }
            String action;
            try {
                action = requiredText(firstRequest, "action");
            } catch (IllegalArgumentException error) {
                sendError(output, error.getMessage());
                return;
            }
            if ("signUp".equals(action)) {
                try {
                    usersService.signUp(requiredText(firstRequest, "username"),
                            requiredText(firstRequest, "password"));
                    send(output, object("type", "ok", "message", "Successful!"));
                } catch (IllegalArgumentException error) {
                    sendError(output, error.getMessage());
                }
                return;
            }
            if (!"signIn".equals(action)) {
                sendError(output, "First action must be signUp or signIn");
                return;
            }

            User user;
            try {
                user = usersService.signIn(requiredText(firstRequest, "username"),
                        requiredText(firstRequest, "password"));
            } catch (IllegalArgumentException error) {
                sendError(output, error.getMessage());
                return;
            }

            session = new Session(output, mapper);
            sessions.add(session);
            Optional<Room> lastRoom = roomsService.findLastVisitedRoom(user);
            List<RoomMessage> history = List.of();
            if (lastRoom.isPresent()) {
                Room room = lastRoom.get();
                history = roomsService.joinRoom(user, room.id());
                session.currentRoomId = room.id();
            }
            session.send(object("type", "session", "rooms", roomsService.listRooms(),
                    "currentRoom", lastRoom.orElse(null), "history", history));

            String line;
            while ((line = input.readLine()) != null) {
                JsonNode request;
                try {
                    request = parseObject(line);
                } catch (IOException | IllegalArgumentException error) {
                    session.send(object("type", "error", "message", "Invalid JSON request"));
                    continue;
                }
                try {
                    String command = requiredText(request, "action");
                    if ("listRooms".equals(command)) {
                        session.send(object("type", "rooms", "rooms", roomsService.listRooms()));
                    } else if ("createRoom".equals(command)) {
                        Room room = roomsService.createRoom(user, requiredText(request, "name"));
                        session.currentRoomId = room.id();
                        session.send(object("type", "roomCreated", "room", room));
                    } else if ("joinRoom".equals(command)) {
                        long roomId = requiredLong(request, "roomId");
                        Room room = roomsService.findRoom(roomId)
                                .orElseThrow(() -> new IllegalArgumentException("Room does not exist"));
                        List<RoomMessage> messages = roomsService.joinRoom(user, roomId);
                        session.currentRoomId = roomId;
                        session.send(object("type", "roomHistory", "room", room,
                                "messages", messages));
                    } else if ("sendMessage".equals(command)) {
                        Long roomId = session.currentRoomId;
                        if (roomId == null) {
                            throw new IllegalArgumentException("Choose a room before sending messages");
                        }
                        RoomMessage message = roomsService.sendMessage(user, roomId,
                                requiredText(request, "text"));
                        broadcast(roomId, message);
                    } else if ("leaveRoom".equals(command)) {
                        Long roomId = session.currentRoomId;
                        if (roomId != null) {
                            roomsService.leaveRoom(user, roomId);
                            session.currentRoomId = null;
                        }
                        session.send(object("type", "ok", "message", "You have left the chatroom"));
                    } else if ("exit".equals(command)) {
                        session.send(object("type", "ok", "message", "Goodbye"));
                        return;
                    } else {
                        throw new IllegalArgumentException("Unknown action: " + command);
                    }
                } catch (IllegalArgumentException error) {
                    session.send(object("type", "error", "message", error.getMessage()));
                } catch (RuntimeException error) {
                    session.send(object("type", "error", "message", "Request could not be completed"));
                }
            }
        } finally {
            if (session != null) sessions.remove(session);
        }
    }

    private void broadcast(Long roomId, RoomMessage message) {
        Map<String, Object> event = object("type", "message", "roomId", roomId,
                "message", message);
        for (Session session : sessions) {
            if (Objects.equals(session.currentRoomId, roomId)) {
                session.send(event);
            }
        }
    }

    private JsonNode parseObject(String json) throws IOException {
        JsonNode request = mapper.readTree(json);
        if (request == null || !request.isObject()) {
            throw new IllegalArgumentException("JSON object required");
        }
        return request;
    }

    private static String requiredText(JsonNode request, String field) {
        JsonNode value = request.get(field);
        if (value == null || !value.isTextual() || value.textValue().isBlank()) {
            throw new IllegalArgumentException("Field '" + field + "' is required");
        }
        return value.textValue();
    }

    private static long requiredLong(JsonNode request, String field) {
        JsonNode value = request.get(field);
        if (value == null || !value.canConvertToLong() || !value.isIntegralNumber()
                || value.longValue() <= 0) {
            throw new IllegalArgumentException("Field '" + field + "' must be a positive integer");
        }
        return value.longValue();
    }

    private void sendError(PrintWriter output, String message) {
        send(output, object("type", "error", "message", message));
    }

    private void send(PrintWriter output, Map<String, ?> response) {
        try {
            output.println(mapper.writeValueAsString(response));
        } catch (IOException error) {
            throw new IllegalStateException("Could not encode JSON response", error);
        }
    }

    private static Map<String, Object> object(Object... keyValues) {
        if (keyValues.length % 2 != 0) {
            throw new IllegalArgumentException("key/value pairs required");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < keyValues.length; index += 2) {
            result.put((String) keyValues[index], keyValues[index + 1]);
        }
        return result;
    }

    private static final class Session {
        private final PrintWriter output;
        private final ObjectMapper mapper;
        private volatile Long currentRoomId;

        private Session(PrintWriter output, ObjectMapper mapper) {
            this.output = output;
            this.mapper = mapper;
        }

        private synchronized void send(Map<String, ?> response) {
            try {
                output.println(mapper.writeValueAsString(response));
            } catch (IOException error) {
                output.println("{\"type\":\"error\",\"message\":\"Response encoding failed\"}");
            }
        }
    }
}
