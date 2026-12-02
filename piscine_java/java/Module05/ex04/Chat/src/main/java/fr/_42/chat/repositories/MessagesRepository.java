package fr._42.chat.repositories;

import fr._42.chat.models.Message;
import java.util.Optional;

public interface MessagesRepository {
    Optional<Message> findById(Long id);

    void save(Message message);

    void update(Message message);
}
