package fr._42.chat.app;

import fr._42.chat.models.Chatroom;
import fr._42.chat.models.Message;
import fr._42.chat.models.User;
import java.time.LocalDateTime;
import java.util.List;

public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        User alice = new User(null, "alice", "secret", List.of(), List.of());
        Chatroom general = new Chatroom(null, "general", alice, List.of());
        Message message = new Message(null, alice, general, "Hello!",
                LocalDateTime.now());
        System.out.println(alice);
        System.out.println(general);
        System.out.println(message);
    }
}
