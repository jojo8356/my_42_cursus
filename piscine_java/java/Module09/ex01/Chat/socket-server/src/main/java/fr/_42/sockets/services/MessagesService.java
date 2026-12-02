package fr._42.sockets.services;

import fr._42.sockets.models.Message;
import fr._42.sockets.models.User;
import java.util.List;

public interface MessagesService {
    Message send(User sender, String text);
    List<Message> findAll();
}
