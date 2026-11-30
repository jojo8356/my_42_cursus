package fr._42.sockets.repositories;

import fr._42.sockets.models.User;
import java.util.Optional;

public interface UsersRepository {
    Optional<User> findByUsername(String username);
    void save(String username, String passwordHash);
}
