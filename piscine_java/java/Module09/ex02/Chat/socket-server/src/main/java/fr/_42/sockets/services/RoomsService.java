package fr._42.sockets.services;

import fr._42.sockets.models.Room;
import fr._42.sockets.models.RoomMessage;
import fr._42.sockets.models.User;
import java.util.List;
import java.util.Optional;

public interface RoomsService {
    List<Room> listRooms();
    Optional<Room> findRoom(Long roomId);
    Room createRoom(User owner, String name);
    List<RoomMessage> joinRoom(User user, Long roomId);
    void leaveRoom(User user, Long roomId);
    Optional<Room> findLastVisitedRoom(User user);
    RoomMessage sendMessage(User sender, Long roomId, String text);
}
