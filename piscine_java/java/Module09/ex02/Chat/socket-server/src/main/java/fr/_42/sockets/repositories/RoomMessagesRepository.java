package fr._42.sockets.repositories;

import fr._42.sockets.models.RoomMessage;
import fr._42.sockets.models.User;
import java.util.List;

public interface RoomMessagesRepository {
    RoomMessage save(User sender, Long roomId, String text);
    List<RoomMessage> findLastMessages(Long roomId, int limit);
}
