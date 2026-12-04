package edu.school21.cinema.controllers;

import edu.school21.cinema.dto.ChatMessageCommand;
import edu.school21.cinema.dto.ChatMessageView;
import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.services.BrowserIdentityService;
import edu.school21.cinema.services.ChatService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatStompControllerTest {
    private ChatService chat;
    private SimpMessagingTemplate broker;
    private ChatStompController controller;

    @BeforeEach
    void setUp() {
        chat = mock(ChatService.class);
        broker = mock(SimpMessagingTemplate.class);
        controller = new ChatStompController(chat, broker);
    }

    @Test
    void persistsBeforeBroadcastingToSubjectDestination() {
        String browserId = UUID.randomUUID().toString();
        ChatMessageCommand command = new ChatMessageCommand();
        command.setContent("Hello");
        ChatMessageView view = mock(ChatMessageView.class);
        Map<String, Object> attributes = new HashMap<String, Object>();
        attributes.put(BrowserIdentityService.REQUEST_ATTRIBUTE, browserId);
        when(chat.send(42L, browserId, "Hello")).thenReturn(view);

        controller.send(42L, command, attributes);

        verify(chat).send(42L, browserId, "Hello");
        verify(broker).convertAndSend(eq("/films/42/chat/messages"), eq(view));
    }

    @Test
    void refusesWebSocketSessionsWithoutBrowserIdentity() {
        Map<String, Object> attributes = new HashMap<String, Object>();
        assertThrows(ValidationException.class,
                () -> controller.send(42L, new ChatMessageCommand(), attributes));
    }
}
