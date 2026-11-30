package fr._42.sockets.repositories;

import fr._42.sockets.models.Message;
import fr._42.sockets.models.User;
import java.util.List;

public interface MessagesRepository {
    Message save(User sender, String text);
    List<Message> findAll();
}
