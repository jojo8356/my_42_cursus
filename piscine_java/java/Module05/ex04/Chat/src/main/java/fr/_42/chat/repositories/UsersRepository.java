package fr._42.chat.repositories;

import fr._42.chat.models.User;
import java.util.List;

public interface UsersRepository {
    List<User> findAll(int page, int size);
}
