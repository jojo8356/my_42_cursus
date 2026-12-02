package fr._42.chat.app;

import fr._42.chat.models.Message;
import fr._42.chat.repositories.MessagesRepository;
import fr._42.chat.repositories.MessagesRepositoryJdbcImpl;
import java.util.Scanner;

public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in);
             com.zaxxer.hikari.HikariDataSource dataSource = Database.createDataSource()) {
            System.out.println("Enter a message ID to update");
            if (!scanner.hasNextLong()) {
                System.err.println("A numeric message ID is required");
                System.exit(2);
                return;
            }
            long id = scanner.nextLong();
            MessagesRepository repository = new MessagesRepositoryJdbcImpl(dataSource);
            Message message = repository.findById(id).orElseThrow(
                    () -> new IllegalArgumentException("Message does not exist: " + id));
            message.setText("Updated message");
            message.setDateTime(null);
            repository.update(message);
            System.out.println("Updated message " + id);
        }
    }
}
