package fr._42.sockets.repositories;

import fr._42.sockets.models.Room;
import java.util.List;
import java.util.Optional;

public interface RoomsRepository {
    Room create(String name, Long createdBy);
    List<Room> findAll();
    Optional<Room> findById(Long id);
    void addMember(Long roomId, Long userId);
    void removeMember(Long roomId, Long userId);
    boolean isMember(Long roomId, Long userId);
    void setLastRoom(Long userId, Long roomId);
    Optional<Long> findLastRoom(Long userId);
}
