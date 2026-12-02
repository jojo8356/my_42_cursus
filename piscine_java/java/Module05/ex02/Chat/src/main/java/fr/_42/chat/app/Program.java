package fr._42.chat.app;

import fr._42.chat.models.Chatroom;
import fr._42.chat.models.Message;
import fr._42.chat.models.User;
import fr._42.chat.repositories.MessagesRepository;
import fr._42.chat.repositories.MessagesRepositoryJdbcImpl;
import java.time.LocalDateTime;

public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        try (com.zaxxer.hikari.HikariDataSource dataSource = Database.createDataSource()) {
            User author = new User(1L, "alice", null);
            Chatroom room = new Chatroom(1L, "general", null, null);
            Message message = new Message(null, author, room,
                    "Hello from JDBC", LocalDateTime.now());
            MessagesRepository repository = new MessagesRepositoryJdbcImpl(dataSource);
            repository.save(message);
            System.out.println("Saved message id: " + message.getId());
        }
    }
}
