package fr._42.chat.app;

import fr._42.chat.repositories.MessagesRepository;
import fr._42.chat.repositories.MessagesRepositoryJdbcImpl;
import java.util.Scanner;
import javax.sql.DataSource;

public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in);
             com.zaxxer.hikari.HikariDataSource dataSource = Database.createDataSource()) {
            System.out.println("Enter a message ID");
            if (!scanner.hasNextLong()) {
                System.err.println("A numeric message ID is required");
                System.exit(2);
                return;
            }
            long id = scanner.nextLong();
            MessagesRepository repository = new MessagesRepositoryJdbcImpl(dataSource);
            System.out.println(repository.findById(id).orElse(null));
        }
    }
}
