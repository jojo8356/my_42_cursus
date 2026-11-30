package fr._42.sockets.services;

import fr._42.sockets.models.Room;
import fr._42.sockets.models.RoomMessage;
import fr._42.sockets.models.User;
import fr._42.sockets.repositories.RoomMessagesRepository;
import fr._42.sockets.repositories.RoomsRepository;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public final class RoomsServiceImpl implements RoomsService {
    private final RoomsRepository roomsRepository;
    private final RoomMessagesRepository messagesRepository;

    public RoomsServiceImpl(RoomsRepository roomsRepository,
                            RoomMessagesRepository messagesRepository) {
        this.roomsRepository = Objects.requireNonNull(roomsRepository);
        this.messagesRepository = Objects.requireNonNull(messagesRepository);
    }

    @Override
    public List<Room> listRooms() {
        return List.copyOf(roomsRepository.findAll());
    }

    @Override
    public Optional<Room> findRoom(Long roomId) {
        return roomsRepository.findById(roomId);
    }

    @Override
    public Room createRoom(User owner, String name) {
        Objects.requireNonNull(owner, "Room owner is required");
        if (name == null || name.isBlank() || name.trim().length() > 80) {
            throw new IllegalArgumentException("Room name must contain 1-80 characters");
        }
        String normalizedName = name.trim();
        if (roomsRepository.findAll().stream()
                .anyMatch(room -> room.name().equalsIgnoreCase(normalizedName))) {
            throw new IllegalArgumentException("A room with that name already exists");
        }
        Room room = roomsRepository.create(normalizedName, owner.id());
        roomsRepository.addMember(room.id(), owner.id());
        roomsRepository.setLastRoom(owner.id(), room.id());
        return room;
    }

    @Override
    public List<RoomMessage> joinRoom(User user, Long roomId) {
        Objects.requireNonNull(user, "User is required");
        Room room = roomsRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("Room does not exist"));
        roomsRepository.addMember(room.id(), user.id());
        roomsRepository.setLastRoom(user.id(), room.id());
        return messagesRepository.findLastMessages(room.id(), 30);
    }

    @Override
    public void leaveRoom(User user, Long roomId) {
        Objects.requireNonNull(user, "User is required");
        if (roomId == null || roomId <= 0 || !roomsRepository.isMember(roomId, user.id())) {
            throw new IllegalArgumentException("User is not a member of that room");
        }
        roomsRepository.removeMember(roomId, user.id());
    }

    @Override
    public Optional<Room> findLastVisitedRoom(User user) {
        Objects.requireNonNull(user, "User is required");
        return roomsRepository.findLastRoom(user.id()).flatMap(roomsRepository::findById);
    }

    @Override
    public RoomMessage sendMessage(User sender, Long roomId, String text) {
        Objects.requireNonNull(sender, "Sender is required");
        if (roomId == null || roomId <= 0 || !roomsRepository.isMember(roomId, sender.id())) {
            throw new IllegalArgumentException("Join a room before sending messages");
        }
        if (text == null || text.isBlank() || text.length() > 2000) {
            throw new IllegalArgumentException("Message must contain 1-2000 characters");
        }
        return messagesRepository.save(sender, roomId, text);
    }
}
