package fr._42.sockets.repositories;

import fr._42.sockets.config.TestApplicationConfig;
import fr._42.sockets.models.Message;
import fr._42.sockets.models.User;
import fr._42.sockets.services.MessagesService;
import fr._42.sockets.services.UsersService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MessagesRepositoryIntegrationTest {
    @Test
    void messagesPersistSenderTextAndDatabaseTimestamp() {
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(TestApplicationConfig.class)) {
            UsersService users = context.getBean(UsersService.class);
            MessagesService messages = context.getBean(MessagesService.class);
            UsersRepository usersRepository = context.getBean(UsersRepository.class);
            users.signUp("MessageSender", "secure-password");
            User sender = usersRepository.findByUsername("MessageSender").orElseThrow();

            Message saved = messages.send(sender, "Hello, everyone!");
            assertNotNull(saved.id());
            assertEquals(sender.id(), saved.senderId());
            assertEquals("MessageSender", saved.senderName());
            assertEquals("Hello, everyone!", saved.text());
            assertNotNull(saved.sentAt());
            assertEquals(List.of(saved), messages.findAll());
            assertThrows(IllegalArgumentException.class, () -> messages.send(sender, " "));
            assertThrows(IllegalArgumentException.class,
                    () -> messages.send(sender, "x".repeat(2001)));
        }
    }
}
