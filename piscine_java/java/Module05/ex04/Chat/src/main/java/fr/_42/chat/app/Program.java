package fr._42.chat.app;

import fr._42.chat.models.User;
import fr._42.chat.repositories.UsersRepository;
import fr._42.chat.repositories.UsersRepositoryJdbcImpl;
import java.util.List;

public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        int page = args.length > 0 ? Integer.parseInt(args[0]) : 0;
        int size = args.length > 1 ? Integer.parseInt(args[1]) : 5;
        try (com.zaxxer.hikari.HikariDataSource dataSource = Database.createDataSource()) {
            UsersRepository repository = new UsersRepositoryJdbcImpl(dataSource);
            List<User> users = repository.findAll(page, size);
            users.forEach(System.out::println);
        }
    }
}
