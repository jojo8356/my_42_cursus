package fr._42.sockets.services;

import fr._42.sockets.models.Message;
import fr._42.sockets.models.User;
import fr._42.sockets.repositories.MessagesRepository;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;

@Service
public final class MessagesServiceImpl implements MessagesService {
    private final MessagesRepository messagesRepository;

    public MessagesServiceImpl(MessagesRepository messagesRepository) {
        this.messagesRepository = Objects.requireNonNull(messagesRepository);
    }

    @Override
    public Message send(User sender, String text) {
        Objects.requireNonNull(sender, "Sender is required");
        if (text == null || text.isBlank() || text.length() > 2000) {
            throw new IllegalArgumentException("Message must contain 1-2000 characters");
        }
        return messagesRepository.save(sender, text);
    }

    @Override
    public List<Message> findAll() {
        return List.copyOf(messagesRepository.findAll());
    }
}
