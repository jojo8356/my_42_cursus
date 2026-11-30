package fr._42.sockets.services;

import fr._42.sockets.config.TestApplicationConfig;
import fr._42.sockets.models.Room;
import fr._42.sockets.models.RoomMessage;
import fr._42.sockets.models.User;
import fr._42.sockets.repositories.RoomsRepository;
import fr._42.sockets.repositories.UsersRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoomsServiceIntegrationTest {
    @Test
    void roomMembershipLastVisitedRoomAndLatestThirtyMessagesArePersisted() {
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(TestApplicationConfig.class)) {
            UsersService usersService = context.getBean(UsersService.class);
            RoomsService roomsService = context.getBean(RoomsService.class);
            RoomsRepository roomsRepository = context.getBean(RoomsRepository.class);
            UsersRepository usersRepository = context.getBean(UsersRepository.class);
            usersService.signUp("RoomOwner", "owner-password");
            User owner = usersRepository.findByUsername("RoomOwner").orElseThrow();

            Room room = roomsService.createRoom(owner, "Java Room");
            assertNotNull(room.id());
            assertTrue(roomsRepository.isMember(room.id(), owner.id()));
            assertEquals(room, roomsService.findLastVisitedRoom(owner).orElseThrow());
            assertThrows(IllegalArgumentException.class,
                    () -> roomsService.createRoom(owner, " java room "));
            assertThrows(IllegalArgumentException.class,
                    () -> roomsService.joinRoom(owner, 999L));

            for (int index = 0; index < 35; index++) {
                roomsService.sendMessage(owner, room.id(), "message-" + index);
            }
            List<RoomMessage> history = roomsService.joinRoom(owner, room.id());
            assertEquals(30, history.size());
            assertEquals("message-5", history.get(0).text());
            assertEquals("message-34", history.get(29).text());
            assertTrue(history.get(0).id() < history.get(29).id());
            assertNotNull(history.get(0).sentAt());

            roomsService.leaveRoom(owner, room.id());
            assertFalse(roomsRepository.isMember(room.id(), owner.id()));
            assertEquals(room, roomsService.findLastVisitedRoom(owner).orElseThrow());
            roomsService.joinRoom(owner, room.id());
            assertTrue(roomsRepository.isMember(room.id(), owner.id()));
            assertEquals(List.of(room), roomsService.listRooms());
        }
    }
}
